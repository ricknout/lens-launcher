package nickrout.lenslauncher.data.apps

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The colour an icon reads as, for colour sorting.
 *
 * Every visible pixel votes for its hue, weighted by how colourful it is, so a coloured glyph on a white background
 * reads as its glyph colour and greys or anti-aliasing barely count. Icons with too little colour are neutral and
 * are represented by a grey of their average lightness.
 */
object IconColor {

    /** Pixels less colourful than this (HSV chroma, 0..1) are treated as neutral. */
    private const val MIN_PIXEL_CHROMA = 0.15f

    /** Below this much colour weight per visible pixel the icon as a whole is neutral (~5% strongly coloured). */
    private const val MIN_ICON_CHROMA = 0.04f

    private const val BIN_COUNT = 24
    private const val BIN_DEGREES = 360f / BIN_COUNT

    /** The representative ARGB colour of [pixels] (ARGB ints, e.g. from `Bitmap.getPixels`). */
    fun of(pixels: IntArray): Int {
        val weight = FloatArray(BIN_COUNT)
        val x = FloatArray(BIN_COUNT)
        val y = FloatArray(BIN_COUNT)
        val saturation = FloatArray(BIN_COUNT)
        val value = FloatArray(BIN_COUNT)
        var visible = 0
        var lightness = 0f
        for (pixel in pixels) {
            if (pixel ushr 24 < 128) continue
            val r = (pixel shr 16 and 0xFF) / 255f
            val g = (pixel shr 8 and 0xFF) / 255f
            val b = (pixel and 0xFF) / 255f
            val max = maxOf(r, g, b)
            val min = minOf(r, g, b)
            val chroma = max - min
            visible++
            lightness += (max + min) / 2f
            if (chroma < MIN_PIXEL_CHROMA) continue
            val hue = hue(r, g, b, max, chroma)
            val bin = (hue / BIN_DEGREES).toInt().coerceIn(0, BIN_COUNT - 1)
            val radians = Math.toRadians(hue.toDouble())
            weight[bin] += chroma
            x[bin] += (cos(radians) * chroma).toFloat()
            y[bin] += (sin(radians) * chroma).toFloat()
            saturation[bin] += chroma / max * chroma
            value[bin] += max * chroma
        }
        if (visible == 0) return gray(0.5f)
        if (weight.sum() / visible < MIN_ICON_CHROMA) return gray(lightness / visible)

        // The strongest hue band, smoothed over its neighbours so gradients aren't split across bins.
        val peak = (0 until BIN_COUNT).maxBy {
            weight[it] + weight[(it + 1) % BIN_COUNT] +
                weight[(it - 1 + BIN_COUNT) % BIN_COUNT]
        }
        val bins = listOf((peak - 1 + BIN_COUNT) % BIN_COUNT, peak, (peak + 1) % BIN_COUNT)
        val total = bins.sumOf { weight[it].toDouble() }.toFloat()
        val hue = Math.toDegrees(atan2(bins.sumOf { y[it].toDouble() }, bins.sumOf { x[it].toDouble() })).toFloat()
            .let { if (it < 0f) it + 360f else it }
        return hsv(
            hue,
            bins.sumOf { saturation[it].toDouble() }.toFloat() / total,
            bins.sumOf { value[it].toDouble() }.toFloat() / total,
        )
    }

    /** True when [color] is a neutral (grey) representative colour rather than a hue. */
    fun isNeutral(color: Int): Boolean {
        val r = color shr 16 and 0xFF
        val g = color shr 8 and 0xFF
        val b = color and 0xFF
        return maxOf(r, g, b) - minOf(r, g, b) < (MIN_PIXEL_CHROMA * 255).roundToInt()
    }

    /** HSV hue of [color] in degrees. */
    fun hue(color: Int): Float {
        val r = (color shr 16 and 0xFF) / 255f
        val g = (color shr 8 and 0xFF) / 255f
        val b = (color and 0xFF) / 255f
        val max = maxOf(r, g, b)
        return hue(r, g, b, max, max - minOf(r, g, b))
    }

    /** Lightness of [color], 0 (black) to 1 (white). */
    fun lightness(color: Int): Float {
        val r = color shr 16 and 0xFF
        val g = color shr 8 and 0xFF
        val b = color and 0xFF
        return (maxOf(r, g, b) + minOf(r, g, b)) / 510f
    }

    private fun hue(r: Float, g: Float, b: Float, max: Float, chroma: Float): Float {
        if (chroma == 0f) return 0f
        val h = when (max) {
            r -> ((g - b) / chroma).mod(6f)
            g -> (b - r) / chroma + 2f
            else -> (r - g) / chroma + 4f
        }
        return h * 60f
    }

    private fun gray(lightness: Float): Int {
        val v = (lightness.coerceIn(0f, 1f) * 255).roundToInt()
        return (0xFF shl 24) or (v shl 16) or (v shl 8) or v
    }

    private fun hsv(hue: Float, saturation: Float, value: Float): Int {
        val c = value * saturation
        val h = hue / 60f
        val x = c * (1 - kotlin.math.abs(h.mod(2f) - 1))
        val (r, g, b) = when (h.toInt().coerceIn(0, 5)) {
            0 -> Triple(c, x, 0f)
            1 -> Triple(x, c, 0f)
            2 -> Triple(0f, c, x)
            3 -> Triple(0f, x, c)
            4 -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        val m = value - c
        fun channel(v: Float) = ((v + m).coerceIn(0f, 1f) * 255).roundToInt()
        return (0xFF shl 24) or (channel(r) shl 16) or (channel(g) shl 8) or channel(b)
    }
}
