package nickrout.lenslauncher.data.apps

import android.graphics.Color
import nickrout.lenslauncher.data.settings.SortType
import java.text.Collator

object AppSorter {

    fun sort(entries: List<AppEntry>, sortType: SortType, collator: Collator = Collator.getInstance()): List<AppEntry> {
        val byLabel = compareBy<AppEntry, String>(collator) { it.app.label }
        val comparator: Comparator<AppEntry> = when (sortType) {
            SortType.LABEL_ASCENDING -> byLabel
            SortType.LABEL_DESCENDING -> byLabel.reversed()
            SortType.INSTALL_DATE_NEWEST_FIRST -> compareByDescending<AppEntry> { it.app.installTime }.then(byLabel)
            SortType.INSTALL_DATE_OLDEST_FIRST -> compareBy<AppEntry> { it.app.installTime }.then(byLabel)
            SortType.ICON_HUE_ASCENDING -> compareBy<AppEntry> { hue(it.app.dominantColor) }.then(byLabel)
            SortType.ICON_HUE_DESCENDING -> compareByDescending<AppEntry> { hue(it.app.dominantColor) }.then(byLabel)
            SortType.OPEN_COUNT_MOST_FIRST -> compareByDescending<AppEntry> { it.openCount }.then(byLabel)
            SortType.OPEN_COUNT_LEAST_FIRST -> compareBy<AppEntry> { it.openCount }.then(byLabel)
        }
        return entries.sortedWith(comparator)
    }

    fun hue(color: Int): Float {
        val hsv = FloatArray(3)
        Color.colorToHSV(color, hsv)
        return hsv[0]
    }
}
