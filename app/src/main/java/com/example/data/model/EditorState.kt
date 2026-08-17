package com.example.data.model

import android.graphics.Color as AndroidColor

data class TextOverlayItem(
    val id: String = java.util.UUID.randomUUID().toString(),
    val text: String = "Inam AI",
    val color: Int = AndroidColor.WHITE,
    val backgroundColor: Int = AndroidColor.TRANSPARENT,
    val textSizeSp: Float = 28f,
    val xPercent: Float = 0.5f,
    val yPercent: Float = 0.5f,
    val isBold: Boolean = true
)

data class DoodlePathItem(
    val points: List<Pair<Float, Float>>, // normalized 0..1 coordinates
    val color: Int = AndroidColor.CYAN,
    val strokeWidth: Float = 8f
)

enum class AspectRatioOption(val label: String, val ratio: Float?) {
    ORIGINAL("Original", null),
    SQUARE("1:1", 1.0f),
    PORTRAIT_4_5("4:5", 0.8f),
    STORY_9_16("9:16", 0.5625f),
    LANDSCAPE_16_9("16:9", 1.7778f),
    PHOTO_3_4("3:4", 0.75f)
}

enum class ColorFilterType(val displayName: String, val description: String) {
    NONE("Original", "Natural untouched colors"),
    VIVID("Vivid Pop", "Boosted vibrant saturation & contrast"),
    VINTAGE("Vintage 70s", "Warm golden nostalgic retro film"),
    BLACK_WHITE("Noir B&W", "High contrast dramatic monochrome"),
    SEPIA("Sepia Tone", "Classic antique sepia warmth"),
    CYBERPUNK("Cyber Neon", "Electric cyan & magenta tones"),
    CINEMATIC("Teal & Orange", "Hollywood blockbuster color grade"),
    MOODY_DARK("Moody Dark", "Deep shadows & muted highlights"),
    PASTEL("Soft Pastel", "Gentle dreamy matte pastel tone"),
    WARM_SUN("Sunset Warmth", "Golden hour radiant warmth"),
    COLD_BREEZE("Nordic Frost", "Cool blue crisp alpine tones"),
    EMERALD("Emerald Lush", "Rich green and foliage tones")
}

data class BasicEditorAdjustments(
    val brightness: Float = 0f,    // -100 to 100
    val contrast: Float = 0f,      // -100 to 100
    val saturation: Float = 0f,    // -100 to 100
    val warmth: Float = 0f,        // -100 to 100
    val blur: Float = 0f,          // 0 to 100
    val vignette: Float = 0f,      // 0 to 100
    val rotationDegrees: Int = 0,  // 0, 90, 180, 270
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val filter: ColorFilterType = ColorFilterType.NONE,
    val textOverlays: List<TextOverlayItem> = emptyList(),
    val doodles: List<DoodlePathItem> = emptyList(),
    val cropRatio: AspectRatioOption = AspectRatioOption.ORIGINAL
) {
    val isModified: Boolean
        get() = brightness != 0f ||
                contrast != 0f ||
                saturation != 0f ||
                warmth != 0f ||
                blur != 0f ||
                vignette != 0f ||
                rotationDegrees % 360 != 0 ||
                flipHorizontal ||
                flipVertical ||
                filter != ColorFilterType.NONE ||
                textOverlays.isNotEmpty() ||
                doodles.isNotEmpty() ||
                cropRatio != AspectRatioOption.ORIGINAL
}
