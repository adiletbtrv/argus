package com.project.argus.ui.eyesfree

enum class EyesFreeLayoutMode {
    COMPACT_PORTRAIT,
    STANDARD_PORTRAIT,
    LANDSCAPE_TWO_PANE,
    TABLET_WIDE
}

data class EyesFreeLayoutSpec(
    val mode: EyesFreeLayoutMode,
    val maxContentWidthDp: Int,
    val horizontalPaddingDp: Int,
    val stackSecondaryControls: Boolean,
    val stackTelemetryMeta: Boolean,
    val actionMinHeightDp: Int
)

private const val WIDE_WIDTH_BREAKPOINT_DP = 600
private const val LANDSCAPE_MAX_HEIGHT_DP = 520
private const val COMPACT_WIDTH_BREAKPOINT_DP = 360
private const val LARGE_FONT_SCALE_THRESHOLD = 1.35f

// Computes responsive layout breakpoints for EyesFreeScreen from viewport dimensions and font scale.
fun resolveEyesFreeLayout(
    maxWidthDp: Int,
    maxHeightDp: Int,
    fontScale: Float
): EyesFreeLayoutSpec {
    return when {
        maxWidthDp >= WIDE_WIDTH_BREAKPOINT_DP && maxHeightDp < LANDSCAPE_MAX_HEIGHT_DP -> {
            EyesFreeLayoutSpec(
                mode = EyesFreeLayoutMode.LANDSCAPE_TWO_PANE,
                maxContentWidthDp = 920,
                horizontalPaddingDp = 16,
                stackSecondaryControls = true,
                stackTelemetryMeta = fontScale >= LARGE_FONT_SCALE_THRESHOLD,
                actionMinHeightDp = ((maxHeightDp - 44) / 2).coerceIn(112, 180)
            )
        }
        maxWidthDp >= WIDE_WIDTH_BREAKPOINT_DP && maxHeightDp >= LANDSCAPE_MAX_HEIGHT_DP -> {
            EyesFreeLayoutSpec(
                mode = EyesFreeLayoutMode.TABLET_WIDE,
                maxContentWidthDp = 920,
                horizontalPaddingDp = 24,
                stackSecondaryControls = false,
                stackTelemetryMeta = false,
                actionMinHeightDp = (maxHeightDp - 320).coerceIn(160, 240)
            )
        }
        maxWidthDp < COMPACT_WIDTH_BREAKPOINT_DP || fontScale >= LARGE_FONT_SCALE_THRESHOLD -> {
            EyesFreeLayoutSpec(
                mode = EyesFreeLayoutMode.COMPACT_PORTRAIT,
                maxContentWidthDp = 560,
                horizontalPaddingDp = 12,
                stackSecondaryControls = true,
                stackTelemetryMeta = true,
                actionMinHeightDp = ((maxHeightDp - 340) / 2).coerceIn(112, 190)
            )
        }
        else -> {
            EyesFreeLayoutSpec(
                mode = EyesFreeLayoutMode.STANDARD_PORTRAIT,
                maxContentWidthDp = 560,
                horizontalPaddingDp = 16,
                stackSecondaryControls = false,
                stackTelemetryMeta = false,
                actionMinHeightDp = ((maxHeightDp - 330) / 2).coerceIn(128, 220)
            )
        }
    }
}
