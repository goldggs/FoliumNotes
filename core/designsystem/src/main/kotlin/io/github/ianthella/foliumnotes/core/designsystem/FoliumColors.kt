package io.github.ianthella.foliumnotes.core.designsystem

import androidx.compose.ui.graphics.Color

/*
 * Palette. Each color has one job (see docs/DESIGN.md).
 * Values are fixed here; no dynamic color, so the app looks the same on every device.
 */
internal object FoliumColors {
    // Paper: the surface pen ink sits on.
    val PaperLight = Color(0xFFF7F5EF)
    val PaperDark = Color(0xFF0E0F0D)

    // Ink: body text and pen default.
    val InkLight = Color(0xFF1B1F1C)
    val InkDark = Color(0xFFE8E6DE)

    // Folium green: the single accent, used only for primary actions.
    val AccentLight = Color(0xFF2F6B4F)
    val AccentDark = Color(0xFF7FC4A0)

    // Quiet line: rules, dividers, template lines.
    val RuleLight = Color(0xFFD9D6CC)
    val RuleDark = Color(0xFF2A2E2B)

    // Semantic colors. Always paired with text or an icon, never color alone.
    val ErrorLight = Color(0xFFA33A2E)
    val ErrorDark = Color(0xFFF08A7E)
}
