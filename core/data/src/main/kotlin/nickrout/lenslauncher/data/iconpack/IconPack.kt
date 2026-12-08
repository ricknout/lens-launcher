package nickrout.lenslauncher.data.iconpack

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.res.Resources
import android.graphics.drawable.Drawable

/** An installed icon pack (its [filter] and its resources), from which app icons are drawn. */
class IconPack internal constructor(val packageName: String, private val resources: Resources, val filter: AppFilter) {

    /** What the pack draws apps it doesn't cover with: the app's own icon at [scale], on [back], cut by [mask]. */
    class Fallback(val back: Drawable, val mask: Drawable?, val front: Drawable?, val scale: Float)

    private val fallbacks = HashMap<Int, List<Fallback>>()

    /** The pack's own icon for [component], or null if it has none (or its drawable won't load). */
    fun iconFor(component: ComponentName, density: Int, dayOfMonth: Int): Drawable? =
        filter.drawableFor(component, dayOfMonth)?.let { drawable(it, density) }

    /**
     * The back, mask and front to draw [component] with when the pack has no icon for it. Packs with several backs
     * expect them spread across apps, so each app always gets the same one.
     */
    fun fallbackFor(component: ComponentName, density: Int): Fallback? {
        if (!filter.hasFallback) return null
        val options = synchronized(fallbacks) {
            fallbacks.getOrPut(density) {
                val mask = filter.maskImage?.let { drawable(it, density) }
                val front = filter.frontImage?.let { drawable(it, density) }
                filter.backImages.mapNotNull { drawable(it, density) }.map { Fallback(it, mask, front, filter.scale) }
            }
        }
        if (options.isEmpty()) return null
        return options[Math.floorMod(component.packageName.hashCode(), options.size)]
    }

    @SuppressLint("DiscouragedApi") // Packs address their drawables only by name.
    private fun drawable(name: String, density: Int): Drawable? {
        val id = resources.getIdentifier(name, "drawable", packageName).takeIf { it != 0 }
            ?: resources.getIdentifier(name, "mipmap", packageName).takeIf { it != 0 }
            ?: return null
        // A pack's drawable can reference something missing or be malformed. Treat that as no icon, not a crash.
        return try {
            resources.getDrawableForDensity(id, density, null)
        } catch (_: RuntimeException) {
            null
        }
    }
}
