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
 * Inter, as on ricknout.dev: a Helvetica-like grotesk whose optical size axis gives titles its tighter display cut.
 * The bundled file is subset to Latin, with weight limited to 400–700 and optical size kept at its full 14–32.
 */
private fun inter(weight: FontWeight, opticalSize: Float) = FontFamily(
    Font(
        R.font.inter,
        weight = weight,
        variationSettings = FontVariation.Settings(
            weight,
            FontStyle.Normal,
            FontVariation.Setting("opsz", opticalSize),
        ),
    ),
)

/**
 * The two text styles the app uses. Both run a size above Material's defaults, on line heights that are multiples
 * of the 8dp grid. Title is semi-bold at Inter's display size, tracked tight; body is medium, tracked a touch tight.
 */
val TitleStyle = TextStyle(
    fontFamily = inter(FontWeight.SemiBold, opticalSize = 32f),
    fontWeight = FontWeight.SemiBold,
    fontSize = 40.sp,
    lineHeight = 48.sp,
    letterSpacing = (-0.02).em,
)

val BodyStyle = TextStyle(
    fontFamily = inter(FontWeight.Medium, opticalSize = 18f),
    fontWeight = FontWeight.Medium,
    fontSize = 18.sp,
    lineHeight = 24.sp,
    letterSpacing = (-0.01).em,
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
