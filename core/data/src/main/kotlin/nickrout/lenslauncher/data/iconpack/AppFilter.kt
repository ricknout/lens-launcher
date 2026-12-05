package nickrout.lenslauncher.data.iconpack

import org.xmlpull.v1.XmlPullParser

/** The contents of an ADW/GO/Nova style icon pack `appfilter.xml`. */
data class AppFilter(
    val backImages: List<String> = emptyList(),
    val maskImage: String? = null,
    val frontImage: String? = null,
    val scale: Float = 1f,
    /** `ComponentInfo{package/class}` to drawable name. The first mapping for a component wins. */
    val components: Map<String, String> = emptyMap(),
) {
    companion object {

        fun parse(parser: XmlPullParser): AppFilter {
            val backImages = mutableListOf<String>()
            var mask: String? = null
            var front: String? = null
            var scale = 1f
            val components = LinkedHashMap<String, String>()
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    when (parser.name) {
                        "iconback" -> for (i in 0 until parser.attributeCount) {
                            if (parser.getAttributeName(i).startsWith("img")) backImages += parser.getAttributeValue(i)
                        }

                        "iconmask" -> mask = parser.attr("img1") ?: mask

                        "iconupon" -> front = parser.attr("img1") ?: front

                        "scale" -> scale = parser.attr("factor")?.toFloatOrNull() ?: 1f

                        "item" -> {
                            val component = parser.attr("component")
                            val drawable = parser.attr("drawable")
                            if (component != null && drawable != null) components.putIfAbsent(component, drawable)
                        }
                    }
                }
                event = parser.next()
            }
            return AppFilter(backImages, mask, front, scale, components)
        }

        private fun XmlPullParser.attr(name: String): String? =
            (0 until attributeCount).firstOrNull { getAttributeName(it) == name }?.let { getAttributeValue(it) }
    }
}
