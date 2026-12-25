package nickrout.lenslauncher.data.apps

import java.text.Normalizer
import java.util.Locale
import nickrout.lenslauncher.data.settings.GroupingType

/** One of the user's folders. */
data class Folder(val id: Long, val name: String, val position: Int)

/** What a group gathers its apps by. The app names letters and folders; categories and work are named in the app. */
sealed interface GroupKey {
    /** Apps whose names start with [letter], or "#" for those starting with a digit or symbol. */
    data class Letter(val letter: String) : GroupKey

    /** Apps declaring the `ApplicationInfo` [category]. */
    data class Category(val category: Int) : GroupKey

    /** The work profile's apps. */
    data object Work : GroupKey

    /** The user's own [folder]. */
    data class InFolder(val folder: Folder) : GroupKey
}

/** One place on home's lens: an app, or a group that opens a lens of its own. */
sealed interface HomeNode {
    data class App(val entry: AppEntry) : HomeNode

    data class Group(val key: GroupKey, val apps: List<AppEntry>) : HomeNode
}

object AppGrouper {

    /**
     * Gathers [sorted] (already in the lens's order) into groups by [type]. A group sits where its first app would,
     * and keeps its apps in order. An automatic group of a single app (a letter only one app starts with, say) shows
     * that app loose instead, unless [singleApps]; a folder is the user's, so it stays a folder whatever it holds. Apps
     * in no group, and apps in a folder that no longer exists, stay loose.
     */
    fun group(
        sorted: List<AppEntry>,
        type: GroupingType,
        folders: List<Folder>,
        singleApps: Boolean = false,
    ): List<HomeNode> {
        if (type == GroupingType.NONE) return sorted.map(HomeNode::App)
        val foldersById = folders.associateBy { it.id }
        val keys = sorted.map { keyFor(it, type, foldersById) }
        val members = LinkedHashMap<GroupKey, MutableList<AppEntry>>()
        sorted.forEachIndexed { i, entry -> keys[i]?.let { members.getOrPut(it) { mutableListOf() } += entry } }
        val placed = HashSet<GroupKey>()
        return sorted.indices.mapNotNull { i ->
            val key = keys[i]
            val apps = key?.let(members::getValue)
            when {
                key == null -> HomeNode.App(sorted[i])
                apps!!.size < 2 && !singleApps && key !is GroupKey.InFolder -> HomeNode.App(sorted[i])
                placed.add(key) -> HomeNode.Group(key, apps)
                else -> null
            }
        }
    }

    private fun keyFor(entry: AppEntry, type: GroupingType, folders: Map<Long, Folder>): GroupKey? = when (type) {
        GroupingType.NONE -> null
        GroupingType.FIRST_LETTER -> GroupKey.Letter(letterOf(entry.app.label))
        GroupingType.CATEGORY -> entry.app.category.takeIf { it != LauncherApp.NO_CATEGORY }?.let(GroupKey::Category)
        GroupingType.WORK_PROFILE -> GroupKey.Work.takeIf { entry.app.isWorkProfile }
        GroupingType.FOLDERS -> entry.folderId?.let(folders::get)?.let(GroupKey::InFolder)
    }

    /**
     * The letter [label] files under: its first letter without accents ("É" files under "E"), in upper case, or
     * [OTHER] for a name that starts with a digit, symbol or nothing at all.
     */
    fun letterOf(label: String, locale: Locale = Locale.getDefault()): String {
        val first = label.trim().firstOrNull() ?: return OTHER
        if (!first.isLetter()) return OTHER
        val base = Normalizer.normalize(first.toString(), Normalizer.Form.NFD).replace(COMBINING_MARKS, "")
        return base.ifEmpty { first.toString() }.uppercase(locale)
    }

    /** The group for names that don't start with a letter. */
    const val OTHER = "#"

    private val COMBINING_MARKS = Regex("\\p{Mn}+")
}
