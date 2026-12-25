package nickrout.lenslauncher

import com.dropbox.differ.SimpleImageComparator
import com.github.takahirom.roborazzi.RoborazziOptions

/**
 * For screenshots whose soft edges render a shade apart on CI's Linux and on macOS: the folder icons' shadows come
 * out up to 2 of 255 apart there, just past Roborazzi's default per-pixel tolerance (0.007). This allows about 5 of
 * 255, so any change that can be seen still fails.
 */
val CrossPlatformOptions = RoborazziOptions(
    compareOptions = RoborazziOptions.CompareOptions(imageComparator = SimpleImageComparator(maxDistance = 0.02f)),
)
