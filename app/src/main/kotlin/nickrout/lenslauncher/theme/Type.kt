@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package nickrout.lenslauncher.theme

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import nickrout.lenslauncher.R

/*
 * Google Sans Flex, the variable version of Pixel's own typeface, so text reads as native Pixel while the
 * display styles get some personality from its roundness (ROND) and width axes. The bundled file is subset to
 * Latin with slant pinned upright, width limited to 100–125 and weight to 300–800.
 */

private val weights =
    listOf(FontWeight.Light, FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)

private fun googleSansFlex(vararg axes: FontVariation.Setting) = FontFamily(
    weights.map { weight ->
        Font(
            R.font.google_sans_flex,
            weight = weight,
            variationSettings = FontVariation.Settings(weight, FontStyle.Normal, *axes),
        )
    },
)

/** Body, label and title text: the plain cut, as in the system UI. */
val BodyFontFamily: FontFamily = googleSansFlex()

/** Display and headline text: fully rounded, slightly wide, and drawn at a display optical size. */
val DisplayFontFamily: FontFamily = googleSansFlex(
    FontVariation.Setting("ROND", 100f),
    FontVariation.width(110f),
    FontVariation.opticalSizing(36.sp),
)

private fun TextStyle.display() = copy(fontFamily = DisplayFontFamily)

private fun TextStyle.body() = copy(fontFamily = BodyFontFamily)

private val base = Typography()

/**
 * Material 3 Expressive's type scale in Google Sans Flex. Display and headline styles, which include the large
 * top app bar's title, use the rounded display cut; so does titleLarge, the collapsed app bar title, so a page's
 * title keeps its character as it collapses.
 */
val LensTypography = Typography(
    displayLarge = base.displayLarge.display(),
    displayMedium = base.displayMedium.display(),
    displaySmall = base.displaySmall.display(),
    headlineLarge = base.headlineLarge.display(),
    headlineMedium = base.headlineMedium.display(),
    headlineSmall = base.headlineSmall.display(),
    titleLarge = base.titleLarge.display(),
    titleMedium = base.titleMedium.body(),
    titleSmall = base.titleSmall.body(),
    bodyLarge = base.bodyLarge.body(),
    bodyMedium = base.bodyMedium.body(),
    bodySmall = base.bodySmall.body(),
    labelLarge = base.labelLarge.body(),
    labelMedium = base.labelMedium.body(),
    labelSmall = base.labelSmall.body(),
    displayLargeEmphasized = base.displayLargeEmphasized.display(),
    displayMediumEmphasized = base.displayMediumEmphasized.display(),
    displaySmallEmphasized = base.displaySmallEmphasized.display(),
    headlineLargeEmphasized = base.headlineLargeEmphasized.display(),
    headlineMediumEmphasized = base.headlineMediumEmphasized.display(),
    headlineSmallEmphasized = base.headlineSmallEmphasized.display(),
    titleLargeEmphasized = base.titleLargeEmphasized.display(),
    titleMediumEmphasized = base.titleMediumEmphasized.display(),
    titleSmallEmphasized = base.titleSmallEmphasized.display(),
    bodyLargeEmphasized = base.bodyLargeEmphasized.body(),
    bodyMediumEmphasized = base.bodyMediumEmphasized.body(),
    bodySmallEmphasized = base.bodySmallEmphasized.body(),
    labelLargeEmphasized = base.labelLargeEmphasized.body(),
    labelMediumEmphasized = base.labelMediumEmphasized.body(),
    labelSmallEmphasized = base.labelSmallEmphasized.body(),
)
