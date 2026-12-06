package nickrout.lenslauncher.lens;

/**
 * Test oracle: the pre-4.0 Java lens math from util/LensCalculator.java and ui/LensView.drawGrid,
 * copied verbatim except that Context/Settings reads are now parameters and RectF is a float[4].
 * The Kotlin port must match it.
 */
final class LegacyLensOracle {

    static final float MIN_SCALE_FACTOR = 1.0f;

    private LegacyLensOracle() {}

    /** {itemCount, columns, rows, itemSize, spacingH, spacingV} */
    static float[] calculateGrid(int screenWidth, int screenHeight, int itemCount, float itemSize) {
        int itemCountHorizontal, itemCountVertical;
        if (itemCount == 0 || itemCount == 1) {
            itemCountHorizontal = itemCount;
            itemCountVertical = itemCount;
        } else {
            double optimalSquareSize = calculateOptimalSquareSize(screenWidth, screenHeight, itemCount);
            itemCountHorizontal = (int) Math.ceil(screenWidth / optimalSquareSize);
            itemCountVertical = (int) Math.ceil((double) itemCount / (double) itemCountHorizontal);
        }
        float spacingHorizontal = (((float) screenWidth) - ((float) itemCountHorizontal * itemSize)) / ((float) (itemCountHorizontal + 1));
        float spacingVertical = (((float) screenHeight) - ((float) itemCountVertical * itemSize)) / ((float) (itemCountVertical + 1));
        return new float[]{itemCount, itemCountHorizontal, itemCountVertical, itemSize, spacingHorizontal, spacingVertical};
    }

    static double calculateOptimalSquareSize(int screenWidth, int screenHeight, int itemCount) {
        double x = (double) screenWidth, y = (double) screenHeight, n = (double) itemCount;
        double px = Math.ceil(Math.sqrt(n * x / y));
        double sx, sy;
        if (Math.floor(px * y / x) * px < n) {
            sx = y / Math.ceil(px * y / x);
        } else {
            sx = x / px;
        }
        double py = Math.ceil(Math.sqrt(n * y / x));
        if (Math.floor(py * x / y) * py < n) {
            sy = x / Math.ceil(x * py / y);
        } else {
            sy = y / py;
        }
        return Math.max(sx, sy);
    }

    static float shiftPoint(float lensPosition, float itemPosition, float boundary, float multiplier, float distortionFactor) {
        if (lensPosition < 0) {
            return itemPosition;
        }
        float shiftedPosition;
        float a = Math.abs(lensPosition - itemPosition);
        float b = Math.max(lensPosition, boundary - lensPosition);
        float x = a / b;
        float d = multiplier * distortionFactor;
        float y = ((1.0f + d) * x) / (1.0f + (d * x));
        float newDistanceFromCenter = b * y;
        if (lensPosition >= itemPosition) {
            shiftedPosition = lensPosition - newDistanceFromCenter;
        } else {
            shiftedPosition = lensPosition + newDistanceFromCenter;
        }
        return shiftedPosition;
    }

    static float scalePoint(float lensPosition, float itemPosition, float itemSize, float boundary, float multiplier,
                            float distortionFactor, float scaleFactor) {
        if (lensPosition < 0) {
            return itemSize;
        }
        float scaleDifference = scaleFactor - MIN_SCALE_FACTOR;
        float d = MIN_SCALE_FACTOR + scaleDifference * multiplier;
        if (lensPosition >= itemPosition) {
            itemPosition = itemPosition - d * (itemSize / 2.0f);
        } else {
            itemPosition = itemPosition + d * (itemSize / 2.0f);
        }
        return shiftPoint(lensPosition, itemPosition, boundary, multiplier, distortionFactor);
    }

    static float calculateSquareScaledSize(float scaledPositionX, float shiftedPositionX, float scaledPositionY, float shiftedPositionY) {
        return 2.0f * Math.min(Math.abs(scaledPositionX - shiftedPositionX), Math.abs(scaledPositionY - shiftedPositionY));
    }

    /** Result of {@link #drawGrid}: item rects as {l, t, r, b} quadruples, plus the selected index. */
    static final class Layout {
        final float[] rects;
        final int selectIndex;

        Layout(float[] rects, int selectIndex) {
            this.rects = rects;
            this.selectIndex = selectIndex;
        }
    }

    /** LensView.drawGrid for DrawType.APPS, without drawing. Insets are {left, top, right, bottom}. */
    static Layout drawGrid(int width, int height, int[] insets, int itemCount, float itemSize,
                           float touchX, float touchY, float animationMultiplier,
                           float distortionFactor, float scaleFactor) {
        float[] grid = calculateGrid(width - (insets[0] + insets[2]), height - (insets[1] + insets[3]), itemCount, itemSize);
        int columns = (int) grid[1];
        int rows = (int) grid[2];
        float spacingH = grid[4];
        float spacingV = grid[5];
        float[] rects = new float[itemCount * 4];
        int selectIndex = -1;

        for (float y = 0.0f; y < (float) rows; y += 1.0f) {
            for (float x = 0.0f; x < (float) columns; x += 1.0f) {
                int currentItem = (int) (y * ((float) columns) + (x + 1.0f));
                int currentIndex = currentItem - 1;
                if (currentItem <= itemCount) {
                    float left = insets[0] + (x + 1.0f) * spacingH + x * itemSize;
                    float top = insets[1] + (y + 1.0f) * spacingV + y * itemSize;
                    float right = left + itemSize;
                    float bottom = top + itemSize;
                    float[] rect = {left, top, right, bottom};

                    if (touchX >= 0 && touchY >= 0) {
                        float centerX = (rect[0] + rect[2]) / 2f;
                        float centerY = (rect[1] + rect[3]) / 2f;
                        float rectWidth = rect[2] - rect[0];
                        float rectHeight = rect[3] - rect[1];
                        float shiftedCenterX = shiftPoint(touchX, centerX, width, animationMultiplier, distortionFactor);
                        float shiftedCenterY = shiftPoint(touchY, centerY, height, animationMultiplier, distortionFactor);
                        float scaledCenterX = scalePoint(touchX, centerX, rectWidth, width, animationMultiplier, distortionFactor, scaleFactor);
                        float scaledCenterY = scalePoint(touchY, centerY, rectHeight, height, animationMultiplier, distortionFactor, scaleFactor);
                        float newSize = calculateSquareScaledSize(scaledCenterX, shiftedCenterX, scaledCenterY, shiftedCenterY);

                        if (distortionFactor > 0.0f && scaleFactor > 0.0f) {
                            rect = calculateRect(shiftedCenterX, shiftedCenterY, newSize);
                        } else if (distortionFactor > 0.0f && scaleFactor == 0.0f) {
                            rect = calculateRect(shiftedCenterX, shiftedCenterY, rectWidth);
                        }

                        if (touchX >= rect[0] && touchX <= rect[2] && touchY >= rect[1] && touchY <= rect[3]) {
                            selectIndex = currentIndex;
                        }
                    }
                    System.arraycopy(rect, 0, rects, currentIndex * 4, 4);
                }
            }
        }
        return new Layout(rects, selectIndex);
    }

    private static float[] calculateRect(float newCenterX, float newCenterY, float newSize) {
        return new float[]{
                newCenterX - newSize / 2.0f,
                newCenterY - newSize / 2.0f,
                newCenterX + newSize / 2.0f,
                newCenterY + newSize / 2.0f};
    }
}
