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
 * transformation, x and y each distorted out to the screen's edges; [BUBBLE] is their polar transformation, distances
 * from the finger distorted along each ray out to the edge.
 */
enum class LensType { FULL_SCREEN, BUBBLE }

/** User-tunable lens parameters, already converted to pixels where relevant. */
data class LensConfig(
    val iconSizePx: Float,
    val distortionFactor: Float,
    val scaleFactor: Float,
    val type: LensType = LensType.FULL_SCREEN,
) {
    companion object {
        const val MIN_SCALE_FACTOR = 1.0f
    }
}
