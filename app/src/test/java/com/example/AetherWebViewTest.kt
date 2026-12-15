package com.example

import android.net.Uri
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebView
import androidx.test.core.app.ApplicationProvider
import com.example.ui.webview.AetherWebChromeClient
import com.example.ui.webview.AetherWebViewConfig
import com.example.ui.webview.AetherWebViewUrlValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-land-television-xhdpi")
class AetherWebViewTest {

    @Test
    fun configureHtml5WebView_enablesJsDomStorageAutoplayAndHardensSandbox() {
        val context = ApplicationProvider.getApplicationContext<AetherApplication>()
        val webView = WebView(context)

        AetherWebViewConfig.configureHtml5WebView(webView, desktopMode = false)

        val settings = webView.settings
        assertTrue("JavaScript must be enabled", settings.javaScriptEnabled)
        assertTrue("DOM Storage must be enabled", settings.domStorageEnabled)
        assertFalse(
            "Autoplay must not require a second user gesture",
            settings.mediaPlaybackRequiresUserGesture
        )
        assertFalse("Local file access must be disabled", settings.allowFileAccess)
        assertFalse("Content provider access must be disabled", settings.allowContentAccess)
        assertFalse(
            "Unsolicited popup windows must be disabled",
            settings.javaScriptCanOpenWindowsAutomatically
        )
        assertFalse(
            "Default WebView token '; wv' must be stripped from UA",
            settings.userAgentString.orEmpty().contains("; wv")
        )

        AetherWebViewConfig.applyUserAgent(webView, desktopMode = true)
        assertTrue(
            "Desktop mode should apply Chrome desktop UA",
            settings.userAgentString.orEmpty().contains("X11; Linux x86_64")
        )
    }

    @Test
    fun webChromeClient_handlesOnShowAndOnHideCustomViewFullscreenLifecycle() {
        val context = ApplicationProvider.getApplicationContext<AetherApplication>()
        val fakeVideoView = View(context)
        var enteredView: View? = null
        var exitCount = 0
        var callbackHiddenCount = 0

        val chromeClient = AetherWebChromeClient(
            onEnterFullscreen = { view -> enteredView = view },
            onExitFullscreen = { exitCount++ }
        )

        val callback = WebChromeClient.CustomViewCallback {
            callbackHiddenCount++
        }

        assertFalse(chromeClient.isFullscreenActive)
        chromeClient.onShowCustomView(fakeVideoView, callback)
        assertTrue(chromeClient.isFullscreenActive)
        assertSame(fakeVideoView, enteredView)
        assertEquals(0, exitCount)
        assertEquals(0, callbackHiddenCount)

        // Exiting via helper triggers onCustomViewHidden() and onExitFullscreen()
        assertTrue(chromeClient.exitFullscreenIfActive())
        assertFalse(chromeClient.isFullscreenActive)
        assertEquals(1, exitCount)
        assertEquals(1, callbackHiddenCount)

        // Calling again when not fullscreen is a safe no-op
        assertFalse(chromeClient.exitFullscreenIfActive())
        assertEquals(1, exitCount)
        assertNotNull(chromeClient.defaultVideoPoster)
    }

    @Test
    fun urlValidator_allowsOnlyHttpAndHttpsAndRejectsDangerousSchemes() {
        assertEquals(
            "https://www.raiplay.it",
            AetherWebViewUrlValidator.normalizeAndValidate("https://www.raiplay.it")
        )
        assertEquals(
            "http://example.com/live.html",
            AetherWebViewUrlValidator.normalizeAndValidate("http://example.com/live.html")
        )
        assertEquals(
            "https://pluto.tv",
            AetherWebViewUrlValidator.normalizeAndValidate("pluto.tv")
        )

        assertNull(AetherWebViewUrlValidator.normalizeAndValidate(""))
        assertNull(AetherWebViewUrlValidator.normalizeAndValidate("   "))
        assertNull(AetherWebViewUrlValidator.normalizeAndValidate("javascript:alert(1)"))
        assertNull(AetherWebViewUrlValidator.normalizeAndValidate("file:///etc/passwd"))
        assertNull(AetherWebViewUrlValidator.normalizeAndValidate("content://com.example/secret"))
        assertNull(AetherWebViewUrlValidator.normalizeAndValidate("data:text/html,<script>alert(1)</script>"))
        assertNull(AetherWebViewUrlValidator.normalizeAndValidate("intent://scan/#Intent;end"))
        assertNull(AetherWebViewUrlValidator.normalizeAndValidate("not a valid url"))

        assertTrue(AetherWebViewUrlValidator.isAllowedNavigationUri(Uri.parse("https://vimeo.com/123")))
        assertFalse(AetherWebViewUrlValidator.isAllowedNavigationUri(Uri.parse("javascript:void(0)")))
        assertFalse(AetherWebViewUrlValidator.isAllowedNavigationUri(Uri.parse("file:///sdcard/a.html")))
    }
}
