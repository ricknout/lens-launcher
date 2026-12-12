package nickrout.lenslauncher.data.apps

import java.text.Collator
import nickrout.lenslauncher.data.settings.SortType

object AppSorter {

    fun sort(entries: List<AppEntry>, sortType: SortType, collator: Collator = Collator.getInstance()): List<AppEntry> {
        val byLabel = compareBy<AppEntry, String>(collator) { it.app.label }
        val comparator: Comparator<AppEntry> = when (sortType) {
            SortType.LABEL_ASCENDING -> byLabel

            SortType.LABEL_DESCENDING -> byLabel.reversed()

            SortType.INSTALL_DATE_NEWEST_FIRST -> compareByDescending<AppEntry> { it.app.installTime }.then(byLabel)

            SortType.INSTALL_DATE_OLDEST_FIRST -> compareBy<AppEntry> { it.app.installTime }.then(byLabel)

            SortType.ICON_HUE_ASCENDING -> colorOrder(reverseHues = false).then(byLabel)

            SortType.ICON_HUE_DESCENDING -> colorOrder(reverseHues = true).then(byLabel)

            SortType.OPEN_COUNT_MOST_FIRST -> compareByDescending<AppEntry> { it.openCount }.then(byLabel)

            SortType.OPEN_COUNT_LEAST_FIRST -> compareBy<AppEntry> { it.openCount }.then(byLabel)

            // Apps not yet placed, such as newly installed ones, follow the placed ones by name.
            SortType.CUSTOM -> compareBy<AppEntry, Int?>(nullsLast()) { it.position }.then(byLabel)
        }
        return entries.sortedWith(comparator)
    }

    /**
     * Colorful icons around the color wheel, then neutral (black, white and gray) icons from light to dark.
     * The wheel starts just before red so deep reds and pinks either side of 0° stay together.
     */
    private fun colorOrder(reverseHues: Boolean): Comparator<AppEntry> {
        val byHue = compareBy<AppEntry> { wheelPosition(it.app.dominantColor) }
        return compareBy<AppEntry> { IconColor.isNeutral(it.app.dominantColor) }
            .then { a, b ->
                if (IconColor.isNeutral(a.app.dominantColor)) {
                    IconColor.lightness(b.app.dominantColor).compareTo(IconColor.lightness(a.app.dominantColor))
                } else {
                    (if (reverseHues) byHue.reversed() else byHue).compare(a, b)
                }
            }
    }

    /** Hue rotated so the wheel starts at [WHEEL_START] degrees. */
    fun wheelPosition(color: Int): Float = (IconColor.hue(color) - WHEEL_START + 360f) % 360f

    private const val WHEEL_START = 345f
}
