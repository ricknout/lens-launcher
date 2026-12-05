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

/** User-tunable lens parameters, already converted to pixels where relevant. */
data class LensConfig(
    val iconSizePx: Float,
    val distortionFactor: Float,
    val scaleFactor: Float,
) {
    companion object {
        const val MIN_SCALE_FACTOR = 1.0f
    }
}
