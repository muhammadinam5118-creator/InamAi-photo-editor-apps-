package com.example.data.model

data class SamplePhotoItem(
    val id: String,
    val title: String,
    val category: String,
    val description: String,
    val primaryColorHex: Long,
    val secondaryColorHex: Long,
    val style: String
)

object SamplePhotoLibrary {
    val samples = listOf(
        SamplePhotoItem(
            id = "sample_portrait",
            title = "Studio Portrait",
            category = "Portrait",
            description = "High detail model portrait with studio lighting",
            primaryColorHex = 0xFF6366F1,
            secondaryColorHex = 0xFFEC4899,
            style = "portrait"
        ),
        SamplePhotoItem(
            id = "sample_product",
            title = "Sneaker Product",
            category = "E-Commerce",
            description = "Clean modern product shot on gray backdrop",
            primaryColorHex = 0xFF06B6D4,
            secondaryColorHex = 0xFF3B82F6,
            style = "product"
        ),
        SamplePhotoItem(
            id = "sample_landscape",
            title = "Neon Skyline",
            category = "Landscape",
            description = "City skyscrapers at twilight with vivid reflections",
            primaryColorHex = 0xFF8B5CF6,
            secondaryColorHex = 0xFF06B6D4,
            style = "landscape"
        ),
        SamplePhotoItem(
            id = "sample_nature",
            title = "Tropical Monstera",
            category = "Nature",
            description = "Vibrant green botanical leaf close-up with morning dew",
            primaryColorHex = 0xFF10B981,
            secondaryColorHex = 0xFF047857,
            style = "nature"
        ),
        SamplePhotoItem(
            id = "sample_car",
            title = "Sports Coupe",
            category = "Automotive",
            description = "Sleek metallic vehicle parked in modern architectural hangar",
            primaryColorHex = 0xFFF59E0B,
            secondaryColorHex = 0xFFEF4444,
            style = "car"
        )
    )
}
