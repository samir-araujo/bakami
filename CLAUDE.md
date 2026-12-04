# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

@AGENTS.md

## Commands

The same checks CI runs (`.github/workflows/build.yml`):

- `./gradlew spotlessCheck` — ktlint on `*.kt`/`*.kts` plus XML formatting; `./gradlew spotlessApply` fixes it.
- `./gradlew testDebugUnitTest` — unit tests (JUnit + Kotest assertions), in `app`, `domain` and `core:common`.
- `./gradlew verifySqlDelightMigration` — required after any schema change.
- `./gradlew :app:installDebug` — build and install on a connected device; the debug app ID ends in `.dev`.

Single test: `./gradlew :domain:testDebugUnitTest --tests "tachiyomi.domain.library.model.LibraryFlagsTest"`.

Build flavour is chosen with `-Pdist=local|ci|github|foss` (default `local`: no telemetry, no updater). Individual
flags override it: `-Pinclude-telemetry`, `-Penable-updater`, `-Pinclude-dependency-info`. See
`gradle/build-logic/src/main/kotlin/bakami/gradle/BuildConfig.kt`.

## Architecture

Fork of Mihon/Tachiyomi, so three package roots coexist:

- `eu.kanade.*` (in `app`): the inherited UI, presentation, trackers, backup and services.
- `tachiyomi.*` (in `domain`, `data`, `source-*`, `presentation-core`): the inherited layered core.
- `bakami.*`: code written for this fork (DI, migration, new features). New code goes here.

Layers: `domain` holds models, repository interfaces and interactors; `data` implements them on SQLDelight
(`data/src/main/sqldelight/tachiyomi/`: tables in `data/`, numbered migrations in `migrations/`, views in
`view/`); `app` wires them into Compose screens backed by AndroidX `ViewModel`s.

Dependency injection uses Metro (`dev.zacsweers.metro`). The root graph is `bakami.app.di.AppGraph`.
ViewModels register with `@ViewModelKey` and are built by `BakamiViewModelFactory`.

`source-api` is the contract extensions build against: changes there break installed extensions. User-facing
strings live in `i18n` (moko-resources) and are translated on Weblate. Shared Gradle convention plugins (Android,
Compose, KMP, Spotless) live in `gradle/build-logic`.
