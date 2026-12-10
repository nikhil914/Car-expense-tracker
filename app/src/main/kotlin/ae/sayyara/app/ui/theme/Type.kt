@file:OptIn(ExperimentalTextApi::class)

package ae.sayyara.app.ui.theme

import ae.sayyara.app.R
import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val Base = Typography()

/** Tabular figures so AED, km and km/L columns align and do not jitter as values change. */
const val TABULAR = "tnum"

private fun jakarta(weight: FontWeight) = Font(
    R.font.plus_jakarta_sans,
    weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

/** Plus Jakarta Sans (variable, OFL) for Latin UI. */
val JakartaFamily = FontFamily(
    jakarta(FontWeight.Normal),
    jakarta(FontWeight.Medium),
    jakarta(FontWeight.SemiBold),
    jakarta(FontWeight.Bold),
)

/** IBM Plex Sans Arabic (OFL) for Arabic UI; it also carries Latin glyphs and digits. */
val PlexArabicFamily = FontFamily(
    Font(R.font.ibm_plex_sans_arabic_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_sans_arabic_medium, FontWeight.Medium),
    Font(R.font.ibm_plex_sans_arabic_semibold, FontWeight.SemiBold),
    Font(R.font.ibm_plex_sans_arabic_bold, FontWeight.Bold),
)

/**
 * Body line heights are ~15% taller than M3 defaults so Arabic ascenders and descenders are not
 * clipped. [family] is chosen per locale by the theme.
 */
fun sayyaraTypography(family: FontFamily): Typography {
    val t = SayyaraTypography
    return Typography(
        displayLarge = t.displayLarge.copy(fontFamily = family),
        displayMedium = t.displayMedium.copy(fontFamily = family),
        displaySmall = t.displaySmall.copy(fontFamily = family),
        headlineLarge = t.headlineLarge.copy(fontFamily = family),
        headlineMedium = t.headlineMedium.copy(fontFamily = family),
        headlineSmall = t.headlineSmall.copy(fontFamily = family),
        titleLarge = t.titleLarge.copy(fontFamily = family),
        titleMedium = t.titleMedium.copy(fontFamily = family),
        titleSmall = t.titleSmall.copy(fontFamily = family),
        bodyLarge = t.bodyLarge.copy(fontFamily = family),
        bodyMedium = t.bodyMedium.copy(fontFamily = family),
        bodySmall = t.bodySmall.copy(fontFamily = family),
        labelLarge = t.labelLarge.copy(fontFamily = family),
        labelMedium = t.labelMedium.copy(fontFamily = family),
        labelSmall = t.labelSmall.copy(fontFamily = family),
    )
}

val SayyaraTypography = Typography(
    displaySmall = Base.displaySmall.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = TABULAR),
    headlineLarge = Base.headlineLarge.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = TABULAR),
    headlineMedium = Base.headlineMedium.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = TABULAR),
    headlineSmall = Base.headlineSmall.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = TABULAR),
    titleLarge = Base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = Base.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = TABULAR),
    titleSmall = Base.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = TABULAR),
    bodyLarge = Base.bodyLarge.copy(lineHeight = 27.sp, fontFeatureSettings = TABULAR),
    bodyMedium = Base.bodyMedium.copy(lineHeight = 23.sp, fontFeatureSettings = TABULAR),
    bodySmall = Base.bodySmall.copy(lineHeight = 19.sp, fontFeatureSettings = TABULAR),
    labelLarge = Base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    labelMedium = Base.labelMedium.copy(fontWeight = FontWeight.SemiBold),
    labelSmall = Base.labelSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp),
)

/** Large figure style for the dashboard hero numbers. */
val HeroNumberStyle = TextStyle(
    fontSize = 44.sp, fontWeight = FontWeight.Bold, lineHeight = 50.sp, fontFeatureSettings = TABULAR,
)

/** Adds tabular figures to any style (AED, km, km/L, L must never jitter or misalign). */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = TABULAR)

/** Metric sizes for [ae.sayyara.app.ui.components.TabularMetricText]. */
enum class MetricSize(val style: TextStyle, val unitStyle: TextStyle) {
    Hero(HeroNumberStyle, TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TABULAR)),
    Large(TextStyle(fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = TABULAR),
        TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TABULAR)),
    Medium(TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TABULAR),
        TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TABULAR)),
    Small(TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TABULAR),
        TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TABULAR)),
}
