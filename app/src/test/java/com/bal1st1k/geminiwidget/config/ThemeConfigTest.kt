package com.bal1st1k.geminiwidget.config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeConfigTest {

    @Test
    fun defaultsFor_providesDistinctValidPalettesForAllFourStyles() {
        val allDefaults = AssistantStyle.values().map { ThemeConfig.defaultsFor(it) }

        assertEquals(4, allDefaults.size)
        assertEquals(4, allDefaults.map { it.style }.toSet().size)
        assertEquals(4, allDefaults.map { it.backgroundColor }.toSet().size)

        val console = ThemeConfig.defaultsFor(AssistantStyle.CONSOLE)
        assertEquals(2f, console.style.cornerRadiusDp, 0.001f)
        assertEquals(1f, console.style.borderWidthDp, 0.001f)
        assertFalse(console.isLightBackground)

        val aiWeb = ThemeConfig.defaultsFor(AssistantStyle.AI_WEB)
        assertEquals(16f, aiWeb.style.cornerRadiusDp, 0.001f)
        assertFalse(aiWeb.isLightBackground)

        val minimal = ThemeConfig.defaultsFor(AssistantStyle.MINIMAL)
        assertEquals(0f, minimal.style.borderWidthDp, 0.001f)
        assertTrue(minimal.isLightBackground)

        val paper = ThemeConfig.defaultsFor(AssistantStyle.PAPER)
        assertEquals(8f, paper.style.cornerRadiusDp, 0.001f)
        assertTrue(paper.isLightBackground)
    }

    @Test
    fun serialization_roundTripsAllColorsStyleAndWidgetAlpha() {
        val custom = ThemeConfig(
            style = AssistantStyle.PAPER,
            backgroundColor = 0xFF123456.toInt(),
            surfaceColor = 0xFF234567.toInt(),
            textColor = 0xFFABCDEF.toInt(),
            accentColor = 0xFFFF6B00.toInt(),
            widgetAlphaPercent = 65
        )

        val serialized = custom.toJsonString()
        val restored = ThemeConfig.fromJsonString(serialized)

        assertEquals(custom, restored)
    }

    @Test
    fun fromJsonString_handlesInvalidOrPartialJsonGracefully() {
        val fromGarbage = ThemeConfig.fromJsonString("not valid json", fallbackStyle = AssistantStyle.AI_WEB)
        assertEquals(ThemeConfig.defaultsFor(AssistantStyle.AI_WEB), fromGarbage)

        val partial = ThemeConfig.fromJsonString(
            """{"style":"MINIMAL","accentColor":"#FF00AA","widgetAlphaPercent":150}"""
        )
        val minimalDefaults = ThemeConfig.defaultsFor(AssistantStyle.MINIMAL)
        assertEquals(AssistantStyle.MINIMAL, partial.style)
        assertEquals(minimalDefaults.backgroundColor, partial.backgroundColor)
        assertEquals(minimalDefaults.surfaceColor, partial.surfaceColor)
        assertEquals(minimalDefaults.textColor, partial.textColor)
        assertEquals(0xFFFF00AA.toInt(), partial.accentColor)
        assertEquals(100, partial.safeWidgetAlphaPercent)
    }

    @Test
    fun resetToDefaults_restoresStyleDefaultsAfterCustomOverrides() {
        val customized = ThemeConfig.defaultsFor(AssistantStyle.CONSOLE).copy(
            backgroundColor = 0xFF112233.toInt(),
            accentColor = 0xFFFF00FF.toInt(),
            widgetAlphaPercent = 35
        )
        assertNotEquals(ThemeConfig.defaultsFor(AssistantStyle.CONSOLE), customized)

        val reset = ThemeConfig.resetToDefaults(customized.style)
        assertEquals(ThemeConfig.defaultsFor(AssistantStyle.CONSOLE), reset)
        assertEquals(ThemeConfig.DEFAULT_WIDGET_ALPHA_PERCENT, reset.widgetAlphaPercent)
    }

    @Test
    fun hexColorHelpers_andDerivedAlphaColors_behaveDeterministically() {
        assertEquals(0xFF4ADE80.toInt(), ThemeConfig.parseHexColor("#4ade80"))
        assertEquals(0xFF4ADE80.toInt(), ThemeConfig.parseHexColor("4ADE80"))
        assertNull(ThemeConfig.parseHexColor("#12345"))
        assertEquals("#4ADE80", ThemeConfig.formatHexColor(0xFF4ADE80.toInt()))

        val lightTheme = ThemeConfig.defaultsFor(AssistantStyle.PAPER)
        assertEquals(0xFF111111.toInt(), lightTheme.copy(accentColor = 0xFFFFFFFF.toInt()).contrastOnAccent)
        assertEquals(0xFFFFFFFF.toInt(), lightTheme.copy(accentColor = 0xFF000000.toInt()).contrastOnAccent)

        val secondaryAlpha = (lightTheme.secondaryTextColor ushr 24) and 0xFF
        val hintAlpha = (lightTheme.hintTextColor ushr 24) and 0xFF
        assertTrue(secondaryAlpha in 160..180)
        assertTrue(hintAlpha in 115..130)
    }
}
