package com.example.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.model.ImportMode
import com.example.core.model.ReaderSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.apexDataStore: DataStore<Preferences> by preferencesDataStore(name = "apex_reader_prefs")

class ReaderPreferencesStore(private val context: Context) {

    private object Keys {
        val THEME_ID = stringPreferencesKey("theme_id")
        val CUSTOM_PAPER = longPreferencesKey("custom_paper")
        val CUSTOM_TEXT = longPreferencesKey("custom_text")
        val FONT_ID = stringPreferencesKey("font_id")
        val FONT_SIZE = floatPreferencesKey("font_size")
        val LINE_HEIGHT = floatPreferencesKey("line_height")
        val MARGIN_H = intPreferencesKey("margin_h")
        val PARAGRAPH_SPACING = intPreferencesKey("paragraph_spacing")
        val LETTER_SPACING = floatPreferencesKey("letter_spacing")
        val TEXT_ALIGNMENT = stringPreferencesKey("text_alignment")
        val ANIMATION_STYLE = stringPreferencesKey("animation_style")
        val ANIMATION_DURATION = intPreferencesKey("animation_duration")
        val FOLD_SHADOW = floatPreferencesKey("fold_shadow")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val PAPER_TEXTURE = booleanPreferencesKey("paper_texture")
        val BINDING_SHADOW = booleanPreferencesKey("binding_shadow")
        val STACKED_EDGES = booleanPreferencesKey("stacked_edges")
        val DUAL_PAGE_LANDSCAPE = booleanPreferencesKey("dual_page_landscape")
        val WARM_OVERLAY = floatPreferencesKey("warm_overlay")
        val CUSTOM_BRIGHTNESS = floatPreferencesKey("custom_brightness")
        val KEEP_AWAKE = booleanPreferencesKey("keep_awake")
        val SHOW_CLOCK_BATTERY = booleanPreferencesKey("show_clock_battery")
        val SHOW_FOOTER = booleanPreferencesKey("show_footer")
        val READING_RULER = booleanPreferencesKey("reading_ruler")
        val VOLUME_KEYS = booleanPreferencesKey("volume_keys")
        val APP_THEME = stringPreferencesKey("app_theme")
        val BOOKSHELF_STYLE = stringPreferencesKey("bookshelf_style")
        val IMPORT_MODE = stringPreferencesKey("import_mode")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val ACHIEVEMENTS = booleanPreferencesKey("achievements_enabled")
        val PRIVATE_PIN_HASH = stringPreferencesKey("private_pin_hash")
        val TTS_SPEED = floatPreferencesKey("tts_speed")
        val TTS_PITCH = floatPreferencesKey("tts_pitch")
    }

    val settingsFlow: Flow<ReaderSettings> = context.apexDataStore.data.map { prefs ->
        ReaderSettings(
            themeId = prefs[Keys.THEME_ID] ?: "kindle_cream",
            customPaperHex = prefs[Keys.CUSTOM_PAPER] ?: 0xFFF3EFE6,
            customTextHex = prefs[Keys.CUSTOM_TEXT] ?: 0xFF26231F,
            fontId = prefs[Keys.FONT_ID] ?: "literata",
            fontSizeSp = prefs[Keys.FONT_SIZE] ?: 18f,
            lineHeightMultiplier = prefs[Keys.LINE_HEIGHT] ?: 1.55f,
            marginHorizontalDp = prefs[Keys.MARGIN_H] ?: 22,
            paragraphSpacingDp = prefs[Keys.PARAGRAPH_SPACING] ?: 12,
            letterSpacingEm = prefs[Keys.LETTER_SPACING] ?: 0.01f,
            textAlignmentId = prefs[Keys.TEXT_ALIGNMENT] ?: "justify",
            animationStyleId = prefs[Keys.ANIMATION_STYLE] ?: "curl",
            animationDurationMs = prefs[Keys.ANIMATION_DURATION] ?: 420,
            foldShadowIntensity = prefs[Keys.FOLD_SHADOW] ?: 0.75f,
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
            paperTextureEnabled = prefs[Keys.PAPER_TEXTURE] ?: true,
            bindingShadowEnabled = prefs[Keys.BINDING_SHADOW] ?: true,
            stackedEdgesEnabled = prefs[Keys.STACKED_EDGES] ?: true,
            dualPageLandscape = prefs[Keys.DUAL_PAGE_LANDSCAPE] ?: true,
            warmOverlayStrength = prefs[Keys.WARM_OVERLAY] ?: 0f,
            customBrightness = prefs[Keys.CUSTOM_BRIGHTNESS] ?: -1f,
            keepScreenAwake = prefs[Keys.KEEP_AWAKE] ?: true,
            showClockAndBattery = prefs[Keys.SHOW_CLOCK_BATTERY] ?: true,
            showReadingFooter = prefs[Keys.SHOW_FOOTER] ?: true,
            readingRulerEnabled = prefs[Keys.READING_RULER] ?: false,
            volumeKeysTurnPage = prefs[Keys.VOLUME_KEYS] ?: true,
            appThemeId = prefs[Keys.APP_THEME] ?: "classic_library",
            bookshelfStyleId = prefs[Keys.BOOKSHELF_STYLE] ?: "dark_walnut",
            defaultImportMode = if (prefs[Keys.IMPORT_MODE] == "REFERENCE") ImportMode.REFERENCE else ImportMode.COPY,
            onboardingCompleted = prefs[Keys.ONBOARDING_DONE] ?: false,
            achievementsEnabled = prefs[Keys.ACHIEVEMENTS] ?: true,
            privatePinHash = prefs[Keys.PRIVATE_PIN_HASH] ?: "",
            ttsSpeed = prefs[Keys.TTS_SPEED] ?: 1.0f,
            ttsPitch = prefs[Keys.TTS_PITCH] ?: 1.0f
        )
    }

    suspend fun updateSettings(transform: (ReaderSettings) -> ReaderSettings) {
        context.apexDataStore.edit { prefs ->
            val current = ReaderSettings(
                themeId = prefs[Keys.THEME_ID] ?: "kindle_cream",
                customPaperHex = prefs[Keys.CUSTOM_PAPER] ?: 0xFFF3EFE6,
                customTextHex = prefs[Keys.CUSTOM_TEXT] ?: 0xFF26231F,
                fontId = prefs[Keys.FONT_ID] ?: "literata",
                fontSizeSp = prefs[Keys.FONT_SIZE] ?: 18f,
                lineHeightMultiplier = prefs[Keys.LINE_HEIGHT] ?: 1.55f,
                marginHorizontalDp = prefs[Keys.MARGIN_H] ?: 22,
                paragraphSpacingDp = prefs[Keys.PARAGRAPH_SPACING] ?: 12,
                letterSpacingEm = prefs[Keys.LETTER_SPACING] ?: 0.01f,
                textAlignmentId = prefs[Keys.TEXT_ALIGNMENT] ?: "justify",
                animationStyleId = prefs[Keys.ANIMATION_STYLE] ?: "curl",
                animationDurationMs = prefs[Keys.ANIMATION_DURATION] ?: 420,
                foldShadowIntensity = prefs[Keys.FOLD_SHADOW] ?: 0.75f,
                reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
                paperTextureEnabled = prefs[Keys.PAPER_TEXTURE] ?: true,
                bindingShadowEnabled = prefs[Keys.BINDING_SHADOW] ?: true,
                stackedEdgesEnabled = prefs[Keys.STACKED_EDGES] ?: true,
                dualPageLandscape = prefs[Keys.DUAL_PAGE_LANDSCAPE] ?: true,
                warmOverlayStrength = prefs[Keys.WARM_OVERLAY] ?: 0f,
                customBrightness = prefs[Keys.CUSTOM_BRIGHTNESS] ?: -1f,
                keepScreenAwake = prefs[Keys.KEEP_AWAKE] ?: true,
                showClockAndBattery = prefs[Keys.SHOW_CLOCK_BATTERY] ?: true,
                showReadingFooter = prefs[Keys.SHOW_FOOTER] ?: true,
                readingRulerEnabled = prefs[Keys.READING_RULER] ?: false,
                volumeKeysTurnPage = prefs[Keys.VOLUME_KEYS] ?: true,
                appThemeId = prefs[Keys.APP_THEME] ?: "classic_library",
                bookshelfStyleId = prefs[Keys.BOOKSHELF_STYLE] ?: "dark_walnut",
                defaultImportMode = if (prefs[Keys.IMPORT_MODE] == "REFERENCE") ImportMode.REFERENCE else ImportMode.COPY,
                onboardingCompleted = prefs[Keys.ONBOARDING_DONE] ?: false,
                achievementsEnabled = prefs[Keys.ACHIEVEMENTS] ?: true,
                privatePinHash = prefs[Keys.PRIVATE_PIN_HASH] ?: "",
                ttsSpeed = prefs[Keys.TTS_SPEED] ?: 1.0f,
                ttsPitch = prefs[Keys.TTS_PITCH] ?: 1.0f
            )
            val updated = transform(current)
            prefs[Keys.THEME_ID] = updated.themeId
            prefs[Keys.CUSTOM_PAPER] = updated.customPaperHex
            prefs[Keys.CUSTOM_TEXT] = updated.customTextHex
            prefs[Keys.FONT_ID] = updated.fontId
            prefs[Keys.FONT_SIZE] = updated.fontSizeSp
            prefs[Keys.LINE_HEIGHT] = updated.lineHeightMultiplier
            prefs[Keys.MARGIN_H] = updated.marginHorizontalDp
            prefs[Keys.PARAGRAPH_SPACING] = updated.paragraphSpacingDp
            prefs[Keys.LETTER_SPACING] = updated.letterSpacingEm
            prefs[Keys.TEXT_ALIGNMENT] = updated.textAlignmentId
            prefs[Keys.ANIMATION_STYLE] = updated.animationStyleId
            prefs[Keys.ANIMATION_DURATION] = updated.animationDurationMs
            prefs[Keys.FOLD_SHADOW] = updated.foldShadowIntensity
            prefs[Keys.REDUCED_MOTION] = updated.reducedMotion
            prefs[Keys.PAPER_TEXTURE] = updated.paperTextureEnabled
            prefs[Keys.BINDING_SHADOW] = updated.bindingShadowEnabled
            prefs[Keys.STACKED_EDGES] = updated.stackedEdgesEnabled
            prefs[Keys.DUAL_PAGE_LANDSCAPE] = updated.dualPageLandscape
            prefs[Keys.WARM_OVERLAY] = updated.warmOverlayStrength
            prefs[Keys.CUSTOM_BRIGHTNESS] = updated.customBrightness
            prefs[Keys.KEEP_AWAKE] = updated.keepScreenAwake
            prefs[Keys.SHOW_CLOCK_BATTERY] = updated.showClockAndBattery
            prefs[Keys.SHOW_FOOTER] = updated.showReadingFooter
            prefs[Keys.READING_RULER] = updated.readingRulerEnabled
            prefs[Keys.VOLUME_KEYS] = updated.volumeKeysTurnPage
            prefs[Keys.APP_THEME] = updated.appThemeId
            prefs[Keys.BOOKSHELF_STYLE] = updated.bookshelfStyleId
            prefs[Keys.IMPORT_MODE] = updated.defaultImportMode.name
            prefs[Keys.ONBOARDING_DONE] = updated.onboardingCompleted
            prefs[Keys.ACHIEVEMENTS] = updated.achievementsEnabled
            prefs[Keys.PRIVATE_PIN_HASH] = updated.privatePinHash
            prefs[Keys.TTS_SPEED] = updated.ttsSpeed
            prefs[Keys.TTS_PITCH] = updated.ttsPitch
        }
    }
}
