package bakami.feature.mangabaka

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import bakami.app.di.AppGraph
import bakami.core.metro.metroGraph
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.util.system.cancelNotification
import eu.kanade.tachiyomi.util.system.notificationBuilder
import eu.kanade.tachiyomi.util.system.notify
import eu.kanade.tachiyomi.util.system.setForegroundSafely
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tachiyomi.core.common.Constants
import tachiyomi.core.common.i18n.pluralStringResource
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.MR
import bakami.icons.materialsymbols.R as MaterialSymbolsR

/** Runs [MangaBakaImporter] in the background, showing its progress in a notification. */
class MangaBakaImportWorker(context: Context, workerParams: WorkerParameters) :
    CoroutineWorker(context, workerParams) {

    private val graph: AppGraph = context.metroGraph()

    @Inject private lateinit var importer: MangaBakaImporter

    @Inject private lateinit var sourceManager: SourceManager

    private val progressNotificationBuilder by lazy {
        applicationContext.notificationBuilder(Notifications.CHANNEL_LIBRARY_PROGRESS) {
            setContentTitle(applicationContext.stringResource(MR.strings.mangaBakaImportScreen_title))
            setSmallIcon(MaterialSymbolsR.drawable.rounded_refresh)
            setContentIntent(openImportScreenIntent(applicationContext))
            setOngoing(true)
            setOnlyAlertOnce(true)
            setProgress(0, 0, true)
            addAction(
                MaterialSymbolsR.drawable.rounded_close,
                applicationContext.stringResource(MR.strings.action_cancel),
                WorkManager.getInstance(applicationContext).createCancelPendingIntent(id),
            )
        }
    }

    override suspend fun doWork(): Result {
        graph.inject(this)
        val mainSource = sourceManager.get(inputData.getLong(KEY_SOURCE_ID, -1))
            ?: return Result.failure().also { importer.onStopped() }

        setForegroundSafely()
        try {
            withContext(Dispatchers.IO) {
                val progress = launch { importer.state.collectLatest(::showProgress) }
                importer.import(mainSource)
                progress.cancel()
            }
        } finally {
            importer.onStopped()
        }
        showResult()
        return Result.success()
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        return ForegroundInfo(
            Notifications.ID_MANGABAKA_IMPORT_PROGRESS,
            progressNotificationBuilder.build(),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0,
        )
    }

    private fun showProgress(state: MangaBakaImporter.State) {
        when (state) {
            is MangaBakaImporter.State.Importing -> if (state.total > 0) {
                progressNotificationBuilder
                    .setContentText(
                        applicationContext.stringResource(
                            MR.strings.mangaBakaImportScreen_progress,
                            state.done,
                            state.total,
                        ),
                    )
                    .setProgress(state.total, state.done, false)
            }
            // The entries left unmatched are then searched in every other source
            is MangaBakaImporter.State.Done ->
                progressNotificationBuilder
                    .setContentText(applicationContext.stringResource(MR.strings.mangaBakaImport_searchingOtherSources))
                    .setProgress(0, 0, true)
            else -> return
        }
        applicationContext.notify(Notifications.ID_MANGABAKA_IMPORT_PROGRESS, progressNotificationBuilder.build())
    }

    private fun showResult() {
        val context = applicationContext
        context.cancelNotification(Notifications.ID_MANGABAKA_IMPORT_PROGRESS)
        val state = importer.state.value
        context.notify(Notifications.ID_MANGABAKA_IMPORT_RESULT, Notifications.CHANNEL_COMMON) {
            setSmallIcon(MaterialSymbolsR.drawable.rounded_check)
            setContentIntent(openImportScreenIntent(context))
            setAutoCancel(true)
            if (state is MangaBakaImporter.State.Done) {
                setContentTitle(context.stringResource(MR.strings.mangaBakaImportScreen_done))
                val pendingCount = state.pending.size
                if (pendingCount > 0) {
                    setContentText(
                        context.pluralStringResource(
                            MR.plurals.mangaBakaImportScreen_toReview,
                            pendingCount,
                            pendingCount,
                        ),
                    )
                }
            } else {
                setSmallIcon(MaterialSymbolsR.drawable.rounded_filled_warning)
                setContentTitle(context.stringResource(MR.strings.mangaBakaImportScreen_error))
            }
        }
    }

    companion object {
        private const val WORK_NAME = "MangaBakaImport"
        private const val KEY_SOURCE_ID = "source_id"

        fun start(context: Context, mainSourceId: Long) {
            val request = OneTimeWorkRequestBuilder<MangaBakaImportWorker>()
                .setInputData(workDataOf(KEY_SOURCE_ID to mainSourceId))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.KEEP, request)
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }

        private fun openImportScreenIntent(context: Context): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                action = Constants.SHORTCUT_MANGABAKA_IMPORT
            }
            return PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}
