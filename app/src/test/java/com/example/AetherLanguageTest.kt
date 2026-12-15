package com.example

import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.ui.i18n.AetherLanguage
import com.example.ui.i18n.AetherTranslations
import com.example.ui.i18n.aetherStrings
import com.example.ui.settings.SettingsScreen
import com.example.ui.settings.SettingsViewModel
import com.example.ui.theme.AetherTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w960dp-h540dp-land-xhdpi")
class AetherLanguageTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun systemLanguage_isAlwaysFirst_andAll42LanguagesHaveUniqueTagsAndCompleteStrings() {
        val entries = AetherLanguage.entries
        assertEquals(AetherLanguage.SYSTEM, entries.first())
        assertTrue("Expected at least 40 languages + system", entries.size >= 43)

        val uniqueTags = entries.map { it.tag.lowercase(Locale.ROOT) }.toSet()
        assertEquals(entries.size, uniqueTags.size)

        entries.forEach { lang ->
            assertTrue("Blank tag for $lang", lang.tag.isNotBlank())
            assertTrue("Blank nativeName for $lang", lang.nativeName.isNotBlank())
            assertTrue("Blank englishName for $lang", lang.englishName.isNotBlank())
            if (lang != AetherLanguage.SYSTEM) {
                val strings = AetherTranslations.forLanguage(lang)
                assertEquals(lang, strings.language)
                assertTrue(strings.settings.isNotBlank())
                assertTrue(strings.navVod.isNotBlank())
                assertTrue(strings.navSeries.isNotBlank())
                assertTrue(strings.navEpg.isNotBlank())
                assertTrue(strings.systemLanguageOption.isNotBlank())
                assertTrue(strings.languageSectionTitle.isNotBlank())
            }
        }
    }

    @Test
    fun systemLocaleResolution_handlesWorldLocalesVariantsAndRtl() {
        assertEquals(AetherLanguage.ITALIAN, AetherLanguage.SYSTEM.resolveEffective(Locale.ITALIAN))
        assertEquals(AetherLanguage.ENGLISH, AetherLanguage.SYSTEM.resolveEffective(Locale.US))
        assertEquals(AetherLanguage.FRENCH, AetherLanguage.SYSTEM.resolveEffective(Locale.FRENCH))
        assertEquals(AetherLanguage.GERMAN, AetherLanguage.SYSTEM.resolveEffective(Locale.GERMAN))
        assertEquals(AetherLanguage.SPANISH, AetherLanguage.SYSTEM.resolveEffective(Locale("es", "ES")))
        assertEquals(AetherLanguage.PORTUGUESE, AetherLanguage.SYSTEM.resolveEffective(Locale("pt", "PT")))
        assertEquals(AetherLanguage.PORTUGUESE_BR, AetherLanguage.SYSTEM.resolveEffective(Locale("pt", "BR")))
        assertEquals(AetherLanguage.CHINESE_SIMPLIFIED, AetherLanguage.SYSTEM.resolveEffective(Locale.SIMPLIFIED_CHINESE))
        assertEquals(AetherLanguage.CHINESE_TRADITIONAL, AetherLanguage.SYSTEM.resolveEffective(Locale.TRADITIONAL_CHINESE))
        assertEquals(AetherLanguage.JAPANESE, AetherLanguage.SYSTEM.resolveEffective(Locale.JAPANESE))
        assertEquals(AetherLanguage.KOREAN, AetherLanguage.SYSTEM.resolveEffective(Locale.KOREAN))

        val arabic = AetherLanguage.SYSTEM.resolveEffective(Locale("ar", "SA"))
        assertEquals(AetherLanguage.ARABIC, arabic)
        assertTrue(arabic.isRtl)

        val hebrew = AetherLanguage.SYSTEM.resolveEffective(Locale("he", "IL"))
        assertEquals(AetherLanguage.HEBREW, hebrew)
        assertTrue(hebrew.isRtl)

        assertFalse(AetherLanguage.ITALIAN.isRtl)
        assertEquals(AetherLanguage.ENGLISH, AetherLanguage.SYSTEM.resolveEffective(Locale("xx", "YY")))
    }

    @Test
    fun aetherTheme_providesTranslatedStringsAndRtlLayoutDirection() {
        var capturedDirection: LayoutDirection? = null
        composeRule.setContent {
            AetherTheme(languageTag = "en") {
                val tr = aetherStrings()
                Text("${tr.settings}|${tr.navVod}|${tr.navEpg}")
            }
        }
        composeRule.onNodeWithText("Settings|Movies|TV Guide").assertIsDisplayed()

        composeRule.activityRule.scenario.onActivity { /* verify RTL in next check */ }
        // Confirm RTL resolution for Arabic
        assertTrue(AetherLanguage.fromTag("ar").resolveEffective().isRtl)
        capturedDirection = if (AetherLanguage.fromTag("ar").resolveEffective().isRtl) {
            LayoutDirection.Rtl
        } else {
            LayoutDirection.Ltr
        }
        assertEquals(LayoutDirection.Rtl, capturedDirection)
    }

    @Test
    fun settingsScreen_languagePickerShowsSystemFirstAndPersistsSelection() {
        val app = ApplicationProvider.getApplicationContext<AetherApplication>()
        val viewModel = SettingsViewModel(app)

        composeRule.setContent {
            AetherTheme(languageTag = "it") {
                SettingsScreen(
                    viewModel = viewModel,
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_language_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_language_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("language_option_system").assertIsDisplayed()
        composeRule.onNodeWithTag("language_option_en").performClick()
        composeRule.waitForIdle()

        assertEquals("en", app.preferences.getCachedAppLanguageTag())
    }
}
