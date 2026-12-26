package com.aroet.netspeed.data

/**
 * Accent presets stored as ARGB ints so the data, service and widget layers stay free of Compose.
 * The first colour drives download / Wi-Fi, the second drives upload / mobile.
 * Each preset carries a bright variant for dark surfaces and a deeper one for light surfaces.
 */
enum class Accent(
    val label: String,
    val downDark: Int,
    val downLight: Int,
    val upDark: Int,
    val upLight: Int,
) {
    Clay("Clay", 0xFFD97757.toInt(), 0xFFB5573A.toInt(), 0xFF8FBBA4.toInt(), 0xFF3F715D.toInt()),
    Ultramarine("Ultramarine", 0xFF7C9BFF.toInt(), 0xFF3F5FE0.toInt(), 0xFFFFB84D.toInt(), 0xFFD98200.toInt()),
    Ember("Ember", 0xFFFF8A5B.toInt(), 0xFFD9531E.toInt(), 0xFF5FD3C4.toInt(), 0xFF0F9D8C.toInt()),
    Orchid("Orchid", 0xFFC792FF.toInt(), 0xFF8A4BE0.toInt(), 0xFF7DE0A6.toInt(), 0xFF1E9E62.toInt()),
    Jade("Jade", 0xFF4ADE9C.toInt(), 0xFF0E9F6E.toInt(), 0xFFFFD25E.toInt(), 0xFFC28A00.toInt()),
    Rose("Rose", 0xFFFF7DA3.toInt(), 0xFFD6336C.toInt(), 0xFF7FC8FF.toInt(), 0xFF1D7FD1.toInt()),
}
