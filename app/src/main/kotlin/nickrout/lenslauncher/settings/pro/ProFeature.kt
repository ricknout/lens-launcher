package nickrout.lenslauncher.settings.pro

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import nickrout.lenslauncher.R

/** Everything Lens Launcher Pro unlocks: the one list behind every Pro chip, the Pro screen and the Pro sheet. */
enum class ProFeature(@StringRes val title: Int, @StringRes val summary: Int, @DrawableRes val icon: Int) {
    WIDGETS(R.string.pro_feature_widgets, R.string.pro_feature_widgets_summary, R.drawable.ic_widgets),
    CUSTOM_ORDER(R.string.pro_feature_custom_order, R.string.pro_feature_custom_order_summary, R.drawable.ic_swap_vert),
    FOLDERS(R.string.pro_feature_folders, R.string.pro_feature_folders_summary, R.drawable.ic_folder),
    CUSTOMIZE_APPS(R.string.pro_feature_customize, R.string.pro_feature_customize_summary, R.drawable.ic_edit),
    NOTIFICATION_COUNTS(
        R.string.pro_feature_notification_counts,
        R.string.pro_feature_notification_counts_summary,
        R.drawable.ic_notifications,
    ),
    BUBBLE_LENS(R.string.pro_feature_bubble_lens, R.string.pro_feature_bubble_lens_summary, R.drawable.ic_bubble_chart),
    LENS_APP_MENU(R.string.pro_feature_lens_menu, R.string.pro_feature_lens_menu_summary, R.drawable.ic_touch_app),
    LOCKED_APPS(R.string.pro_feature_locked_apps, R.string.pro_feature_locked_apps_summary, R.drawable.ic_lock),
    GESTURES(R.string.pro_feature_gestures, R.string.pro_feature_gestures_summary, R.drawable.ic_search),
}
