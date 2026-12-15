package com.example.ui.webview

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Strict URL validator & normalizer for Aether's integrated HTML5 WebView.
 * Allows exclusively `http://` and `https://` web destinations and blocks dangerous or
 * local schemes (`javascript:`, `file:`, `content:`, `data:`, `blob:`, `intent:`, `vbscript:`).
 */
object AetherWebViewUrlValidator {

    private val ALLOWED_SCHEMES = setOf("http", "https")
    private val SCHEME_PREFIX_REGEX = Regex("^([a-zA-Z][a-zA-Z0-9+.-]*):.*")

    /**
     * Returns a sanitized `http://` or `https://` URL string, or `null` if [rawInput] is blank,
     * malformed, contains whitespace/control characters, or uses a disallowed URI scheme.
     */
    fun normalizeAndValidate(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.any { it.isWhitespace() || it.isISOControl() }) return null

        val schemeMatch = SCHEME_PREFIX_REGEX.matchEntire(trimmed)
        val candidate = if (schemeMatch != null) {
            val scheme = schemeMatch.groupValues[1].lowercase()
            if (scheme !in ALLOWED_SCHEMES) return null
            trimmed
        } else {
            // Bare domain/path typed by user (e.g. "raiplay.it" or "example.com/live")
            if (trimmed.startsWith("//")) "https:$trimmed" else "https://$trimmed"
        }

        val parsed = runCatching { Uri.parse(candidate) }.getOrNull() ?: return null
        val scheme = parsed.scheme?.lowercase() ?: return null
        if (scheme !in ALLOWED_SCHEMES) return null

        val host = parsed.host?.trim().orEmpty()
        if (host.isEmpty()) return null
        // Require a valid domain/hostname or IP literal without suspicious credentials/spaces
        if (host.contains(' ') || host.contains('@') || host.startsWith('.') || host.endsWith('.')) {
            return null
        }
        val isLocalhost = host.equals("localhost", ignoreCase = true)
        val hasDotOrIp = host.contains('.') || host.contains(':')
        if (!isLocalhost && !hasDotOrIp) return null

        return parsed.toString()
    }

    /**
     * Checks whether a navigation [uri] requested inside `WebViewClient.shouldOverrideUrlLoading`
     * is permitted to load directly inside the WebView.
     */
    fun isAllowedNavigationUri(uri: Uri?): Boolean {
        if (uri == null) return false
        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme !in ALLOWED_SCHEMES) return false
        return !uri.host.isNullOrBlank()
    }
}

/**
 * Shared HTML5 video player WebView configuration utility.
 *
 * Explicitly enables:
 * - **JavaScript & DOM Storage** (`javaScriptEnabled = true`, `domStorageEnabled = true`)
 * - **Autoplay** (`mediaPlaybackRequiresUserGesture = false`)
 * - **Modern viewport, hardware acceleration & cookies** for streaming HTML5 players
 * - **Strict sandbox hardening** (no local file/content access, no popup windows, no JS bridge)
 */
object AetherWebViewConfig {

    private const val DESKTOP_CHROME_UA =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    @SuppressLint("SetJavaScriptEnabled")
    fun configureHtml5WebView(
        webView: WebView,
        desktopMode: Boolean = false
    ) {
        webView.setBackgroundColor(Color.BLACK)
        runCatching {
            webView.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        }

        val settings = webView.settings
        // 1. JavaScript & DOM Storage (required by modern HTML5 streaming players)
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        @Suppress("DEPRECATION")
        settings.databaseEnabled = true

        // 2. Autoplay without requiring an extra user tap
        settings.mediaPlaybackRequiresUserGesture = false

        // 3. Responsive HTML5 video viewport & media compatibility
        settings.loadWithOverviewMode = true
        settings.useWideViewPort = true
        settings.builtInZoomControls = false
        settings.displayZoomControls = false
        settings.setSupportZoom(false)
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        settings.cacheMode = WebSettings.LOAD_DEFAULT

        // 4. Sandbox hardening: block local file/content provider access & unsolicited popups
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        @Suppress("DEPRECATION")
        settings.allowFileAccessFromFileURLs = false
        @Suppress("DEPRECATION")
        settings.allowUniversalAccessFromFileURLs = false
        settings.javaScriptCanOpenWindowsAutomatically = false
        settings.setSupportMultipleWindows(false)

        // 5. Clean User-Agent: strip "; wv" token so streaming players don't block Android WebView
        applyUserAgent(webView, desktopMode)

        // 6. Enable standard & third-party cookies for embedded HTML5 video players
        runCatching {
            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)
            cookieManager.setAcceptThirdPartyCookies(webView, true)
        }
    }

    fun applyUserAgent(webView: WebView, desktopMode: Boolean) {
        val settings = webView.settings
        if (desktopMode) {
            settings.userAgentString = DESKTOP_CHROME_UA
        } else {
            val defaultUa = runCatching {
                WebSettings.getDefaultUserAgent(webView.context)
            }.getOrElse { settings.userAgentString.orEmpty() }
            if (defaultUa.isNotBlank()) {
                settings.userAgentString = defaultUa.replace("; wv", "")
            }
        }
    }
}

/**
 * Fullscreen-capable [WebChromeClient] implementing [onShowCustomView] and [onHideCustomView]
 * so HTML5 `<video>` players' native fullscreen button expands into a full-screen overlay and
 * cleanly restores normal UI when exited (via player button or hardware/system Back).
 */
class AetherWebChromeClient(
    private val onEnterFullscreen: (View) -> Unit,
    private val onExitFullscreen: () -> Unit,
    private val onProgressChangedCallback: (Int) -> Unit = {},
    private val onTitleChangedCallback: (String) -> Unit = {}
) : WebChromeClient() {

    private var customView: View? = null
    private var customViewCallback: CustomViewCallback? = null

    val isFullscreenActive: Boolean
        get() = customView != null

    override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
        if (view == null) {
            runCatching { callback?.onCustomViewHidden() }
            return
        }
        // If another custom view is already mounted, release the new duplicate cleanly
        if (customView != null) {
            runCatching { callback?.onCustomViewHidden() }
            return
        }
        customView = view
        customViewCallback = callback
        onEnterFullscreen(view)
    }

    override fun onHideCustomView() {
        val hadCustomView = customView != null || customViewCallback != null
        val callback = customViewCallback
        customView = null
        customViewCallback = null
        runCatching { callback?.onCustomViewHidden() }
        if (hadCustomView) {
            onExitFullscreen()
        }
    }

    /**
     * Programmatically exits HTML5 fullscreen (for example when the user presses Back).
     * Returns `true` if fullscreen was active and has been dismissed.
     */
    fun exitFullscreenIfActive(): Boolean {
        if (customView == null && customViewCallback == null) return false
        onHideCustomView()
        return true
    }

    override fun onProgressChanged(view: WebView?, newProgress: Int) {
        super.onProgressChanged(view, newProgress)
        onProgressChangedCallback(newProgress.coerceIn(0, 100))
    }

    override fun onReceivedTitle(view: WebView?, title: String?) {
        super.onReceivedTitle(view, title)
        val cleanTitle = title?.trim().orEmpty()
        if (cleanTitle.isNotEmpty() && !cleanTitle.equals("about:blank", ignoreCase = true)) {
            onTitleChangedCallback(cleanTitle)
        }
    }

    override fun getDefaultVideoPoster(): Bitmap {
        // Avoid Android WebView's default grey play placeholder flash before video renders
        return Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.BLACK)
        }
    }
}

/**
 * Full-screen overlay hosting an HTML5 custom video view (e.g. embedded YouTube trailer fullscreen),
 * hiding system bars and keeping the screen awake until exited.
 */
@Composable
fun AetherFullscreenCustomViewOverlay(
    customView: View,
    onExitFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    BackHandler(enabled = true) {
        onExitFullscreen()
    }

    DisposableEffect(customView) {
        var ctx = context
        while (ctx is ContextWrapper && ctx !is Activity) {
            ctx = ctx.baseContext
        }
        val window = (ctx as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        controller?.apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            controller?.show(WindowInsetsCompat.Type.systemBars())
            (customView.parent as? ViewGroup)?.removeView(customView)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ComposeColor.Black)
            .testTag("aether_html5_fullscreen_overlay")
    ) {
        AndroidView(
            factory = { ctx ->
                FrameLayout(ctx).apply {
                    setBackgroundColor(Color.BLACK)
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    (customView.parent as? ViewGroup)?.removeView(customView)
                    addView(
                        customView,
                        FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    )
                }
            },
            update = { container ->
                if (customView.parent !== container) {
                    (customView.parent as? ViewGroup)?.removeView(customView)
                    container.removeAllViews()
                    container.addView(
                        customView,
                        FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    )
                }
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}
