package com.example.ui.detail

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.DisposableEffect
import com.example.ui.webview.AetherFullscreenCustomViewOverlay
import com.example.ui.webview.AetherWebChromeClient
import com.example.ui.webview.AetherWebViewConfig
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.domain.model.ActorLibraryMatches
import com.example.ui.components.AetherCircularWavyProgressIndicator
import com.example.ui.components.AetherTvIconButton
import com.example.ui.components.AetherTvOutlinedButton
import com.example.ui.components.dpadActivatable
import com.example.ui.theme.AetherGlassBorder
import com.example.ui.theme.AetherSurfaceElevated
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherTextSecondary
import com.example.ui.theme.AetherVoid
import com.example.ui.theme.aetherGlass

@Composable
fun ActorDetailModal(
    state: ActorLibraryMatches,
    onDismiss: () -> Unit,
    onSelectMovie: (streamId: String) -> Unit,
    onSelectSeries: (seriesId: String) -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .aetherGlass(shape = RoundedCornerShape(16.dp), alpha = 0.98f)
                .padding(20.dp)
                .testTag("actor_detail_modal")
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(78.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(AetherSurfaceElevated)
                        .border(1.5.dp, AetherTeal.copy(alpha = 0.55f), RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    val portrait = state.personDetails?.profileUrl.orEmpty().ifBlank { state.member.profileUrl }
                    if (portrait.isNotBlank()) {
                        AsyncImage(
                            model = portrait,
                            contentDescription = state.member.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            Icons.Rounded.Person,
                            contentDescription = state.member.name,
                            tint = AetherTextSecondary,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.personDetails?.name?.ifBlank { state.member.name } ?: state.member.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    if (state.member.character.isNotBlank()) {
                        Text(
                            text = "Ruolo: ${state.member.character}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AetherTeal
                        )
                    }
                    val birthMeta = listOfNotNull(
                        state.personDetails?.birthday?.takeIf { it.isNotBlank() },
                        state.personDetails?.placeOfBirth?.takeIf { it.isNotBlank() }
                    ).joinToString(" • ")
                    if (birthMeta.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = birthMeta,
                            style = MaterialTheme.typography.labelMedium,
                            color = AetherTextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                AetherTvIconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .testTag("actor_modal_close_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Chiudi")
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (state.isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AetherCircularWavyProgressIndicator(
                        modifier = Modifier.size(46.dp),
                        color = AetherTeal
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "Biografia",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = state.personDetails?.biography?.ifBlank {
                            "Biografia non disponibile su TMDB per questo interprete."
                        } ?: "Biografia non disponibile su TMDB per questo interprete.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.88f)
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    Text(
                        text = "Disponibili nella tua libreria Xtream",
                        style = MaterialTheme.typography.titleMedium,
                        color = AetherTeal,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    if (state.matchingMovies.isEmpty() && state.matchingSeries.isEmpty()) {
                        Text(
                            text = "Nessun altro film o serie TV con ${state.member.name} trovato nella playlist attiva.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AetherTextSecondary
                        )
                    } else {
                        if (state.matchingMovies.isNotEmpty()) {
                            Text(
                                text = "Film (${state.matchingMovies.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyRow(
                                contentPadding = PaddingValues(end = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(state.matchingMovies, key = { it.streamId }) { movie ->
                                    ActorLibraryPosterCard(
                                        title = movie.title,
                                        posterUrl = movie.posterUrl,
                                        isSeries = false,
                                        onClick = { onSelectMovie(movie.streamId) }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                        }

                        if (state.matchingSeries.isNotEmpty()) {
                            Text(
                                text = "Serie TV (${state.matchingSeries.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyRow(
                                contentPadding = PaddingValues(end = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(state.matchingSeries, key = { it.seriesId }) { series ->
                                    ActorLibraryPosterCard(
                                        title = series.title,
                                        posterUrl = series.coverUrl,
                                        isSeries = true,
                                        onClick = { onSelectSeries(series.seriesId) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActorLibraryPosterCard(
    title: String,
    posterUrl: String,
    isSeries: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .width(106.dp)
            .clip(shape)
            .background(
                if (focused) com.example.ui.theme.AetherButtonFocused else com.example.ui.theme.AetherButtonRest,
                shape
            )
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) com.example.ui.theme.AetherButtonBorderFocused else com.example.ui.theme.AetherButtonBorderRest,
                shape = shape
            )
            .dpadActivatable(onActivate = onClick, onFocusChange = { focused = it })
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.68f)
                .clip(RoundedCornerShape(10.dp))
                .background(AetherSurfaceElevated),
            contentAlignment = Alignment.Center
        ) {
            if (posterUrl.isNotBlank()) {
                AsyncImage(
                    model = posterUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = if (isSeries) Icons.Rounded.Tv else Icons.Rounded.Movie,
                    contentDescription = null,
                    tint = AetherTextSecondary
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Extracts a clean 11-character YouTube video ID from either a raw key (TMDB)
 * or a full YouTube URL (Xtream Codes `youtube_trailer` field).
 */
internal fun extractYoutubeVideoId(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return ""
    // Already a plain YouTube ID (usually 11 chars: letters, digits, -, _)
    if (Regex("^[A-Za-z0-9_-]{11}$").matches(trimmed)) return trimmed

    val patterns = listOf(
        Regex("[?&]v=([A-Za-z0-9_-]{11})"),
        Regex("youtu\\.be/([A-Za-z0-9_-]{11})"),
        Regex("youtube(?:-nocookie)?\\.com/embed/([A-Za-z0-9_-]{11})"),
        Regex("youtube\\.com/shorts/([A-Za-z0-9_-]{11})"),
        Regex("youtube\\.com/live/([A-Za-z0-9_-]{11})")
    )
    for (pattern in patterns) {
        val match = pattern.find(trimmed)
        if (match != null) return match.groupValues[1]
    }
    return trimmed
}

private class AetherTrailerJsBridge(
    private val onReady: () -> Unit,
    private val onError: (Int) -> Unit
) {
    @android.webkit.JavascriptInterface
    fun onPlayerReady() {
        onReady()
    }

    @android.webkit.JavascriptInterface
    fun onPlayerError(code: Int) {
        onError(code)
    }
}

private fun buildYoutubeIframeHtml(videoId: String): String {
    val safeId = videoId.replace(Regex("[^A-Za-z0-9_-]"), "")
    return """
        <!DOCTYPE html>
        <html>
        <head>
            <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
            <meta name="referrer" content="strict-origin-when-cross-origin" />
            <style>
                html, body {
                    margin: 0;
                    padding: 0;
                    width: 100%;
                    height: 100%;
                    background-color: #000000;
                    overflow: hidden;
                }
                #player {
                    position: fixed;
                    inset: 0;
                    width: 100%;
                    height: 100%;
                    border: 0;
                }
            </style>
        </head>
        <body>
            <div id="player"></div>
            <script src="https://www.youtube.com/iframe_api"></script>
            <script>
                var player;
                function onYouTubeIframeAPIReady() {
                    try {
                        player = new YT.Player('player', {
                            width: '100%',
                            height: '100%',
                            host: 'https://www.youtube-nocookie.com',
                            videoId: '$safeId',
                            playerVars: {
                                autoplay: 1,
                                playsinline: 1,
                                rel: 0,
                                modestbranding: 1,
                                enablejsapi: 1,
                                fs: 1,
                                origin: 'https://www.youtube-nocookie.com'
                            },
                            events: {
                                onReady: function(event) {
                                    if (window.AetherTrailerBridge) {
                                        window.AetherTrailerBridge.onPlayerReady();
                                    }
                                    try { event.target.playVideo(); } catch (e) {}
                                },
                                onError: function(event) {
                                    if (window.AetherTrailerBridge) {
                                        window.AetherTrailerBridge.onPlayerError(event.data || -1);
                                    }
                                }
                            }
                        });
                    } catch (e) {
                        if (window.AetherTrailerBridge) {
                            window.AetherTrailerBridge.onPlayerError(-1);
                        }
                    }
                }
                setTimeout(function() {
                    if (!window.YT || !window.YT.Player) {
                        if (window.AetherTrailerBridge) {
                            window.AetherTrailerBridge.onPlayerError(500);
                        }
                    }
                }, 9000);
            </script>
        </body>
        </html>
    """.trimIndent()
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun EmbeddedTrailerModal(
    title: String,
    youtubeKey: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val videoId = remember(youtubeKey) { extractYoutubeVideoId(youtubeKey) }
    val watchUrl = "https://www.youtube.com/watch?v=$videoId"
    var isLoading by remember(videoId) { mutableStateOf(videoId.isNotBlank()) }
    var errorCode by remember(videoId) { mutableStateOf<Int?>(if (videoId.isBlank()) -2 else null) }
    var retryNonce by remember { mutableStateOf(0) }
    var fullscreenCustomView by remember { mutableStateOf<View?>(null) }

    val trailerChromeClient = remember {
        AetherWebChromeClient(
            onEnterFullscreen = { view -> fullscreenCustomView = view },
            onExitFullscreen = { fullscreenCustomView = null }
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            trailerChromeClient.exitFullscreenIfActive()
            fullscreenCustomView = null
        }
    }

    fun openInYoutubeApp() {
        val appIntent = Intent(Intent.ACTION_VIEW, Uri.parse("vnd.youtube:$videoId"))
        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(watchUrl))
        runCatching { context.startActivity(appIntent) }
            .onFailure { runCatching { context.startActivity(webIntent) } }
    }

    Dialog(
        onDismissRequest = {
            if (!trailerChromeClient.exitFullscreenIfActive()) {
                onDismiss()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .widthIn(max = 820.dp)
                .fillMaxWidth()
                .aetherGlass(shape = RoundedCornerShape(16.dp), alpha = 0.98f)
                .padding(16.dp)
                .testTag("embedded_trailer_modal")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Trailer Ufficiale",
                        style = MaterialTheme.typography.labelMedium,
                        color = AetherTeal,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AetherTvOutlinedButton(
                        onClick = { openInYoutubeApp() },
                        modifier = Modifier.testTag("trailer_open_external_button")
                    ) {
                        Icon(
                            Icons.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("YouTube")
                    }

                    AetherTvIconButton(
                        onClick = onDismiss,
                        containerColor = Color.White.copy(alpha = 0.08f),
                        modifier = Modifier.testTag("trailer_modal_close_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Chiudi trailer")
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(AetherVoid)
                    .border(1.dp, AetherGlassBorder, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (videoId.isNotBlank() && errorCode == null) {
                    val mainHandler = remember { android.os.Handler(android.os.Looper.getMainLooper()) }
                    androidx.compose.runtime.key(videoId, retryNonce) {
                        AndroidView(
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    AetherWebViewConfig.configureHtml5WebView(
                                        webView = this,
                                        desktopMode = false
                                    )
                                    addJavascriptInterface(
                                        AetherTrailerJsBridge(
                                            onReady = {
                                                mainHandler.post { isLoading = false }
                                            },
                                            onError = { code ->
                                                mainHandler.post {
                                                    isLoading = false
                                                    errorCode = code
                                                }
                                            }
                                        ),
                                        "AetherTrailerBridge"
                                    )
                                    webChromeClient = trailerChromeClient
                                    webViewClient = object : WebViewClient() {
                                        override fun onReceivedError(
                                            view: WebView?,
                                            request: android.webkit.WebResourceRequest?,
                                            error: android.webkit.WebResourceError?
                                        ) {
                                            if (request?.isForMainFrame == true) {
                                                mainHandler.post {
                                                    isLoading = false
                                                    errorCode = error?.errorCode ?: -1
                                                }
                                            }
                                        }
                                    }
                                    loadDataWithBaseURL(
                                        "https://www.youtube-nocookie.com",
                                        buildYoutubeIframeHtml(videoId),
                                        "text/html",
                                        "utf-8",
                                        null
                                    )
                                }
                            },
                            onRelease = { webView ->
                                trailerChromeClient.exitFullscreenIfActive()
                                webView.removeJavascriptInterface("AetherTrailerBridge")
                                webView.webChromeClient = null
                                webView.stopLoading()
                                webView.loadUrl("about:blank")
                                webView.removeAllViews()
                                webView.destroy()
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                if (isLoading && errorCode == null) {
                    AetherCircularWavyProgressIndicator(
                        color = AetherTeal,
                        strokeWidth = 3.2.dp,
                        modifier = Modifier.size(42.dp)
                    )
                }

                if (errorCode != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(AetherVoid.copy(alpha = 0.92f))
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = if (errorCode == 101 || errorCode == 150 || errorCode == 152 || errorCode == 153) {
                                "Il proprietario di questo trailer non consente la riproduzione incorporata."
                            } else {
                                "Impossibile caricare il trailer nel player interno."
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            com.example.ui.components.AetherTvButton(
                                onClick = { openInYoutubeApp() },
                                modifier = Modifier.testTag("trailer_fallback_youtube_button")
                            ) {
                                Icon(
                                    Icons.Rounded.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Guarda su YouTube")
                            }
                            AetherTvOutlinedButton(
                                onClick = {
                                    errorCode = null
                                    isLoading = true
                                    retryNonce++
                                },
                                modifier = Modifier.testTag("trailer_retry_button")
                            ) {
                                Text("Riprova")
                            }
                        }
                    }
                }
            }
        }

        fullscreenCustomView?.let { customView ->
            AetherFullscreenCustomViewOverlay(
                customView = customView,
                onExitFullscreen = {
                    trailerChromeClient.exitFullscreenIfActive()
                }
            )
        }
        }
    }
}
