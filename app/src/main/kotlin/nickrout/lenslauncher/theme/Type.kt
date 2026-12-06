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
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import nickrout.lenslauncher.R

/*
 * Google Sans Flex, the variable version of Pixel's own typeface, with its roundness axis at 0 so strokes end flat.
 * The bundled file is subset to Latin with slant pinned upright, width limited to 100–125 and weight to 300–800.
 */

private fun googleSansFlex(weight: FontWeight, vararg axes: FontVariation.Setting) = FontFamily(
    Font(
        R.font.google_sans_flex,
        weight = weight,
        variationSettings = FontVariation.Settings(weight, FontStyle.Normal, FontVariation.Setting("ROND", 0f), *axes),
    ),
)

/**
 * The two text styles the app uses. Both run a size above Material's defaults, on line heights that are multiples
 * of the 8dp grid. Title is semi-bold, slightly expanded and tightly tracked; body is regular at the normal width.
 */
val TitleStyle = TextStyle(
    fontFamily = googleSansFlex(FontWeight.SemiBold, FontVariation.width(112f), FontVariation.opticalSizing(40.sp)),
    fontWeight = FontWeight.SemiBold,
    fontSize = 40.sp,
    lineHeight = 48.sp,
    letterSpacing = (-0.02).em,
)

val BodyStyle = TextStyle(
    fontFamily = googleSansFlex(FontWeight.Normal),
    fontWeight = FontWeight.Normal,
    fontSize = 18.sp,
    lineHeight = 24.sp,
    letterSpacing = 0.em,
)

/**
 * Material's type scale collapsed onto the two styles: display and headline roles (page titles, dialog titles)
 * are [TitleStyle]; every other role, including the top app bar's title, is [BodyStyle].
 */
val LensTypography = Typography(
    displayLarge = TitleStyle,
    displayMedium = TitleStyle,
    displaySmall = TitleStyle,
    headlineLarge = TitleStyle,
    headlineMedium = TitleStyle,
    headlineSmall = TitleStyle,
    titleLarge = BodyStyle,
    titleMedium = BodyStyle,
    titleSmall = BodyStyle,
    bodyLarge = BodyStyle,
    bodyMedium = BodyStyle,
    bodySmall = BodyStyle,
    labelLarge = BodyStyle,
    labelMedium = BodyStyle,
    labelSmall = BodyStyle,
    displayLargeEmphasized = TitleStyle,
    displayMediumEmphasized = TitleStyle,
    displaySmallEmphasized = TitleStyle,
    headlineLargeEmphasized = TitleStyle,
    headlineMediumEmphasized = TitleStyle,
    headlineSmallEmphasized = TitleStyle,
    titleLargeEmphasized = BodyStyle,
    titleMediumEmphasized = BodyStyle,
    titleSmallEmphasized = BodyStyle,
    bodyLargeEmphasized = BodyStyle,
    bodyMediumEmphasized = BodyStyle,
    bodySmallEmphasized = BodyStyle,
    labelLargeEmphasized = BodyStyle,
    labelMediumEmphasized = BodyStyle,
    labelSmallEmphasized = BodyStyle,
)
