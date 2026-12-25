package nickrout.lenslauncher.lens

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import nickrout.lenslauncher.CrossPlatformOptions
import nickrout.lenslauncher.data.apps.IconRenderer
import nickrout.lenslauncher.data.apps.IconTones
import nickrout.lenslauncher.data.settings.IconShape
import nickrout.lenslauncher.data.settings.ThemeMode
import nickrout.lenslauncher.theme.LensTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Monochrome icons from each kind of app icon, in color and in each theme's tones, beside a group made of them. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w400dp-h360dp-xhdpi")
class MonochromeIconsTest {

    @get:Rule val compose = createComposeRule()

    /** Draws [draw] scaled to its bounds, as if they were 100 units square. */
    private class Drawn(private val draw: Canvas.(Paint) -> Unit) : Drawable() {
        override fun draw(canvas: Canvas) {
            val scale = bounds.width() / 100f
            canvas.save()
            canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
            canvas.scale(scale, scale)
            canvas.draw(Paint(Paint.ANTI_ALIAS_FLAG))
            canvas.restore()
        }

        override fun setAlpha(alpha: Int) = Unit
        override fun setColorFilter(colorFilter: ColorFilter?) = Unit

        @Deprecated("Deprecated in Java")
        override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    /** A person, as a designed monochrome layer draws one: only its shape counts. */
    private val person = Drawn { paint ->
        drawCircle(50f, 42f, 8f, paint)
        drawRoundRect(RectF(36f, 53f, 64f, 66f), 7f, 7f, paint)
    }

    /** An adaptive icon with its own monochrome layer: a person on a teal background. */
    private val withLayer = AdaptiveIconDrawable(
        ColorDrawable(0xFF00897B.toInt()),
        Drawn { paint ->
            paint.color = 0xFFFFFFFF.toInt()
            drawCircle(50f, 42f, 8f, paint)
            drawRoundRect(RectF(36f, 53f, 64f, 66f), 7f, 7f, paint)
        },
        person,
    )

    /** A white envelope on blue, with no monochrome layer. */
    private val lightOnColor = AdaptiveIconDrawable(
        ColorDrawable(0xFF1E88E5.toInt()),
        Drawn { paint ->
            paint.color = 0xFFFFFFFF.toInt()
            drawRoundRect(RectF(34f, 38f, 66f, 62f), 3f, 3f, paint)
            paint.color = 0xFF1E88E5.toInt()
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2.5f
            drawLine(35f, 39f, 50f, 51f, paint)
            drawLine(65f, 39f, 50f, 51f, paint)
        },
    )

    /** A multicolored ring logo on white, with no monochrome layer. */
    private val logoOnWhite = AdaptiveIconDrawable(
        ColorDrawable(0xFFFFFFFF.toInt()),
        Drawn { paint ->
            val ring = RectF(32f, 32f, 68f, 68f)
            listOf(0xFFDB4437, 0xFFF4B400, 0xFF0F9D58).forEachIndexed { i, color ->
                paint.color = color.toInt()
                drawArc(ring, -90f + i * 120f, 120f, true, paint)
            }
            paint.color = 0xFFFFFFFF.toInt()
            drawCircle(50f, 50f, 9f, paint)
            paint.color = 0xFF4285F4.toInt()
            drawCircle(50f, 50f, 7f, paint)
        },
    )

    /** A legacy icon: a pale disc with a colored microphone, transparent around it. */
    private val legacy = Drawn { paint ->
        paint.color = 0xFFEEEEEE.toInt()
        drawCircle(50f, 50f, 46f, paint)
        paint.color = 0xFF4285F4.toInt()
        drawRoundRect(RectF(43f, 24f, 57f, 58f), 7f, 7f, paint)
        paint.color = 0xFFF4B400.toInt()
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 4f
        drawArc(RectF(36f, 36f, 64f, 66f), 0f, 180f, false, paint)
        paint.color = 0xFF0F9D58.toInt()
        drawLine(50f, 66f, 50f, 76f, paint)
    }

    private val icons = listOf(withLayer, lightOnColor, logoOnWhite, legacy)

    @Test
    fun screenshot_monochromeIcons() {
        val sizePx = 144
        compose.setContent {
            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                IconRow(ThemeMode.LIGHT, null, sizePx)
                IconRow(ThemeMode.LIGHT, IconTones.FALLBACK_LIGHT, sizePx)
                IconRow(ThemeMode.DARK, IconTones.FALLBACK_DARK, sizePx)
            }
        }
        compose.onRoot().captureRoboImage("src/test/screenshots/monochrome_icons.png", CrossPlatformOptions)
    }

    /** Each icon in [tones], or in color without them, then a group of them, on [theme]'s background. */
    @androidx.compose.runtime.Composable
    private fun IconRow(theme: ThemeMode, tones: IconTones?, sizePx: Int) {
        LensTheme(theme, dynamicColor = false) {
            val background = MaterialTheme.colorScheme.background
            val rendered = icons.map { icon ->
                if (tones == null) {
                    IconRenderer.renderShaped(icon, sizePx, IconShape.CIRCLE, shadow = true)
                } else {
                    IconRenderer.renderMonochrome(icon, sizePx, IconShape.CIRCLE, tones)
                }
            }
            val group = IconRenderer.renderFolder(rendered, sizePx, IconShape.CIRCLE, background.toArgb())
            Row(
                Modifier.background(background).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                (rendered + group).forEach { Image(it.asImageBitmap(), null, Modifier.size(64.dp)) }
            }
        }
    }
}
