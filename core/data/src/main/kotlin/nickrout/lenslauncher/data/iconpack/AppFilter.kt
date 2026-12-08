package nickrout.lenslauncher.data.iconpack

import android.content.ComponentName
import java.io.IOException
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException

/**
 * An icon pack's `appfilter.xml`: the format ADW defined and Nova, Lawnchair and nearly every other launcher read,
 * so every major pack ships one. It maps launcher activities to the pack's drawables, and may give a back, mask,
 * front and scale for drawing apps the pack doesn't cover.
 */
class AppFilter(
    components: Map<ComponentName, String>,
    calendars: Map<ComponentName, String>,
    val backImages: List<String>,
    val maskImage: String?,
    val frontImage: String?,
    val scale: Float,
) {
    private val components = components.toMap()

    /** Calendar apps get a drawable per day: the prefix with the day of the month appended. */
    private val calendars = calendars.toMap()

    // Apps rename their launcher activity between versions, and packs lag behind. Any drawable the pack has for
    // the same package is a far better match than the app's own icon.
    private val componentsByPackage = components.firstPerPackage()
    private val calendarsByPackage = calendars.firstPerPackage()

    val size: Int get() = components.size + calendars.size

    /** Whether the pack draws apps it doesn't cover on its own back, mask and front. */
    val hasFallback: Boolean get() = backImages.isNotEmpty()

    /** The drawable name for [component] on [dayOfMonth], or null if the pack has none for its package. */
    fun drawableFor(component: ComponentName, dayOfMonth: Int): String? = calendars[component]?.plus(dayOfMonth)
        ?: components[component]
        ?: calendarsByPackage[component.packageName]?.plus(dayOfMonth)
        ?: componentsByPackage[component.packageName]

    companion object {

        private const val COMPONENT_PREFIX = "ComponentInfo"

        /**
         * Reads an appfilter, keeping whatever was read before any malformed part: some packs ship one that is
         * broken partway through, and the entries before the error are still good.
         */
        fun parse(parser: XmlPullParser): AppFilter {
            val components = LinkedHashMap<ComponentName, String>()
            val calendars = LinkedHashMap<ComponentName, String>()
            val backImages = mutableListOf<String>()
            var mask: String? = null
            var front: String? = null
            var scale = 1f
            try {
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    if (event == XmlPullParser.START_TAG) {
                        when (parser.name) {
                            "item" -> parser.mapping("drawable")?.let { (c, d) -> components.putIfAbsent(c, d) }

                            "calendar" -> parser.mapping("prefix")?.let { (c, d) -> calendars.putIfAbsent(c, d) }

                            "iconback" -> for (i in 0 until parser.attributeCount) {
                                if (parser.getAttributeName(i).startsWith("img")) {
                                    drawableName(parser.getAttributeValue(i))?.let(backImages::add)
                                }
                            }

                            "iconmask" -> mask = drawableName(parser.attr("img1")) ?: mask

                            "iconupon" -> front = drawableName(parser.attr("img1")) ?: front

                            "scale" -> scale = parser.attr("factor")?.trim()?.toFloatOrNull()
                                ?.takeIf { it > 0f && it <= MAX_SCALE } ?: scale
                        }
                    }
                    event = parser.next()
                }
            } catch (_: XmlPullParserException) {
            } catch (_: IOException) {
            }
            return AppFilter(components, calendars, backImages, mask, front, scale)
        }

        /**
         * Parses `ComponentInfo{package/class}` (or bare `package/class`), expanding a relative `.Class`. Stray
         * braces are dropped, as real packs contain typos like `ComponentInfo{{package/class}`.
         */
        fun parseComponent(raw: String): ComponentName? {
            val flat = raw.trim().removePrefix(COMPONENT_PREFIX).trim().trim('{', '}').trim()
            return ComponentName.unflattenFromString(flat)
                ?.takeIf { it.packageName.isNotBlank() && it.className.isNotBlank() }
        }

        /**
         * A resource name from an attribute value. Packs write it as `name`, now and then as `@drawable/name`
         * or `name.png`.
         */
        fun drawableName(raw: String?): String? =
            raw?.trim()?.substringAfterLast('/')?.substringBefore('.')?.takeIf { it.isNotEmpty() }

        private fun XmlPullParser.mapping(drawableAttribute: String): Pair<ComponentName, String>? {
            val component = attr("component")?.let(::parseComponent) ?: return null
            val drawable = drawableName(attr(drawableAttribute)) ?: return null
            return component to drawable
        }

        private fun XmlPullParser.attr(name: String): String? =
            (0 until attributeCount).firstOrNull { getAttributeName(it) == name }?.let(::getAttributeValue)

        private fun Map<ComponentName, String>.firstPerPackage(): Map<String, String> {
            val result = HashMap<String, String>()
            for ((component, drawable) in this) result.putIfAbsent(component.packageName, drawable)
            return result
        }

        /** A factor beyond this is a typo; the app's icon would overflow its back. */
        private const val MAX_SCALE = 2f
    }
}
