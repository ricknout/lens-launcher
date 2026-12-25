package nickrout.lenslauncher.data.apps

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.util.LruCache
import androidx.core.graphics.scale
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import nickrout.lenslauncher.data.di.IoDispatcher
import nickrout.lenslauncher.data.settings.IconShape

/** Icons people choose for their apps from their own images. */
interface CustomIcons {

    /** Saves [source] as app [id]'s icon, cropped to its center square. @return false if it couldn't be read */
    suspend fun save(id: String, source: Uri): Boolean

    suspend fun delete(id: String)

    /** App [id]'s saved icon (saved at [version]) in [shape] at [sizePx], or null if there's none. */
    suspend fun render(id: String, version: Long, shape: IconShape, sizePx: Int): Bitmap?

    /** As [render], for a one-off size (a magnified icon), so it isn't cached. */
    suspend fun renderOnce(id: String, shape: IconShape, sizePx: Int): Bitmap? = render(id, 0, shape, sizePx)

    /** [source] as it would look as an icon, without saving it, or null if it couldn't be read. */
    suspend fun preview(source: Uri, shape: IconShape, sizePx: Int): Bitmap?
}

/** Keeps each icon as a square PNG in `files/icons/`, which Android backs up with the rest of the app's data. */
@Singleton
class FileCustomIcons @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher,
) : CustomIcons {

    private val dir get() = File(context.filesDir, DIR)
    private val rendered = LruCache<String, Bitmap>(CACHE_SIZE)

    override suspend fun save(id: String, source: Uri): Boolean = withContext(dispatcher) {
        val image = decodeSquare(source) ?: return@withContext false
        dir.mkdirs()
        val file = file(id)
        val temp = File(dir, file.name + ".tmp")
        try {
            temp.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it) }
            temp.renameTo(file)
        } catch (_: IOException) {
            temp.delete()
            false
        } finally {
            image.recycle()
        }
    }

    override suspend fun delete(id: String) {
        withContext(dispatcher) { file(id).delete() }
    }

    override suspend fun render(id: String, version: Long, shape: IconShape, sizePx: Int): Bitmap? =
        withContext(dispatcher) {
            val key = "$id|$version|$shape|$sizePx"
            rendered.get(key) ?: run {
                val image = BitmapFactory.decodeFile(file(id).path) ?: return@withContext null
                IconRenderer.renderImage(image, sizePx, shape).also {
                    image.recycle()
                    rendered.put(key, it)
                }
            }
        }

    override suspend fun renderOnce(id: String, shape: IconShape, sizePx: Int): Bitmap? = withContext(dispatcher) {
        val image = BitmapFactory.decodeFile(file(id).path) ?: return@withContext null
        IconRenderer.renderImage(image, sizePx, shape).also { image.recycle() }
    }

    override suspend fun preview(source: Uri, shape: IconShape, sizePx: Int): Bitmap? = withContext(dispatcher) {
        val image = decodeSquare(source) ?: return@withContext null
        IconRenderer.renderImage(image, sizePx, shape).also { image.recycle() }
    }

    /** The file name is the app's id in URL-safe Base64, so it's always a valid name and never collides. */
    private fun file(id: String): File {
        val name = Base64.encodeToString(id.toByteArray(), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        return File(dir, "$name.png")
    }

    /** Decodes [source] no larger than needed, upright, then crops its center square to [STORED_PX]. */
    private fun decodeSquare(source: Uri): Bitmap? {
        val decoded = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, source)) {
                        decoder,
                        info,
                        _,
                    ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.setTargetSampleSize(sampleSize(info.size.width, info.size.height))
                }
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                val options = BitmapFactory.Options().apply {
                    inSampleSize =
                        sampleSize(bounds.outWidth, bounds.outHeight)
                }
                context.contentResolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it, null, options) }
            }
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        } ?: return null
        val crop = centerSquare(decoded.width, decoded.height)
        val square = Bitmap.createBitmap(decoded, crop.left, crop.top, crop.side, crop.side)
        val scaled = square.scale(STORED_PX, STORED_PX)
        if (square !== decoded && square !== scaled) square.recycle()
        if (decoded !== scaled) decoded.recycle()
        return scaled
    }

    companion object {
        const val DIR = "icons"

        /** Saved large enough for the biggest magnified icon (the source icons' MAX_ICON_PX) with room to spare. */
        const val STORED_PX = 432
        private const val PNG_QUALITY = 100
        private const val CACHE_SIZE = 64

        /** The largest power of two that keeps both sides of a [width] by [height] image at least [STORED_PX]. */
        internal fun sampleSize(width: Int, height: Int): Int {
            var sample = 1
            while (min(width, height) / (sample * 2) >= STORED_PX) sample *= 2
            return sample
        }

        /** The largest centered square in a [width] by [height] image. */
        internal fun centerSquare(width: Int, height: Int): Square {
            val side = min(width, height)
            return Square((width - side) / 2, (height - side) / 2, max(side, 1))
        }
    }

    internal data class Square(val left: Int, val top: Int, val side: Int)
}
