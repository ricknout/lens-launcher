package nickrout.lenslauncher.lens

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import kotlin.math.ceil
import kotlin.math.min
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import nickrout.lenslauncher.data.apps.AppKey
import nickrout.lenslauncher.data.apps.IconRenderer

/**
 * Sharp copies of the icons the lens magnifies past the size they were loaded at, which would otherwise be stretched
 * and soft-edged. Each is rendered again from the app's own icon ([render]), in the background, at the first of a
 * series of sizes ([STEP] apart) that covers how large it's drawn; until it's ready, the largest copy already made, or
 * the loaded icon, stands in. Only icons near the lens need one, so they're kept in a cache of limited memory, and a
 * new loaded icon (a new shape, icon pack or chosen icon) starts afresh, as copies are kept by the icon they sharpen.
 */
internal class SharpIcons(
    private val scope: CoroutineScope,
    private val render: suspend (AppKey, Int) -> Bitmap?,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    /** Counts the copies made: read while drawing, so the lens redraws as each one is ready. */
    private var made by mutableIntStateOf(0)

    private data class Key(val base: Bitmap, val sizePx: Int)

    private val copies = object : LruCache<Key, Bitmap>(MAX_BYTES) {
        override fun sizeOf(key: Key, value: Bitmap) = value.allocationByteCount
    }
    private val rendering = HashSet<Key>()

    /** Copies that couldn't be made: not asked for again, as an icon that can't be drawn now won't be next frame. */
    private val failed = HashSet<Key>()
    private val renders = Semaphore(MAX_RENDERS)

    /**
     * What to draw for [item], loaded as [base] (a group's folder icon, for a group), drawn [drawnPx] across: [base]
     * if that's sharp enough, else the sharp copy for that size, asked for if it isn't made yet.
     */
    fun iconFor(item: LensItem, base: Bitmap, drawnPx: Float, style: LensStyle): Bitmap {
        made
        // Drawn smaller, an icon is filtered from its mipmaps, so its edges don't shimmer either.
        if (!base.hasMipMap()) base.setHasMipMap(true)
        if (drawnPx <= base.width * SHARP_ENOUGH) return base
        val sizes = sizesFor(base.width, drawnPx)
        val wanted = Key(base, sizes.last())
        copies.get(wanted)?.let { return it }
        request(item, wanted, style)
        return sizes.asReversed().firstNotNullOfOrNull { copies.get(Key(base, it)) } ?: base
    }

    fun clear() {
        copies.evictAll()
        failed.clear()
    }

    private fun request(item: LensItem, key: Key, style: LensStyle) {
        if (key in failed || !rendering.add(key)) return
        val shape = style.iconShape
        val fill = style.groupColor.toArgb()
        scope.launch {
            val copy = renders.withPermit {
                withContext(dispatcher) {
                    try {
                        if (item.isGroup) {
                            val previewPx = ceil(key.sizePx * FOLDER_PREVIEW_FRACTION).toInt()
                            val previews = item.children.orEmpty().take(FOLDER_PREVIEWS).map { child ->
                                render(child.key, previewPx) ?: child.icon
                            }
                            IconRenderer.renderFolder(previews, key.sizePx, shape, fill)
                        } else {
                            render(item.key, key.sizePx)
                        }
                    } catch (_: RuntimeException) {
                        // An app being updated or removed can fail to draw; the loaded icon stands in.
                        null
                    }
                }
            }
            if (copy != null) {
                copy.setHasMipMap(true)
                copy.prepareToDraw()
                copies.put(key, copy)
                made++
            } else {
                failed += key
            }
            rendering.remove(key)
        }
    }

    private companion object {
        /** Drawn up to this much larger than it's loaded, an icon's own bitmap still looks sharp. */
        const val SHARP_ENOUGH = 1.1f

        /** How much larger each size of copy is than the one before it. */
        const val STEP = 1.5f

        /** Copies stop here: past it, an icon covers most of a phone's screen. */
        const val MAX_PX = 1536

        /** Room for the copies of every icon around a large lens, with some to spare. */
        const val MAX_BYTES = 64 * 1024 * 1024

        /** How many copies render at once, so a lens rising over many icons doesn't hold up the rest of the app. */
        const val MAX_RENDERS = 2

        /** A folder icon's previews are about this much of its size; theirs are rendered a little larger. */
        const val FOLDER_PREVIEW_FRACTION = 0.4f
        const val FOLDER_PREVIEWS = 4

        /** The sizes of copy, smallest first, up to the first that covers [drawnPx], for an icon loaded at [basePx]. */
        fun sizesFor(basePx: Int, drawnPx: Float): List<Int> = buildList {
            var size = basePx.toFloat()
            while (size < drawnPx && size < MAX_PX) {
                size = min(size * STEP, MAX_PX.toFloat())
                add(ceil(size).toInt())
            }
        }
    }
}
