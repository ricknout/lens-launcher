package nickrout.lenslauncher.home

import android.content.Context
import android.content.pm.ApplicationInfo
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.apps.GroupKey

/** What a group on the lens is called. */
class GroupLabels @Inject constructor(@param:ApplicationContext private val context: Context) {

    fun labelFor(key: GroupKey): String = when (key) {
        is GroupKey.Letter -> key.letter

        // Android's own names for the categories apps declare, in the device's language.
        is GroupKey.Category -> ApplicationInfo.getCategoryTitle(context, key.category)?.toString().orEmpty()

        GroupKey.Work -> context.getString(R.string.group_work)

        is GroupKey.InFolder -> key.folder.name
    }
}
