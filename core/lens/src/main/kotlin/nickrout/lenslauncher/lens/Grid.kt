package nickrout.lenslauncher.lens

/** The equispaced grid that every app sits on when the lens is at rest. */
data class Grid(
    val itemCount: Int,
    val columns: Int,
    val rows: Int,
    val itemSize: Float,
    val spacingHorizontal: Float,
    val spacingVertical: Float,
)

/**
 * How the lens moves items, after Sarkar & Brown's "Graphical Fisheye Views". [FULL_SCREEN] is their cartesian
 * transformation, x and y each distorted out to the screen's edges; [BUBBLE] is their polar transformation bounded to a
 * circle around the finger, with everything outside it still.
 */
enum class LensType { FULL_SCREEN, BUBBLE }

/**
 * User-tunable lens parameters, already converted to pixels where relevant. A [LensType.BUBBLE] lens reaches
 * [bubbleRadiusPx] from the finger and spreads its middle [bubbleMagnification] times apart; [distortionFactor] is the
 * full-screen lens's.
 */
data class LensConfig(
    val iconSizePx: Float,
    val distortionFactor: Float,
    val scaleFactor: Float,
    val type: LensType = LensType.FULL_SCREEN,
    val bubbleRadiusPx: Float = 0f,
    val bubbleMagnification: Float = 1f,
) {
    companion object {
        const val MIN_SCALE_FACTOR = 1.0f
    }
}
