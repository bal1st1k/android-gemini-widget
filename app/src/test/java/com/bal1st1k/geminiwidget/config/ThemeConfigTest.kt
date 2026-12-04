package com.bal1st1k.geminiwidget.config

import com.bal1st1k.geminiwidget.R
import com.bal1st1k.geminiwidget.widget.AssistantWidgetProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeConfigTest {

    @Test
    fun defaultsFor_providesDistinctValidPalettesForAllEightStyles() {
        val allDefaults = AssistantStyle.values().map { ThemeConfig.defaultsFor(it) }

        assertEquals(8, allDefaults.size)
        assertEquals(8, allDefaults.map { it.style }.toSet().size)
        assertEquals(8, allDefaults.map { it.backgroundColor }.toSet().size)

        val console = ThemeConfig.defaultsFor(AssistantStyle.CONSOLE)
        assertEquals(2f, console.style.cornerRadiusDp, 0.001f)
        assertEquals(1f, console.style.borderWidthDp, 0.001f)
        assertTrue(console.style.isDarkDefault)
        assertFalse(console.isLightBackground)

        val aiWeb = ThemeConfig.defaultsFor(AssistantStyle.AI_WEB)
        assertEquals(16f, aiWeb.style.cornerRadiusDp, 0.001f)
        assertTrue(aiWeb.style.isDarkDefault)
        assertFalse(aiWeb.isLightBackground)

        val minimal = ThemeConfig.defaultsFor(AssistantStyle.MINIMAL)
        assertEquals(0f, minimal.style.borderWidthDp, 0.001f)
        assertFalse(minimal.style.isDarkDefault)
        assertTrue(minimal.isLightBackground)

        val paper = ThemeConfig.defaultsFor(AssistantStyle.PAPER)
        assertEquals(8f, paper.style.cornerRadiusDp, 0.001f)
        assertFalse(paper.style.isDarkDefault)
        assertTrue(paper.isLightBackground)

        val amber = ThemeConfig.defaultsFor(AssistantStyle.AMBER_PHOSPHOR)
        assertEquals(0f, amber.style.cornerRadiusDp, 0.001f)
        assertEquals(2f, amber.style.borderWidthDp, 0.001f)
        assertTrue(amber.style.isDarkDefault)
        assertFalse(amber.isLightBackground)
        assertEquals(0xFF0A0806.toInt(), amber.backgroundColor)
        assertEquals(0xFFFFB000.toInt(), amber.textColor)
        assertEquals(0xFFFF8C00.toInt(), amber.accentColor)

        val blueprint = ThemeConfig.defaultsFor(AssistantStyle.BLUEPRINT)
        assertEquals(2f, blueprint.style.cornerRadiusDp, 0.001f)
        assertEquals(1f, blueprint.style.borderWidthDp, 0.001f)
        assertTrue(blueprint.style.isDarkDefault)
        assertFalse(blueprint.isLightBackground)
        assertEquals(0xFF0B1D33.toInt(), blueprint.backgroundColor)
        assertEquals(0xFF22D3EE.toInt(), blueprint.accentColor)

        val sakura = ThemeConfig.defaultsFor(AssistantStyle.SAKURA)
        assertEquals(20f, sakura.style.cornerRadiusDp, 0.001f)
        assertEquals(0f, sakura.style.borderWidthDp, 0.001f)
        assertFalse(sakura.style.isDarkDefault)
        assertTrue(sakura.isLightBackground)
        assertEquals(0xFFFDF6F0.toInt(), sakura.backgroundColor)
        assertEquals(0xFFD08C8C.toInt(), sakura.accentColor)

        val noir = ThemeConfig.defaultsFor(AssistantStyle.NOIR)
        assertEquals(0f, noir.style.cornerRadiusDp, 0.001f)
        assertEquals(1f, noir.style.borderWidthDp, 0.001f)
        assertTrue(noir.style.isDarkDefault)
        assertFalse(noir.isLightBackground)
        assertEquals(0xFF000000.toInt(), noir.backgroundColor)
        assertEquals(0xFFFFFFFF.toInt(), noir.textColor)
    }

    @Test
    fun borderAndUserBubbleColors_matchNewThemeCharacters() {
        val amber = ThemeConfig.defaultsFor(AssistantStyle.AMBER_PHOSPHOR)
        val amberR = (amber.borderColor ushr 16) and 0xFF
        val amberG = (amber.borderColor ushr 8) and 0xFF
        val amberB = amber.borderColor and 0xFF
        assertTrue(amberR > amberG && amberG > amberB)
        assertNotEquals(amber.surfaceColor, amber.userBubbleColor)

        val blueprint = ThemeConfig.defaultsFor(AssistantStyle.BLUEPRINT)
        val bpR = (blueprint.borderColor ushr 16) and 0xFF
        val bpG = (blueprint.borderColor ushr 8) and 0xFF
        val bpB = blueprint.borderColor and 0xFF
        assertTrue(bpB > bpR && bpG > bpR)

        val sakura = ThemeConfig.defaultsFor(AssistantStyle.SAKURA)
        assertEquals(0, sakura.borderColor)
        assertNotEquals(sakura.surfaceColor, sakura.userBubbleColor)

        val noir = ThemeConfig.defaultsFor(AssistantStyle.NOIR)
        val noirR = (noir.borderColor ushr 16) and 0xFF
        val noirG = (noir.borderColor ushr 8) and 0xFF
        val noirB = noir.borderColor and 0xFF
        assertEquals(noirR, noirG)
        assertEquals(noirG, noirB)
        assertTrue(noirR > ((noir.surfaceColor ushr 16) and 0xFF))
    }

    @Test
    fun nightModePolicy_andScheduleResolution_workAcrossAllModes() {
        assertEquals(NightModePolicy.MANUAL, NightModePolicy.fromName(null))
        assertEquals(NightModePolicy.FOLLOW_SYSTEM, NightModePolicy.fromName("follow_system"))
        assertEquals(NightModePolicy.SCHEDULE, NightModePolicy.fromName("SCHEDULE"))

        // Default overnight schedule 20:00 -> 07:00
        assertTrue(AppConfig.isNightHour(currentHour = 20, startHour = 20, endHour = 7))
        assertTrue(AppConfig.isNightHour(currentHour = 23, startHour = 20, endHour = 7))
        assertTrue(AppConfig.isNightHour(currentHour = 0, startHour = 20, endHour = 7))
        assertTrue(AppConfig.isNightHour(currentHour = 6, startHour = 20, endHour = 7))
        assertFalse(AppConfig.isNightHour(currentHour = 7, startHour = 20, endHour = 7))
        assertFalse(AppConfig.isNightHour(currentHour = 14, startHour = 20, endHour = 7))
        assertFalse(AppConfig.isNightHour(currentHour = 19, startHour = 20, endHour = 7))

        // Same-day range 01:00 -> 06:00
        assertFalse(AppConfig.isNightHour(currentHour = 0, startHour = 1, endHour = 6))
        assertTrue(AppConfig.isNightHour(currentHour = 3, startHour = 1, endHour = 6))
        assertFalse(AppConfig.isNightHour(currentHour = 6, startHour = 1, endHour = 6))

        // Equal start and end means never active
        assertFalse(AppConfig.isNightHour(currentHour = 22, startHour = 22, endHour = 22))

        // Policy resolution
        assertEquals(
            AssistantStyle.BLUEPRINT,
            AppConfig.resolveStyle(
                policy = NightModePolicy.MANUAL,
                manualStyle = AssistantStyle.BLUEPRINT,
                dayStyle = AssistantStyle.SAKURA,
                nightStyle = AssistantStyle.NOIR,
                isSystemNight = true,
                currentHour = 22
            )
        )
        assertEquals(
            AssistantStyle.AMBER_PHOSPHOR,
            AppConfig.resolveStyle(
                policy = NightModePolicy.FOLLOW_SYSTEM,
                manualStyle = AssistantStyle.CONSOLE,
                dayStyle = AssistantStyle.SAKURA,
                nightStyle = AssistantStyle.AMBER_PHOSPHOR,
                isSystemNight = true,
                currentHour = 12
            )
        )
        assertEquals(
            AssistantStyle.SAKURA,
            AppConfig.resolveStyle(
                policy = NightModePolicy.FOLLOW_SYSTEM,
                manualStyle = AssistantStyle.CONSOLE,
                dayStyle = AssistantStyle.SAKURA,
                nightStyle = AssistantStyle.AMBER_PHOSPHOR,
                isSystemNight = false,
                currentHour = 22
            )
        )
        assertEquals(
            AssistantStyle.NOIR,
            AppConfig.resolveStyle(
                policy = NightModePolicy.SCHEDULE,
                manualStyle = AssistantStyle.CONSOLE,
                dayStyle = AssistantStyle.SAKURA,
                nightStyle = AssistantStyle.NOIR,
                isSystemNight = false,
                currentHour = 21,
                startHour = 20,
                endHour = 7
            )
        )
        assertEquals(
            AssistantStyle.SAKURA,
            AppConfig.resolveStyle(
                policy = NightModePolicy.SCHEDULE,
                manualStyle = AssistantStyle.CONSOLE,
                dayStyle = AssistantStyle.SAKURA,
                nightStyle = AssistantStyle.NOIR,
                isSystemNight = true,
                currentHour = 10,
                startHour = 20,
                endHour = 7
            )
        )

        // Quick toggle logic
        assertEquals(
            AssistantStyle.SAKURA,
            AppConfig.computeToggledStyle(
                currentActiveStyle = AssistantStyle.NOIR,
                isCurrentLightBackground = false,
                dayStyle = AssistantStyle.SAKURA,
                nightStyle = AssistantStyle.NOIR
            )
        )
        assertEquals(
            AssistantStyle.NOIR,
            AppConfig.computeToggledStyle(
                currentActiveStyle = AssistantStyle.SAKURA,
                isCurrentLightBackground = true,
                dayStyle = AssistantStyle.SAKURA,
                nightStyle = AssistantStyle.NOIR
            )
        )
        assertEquals(
            AssistantStyle.SAKURA,
            AppConfig.computeToggledStyle(
                currentActiveStyle = AssistantStyle.BLUEPRINT,
                isCurrentLightBackground = false,
                dayStyle = AssistantStyle.SAKURA,
                nightStyle = AssistantStyle.NOIR
            )
        )
    }

    @Test
    fun widgetShapesAndStrokes_coverAllEightStylesCorrectly() {
        assertEquals(R.drawable.widget_bg_zero, AssistantWidgetProvider.shapeDrawableFor(AssistantStyle.AMBER_PHOSPHOR))
        assertEquals(R.drawable.widget_bg_zero, AssistantWidgetProvider.shapeDrawableFor(AssistantStyle.NOIR))
        assertEquals(R.drawable.widget_bg_sharp, AssistantWidgetProvider.shapeDrawableFor(AssistantStyle.CONSOLE))
        assertEquals(R.drawable.widget_bg_sharp, AssistantWidgetProvider.shapeDrawableFor(AssistantStyle.BLUEPRINT))
        assertEquals(R.drawable.widget_bg_medium, AssistantWidgetProvider.shapeDrawableFor(AssistantStyle.PAPER))
        assertEquals(R.drawable.widget_bg_soft, AssistantWidgetProvider.shapeDrawableFor(AssistantStyle.AI_WEB))
        assertEquals(R.drawable.widget_bg_soft, AssistantWidgetProvider.shapeDrawableFor(AssistantStyle.MINIMAL))
        assertEquals(R.drawable.widget_bg_extra_soft, AssistantWidgetProvider.shapeDrawableFor(AssistantStyle.SAKURA))

        assertEquals(R.drawable.widget_stroke_0dp_2dp, AssistantWidgetProvider.strokeDrawableFor(AssistantStyle.AMBER_PHOSPHOR))
        assertEquals(R.drawable.widget_stroke_0dp_1dp, AssistantWidgetProvider.strokeDrawableFor(AssistantStyle.NOIR))
        assertEquals(R.drawable.widget_stroke_2dp_1dp, AssistantWidgetProvider.strokeDrawableFor(AssistantStyle.BLUEPRINT))
        assertEquals(R.drawable.widget_stroke_8dp_1dp, AssistantWidgetProvider.strokeDrawableFor(AssistantStyle.PAPER))
        assertEquals(R.drawable.widget_stroke_16dp_1dp, AssistantWidgetProvider.strokeDrawableFor(AssistantStyle.AI_WEB))
        assertNull(AssistantWidgetProvider.strokeDrawableFor(AssistantStyle.SAKURA))
        assertNull(AssistantWidgetProvider.strokeDrawableFor(AssistantStyle.MINIMAL))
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

        val nullStyle = ThemeConfig.fromJsonString(
            """{"style":null}""",
            fallbackStyle = AssistantStyle.SAKURA
        )
        assertEquals(AssistantStyle.SAKURA, nullStyle.style)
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
