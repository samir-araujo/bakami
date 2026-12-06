package bakami.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import eu.kanade.tachiyomi.R

private fun variableFamily(resId: Int, vararg weights: FontWeight) = FontFamily(
    weights.map { weight ->
        Font(
            resId = resId,
            weight = weight,
            variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
        )
    },
)

/** Titles and headings. */
val Archivo = variableFamily(R.font.archivo, FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)

/** Body text and labels. */
val Geist = variableFamily(R.font.geist, FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)

private fun TextStyle.heading(weight: FontWeight) = copy(
    fontFamily = Archivo,
    fontWeight = weight,
    letterSpacing = (-0.01).em,
)

private fun TextStyle.text() = copy(fontFamily = Geist)

private val base = Typography()

val BakamiTypography = Typography(
    displayLarge = base.displayLarge.heading(FontWeight.Bold),
    displayMedium = base.displayMedium.heading(FontWeight.Bold),
    displaySmall = base.displaySmall.heading(FontWeight.Bold),
    headlineLarge = base.headlineLarge.heading(FontWeight.Bold),
    headlineMedium = base.headlineMedium.heading(FontWeight.Bold),
    headlineSmall = base.headlineSmall.heading(FontWeight.Bold),
    titleLarge = base.titleLarge.heading(FontWeight.SemiBold),
    titleMedium = base.titleMedium.heading(FontWeight.SemiBold),
    titleSmall = base.titleSmall.heading(FontWeight.SemiBold),
    bodyLarge = base.bodyLarge.text(),
    bodyMedium = base.bodyMedium.text(),
    bodySmall = base.bodySmall.text(),
    labelLarge = base.labelLarge.text().copy(fontWeight = FontWeight.SemiBold),
    labelMedium = base.labelMedium.text().copy(fontWeight = FontWeight.SemiBold),
    labelSmall = base.labelSmall.text().copy(fontWeight = FontWeight.SemiBold),
)
