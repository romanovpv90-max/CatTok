package com.cattok.app

import android.annotation.SuppressLint
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.webkit.CookieManager
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.setFlags(
            android.view.WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            android.view.WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
        )

        setContent {
            MaterialTheme {
                CatTokApp()
            }
        }
    }
}

data class CatVideo(
    val name: String,
    val embedUrl: String,
    val channel: String
)

@Composable
fun CatTokApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var videos by remember { mutableStateOf<List<CatVideo>>(emptyList()) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    var playerStatus by remember {
        mutableStateOf("Ожидание загрузки плеера")
    }

    val webView = remember(context) {
        SwipeWebView(context)
    }

    suspend fun loadVideos() {
        if (loading) return

        loading = true
        errorMessage = ""

        try {
            val newVideos = withContext(Dispatchers.IO) {
                searchCatVideos()
            }

            if (newVideos.isNotEmpty()) {
                videos = newVideos
                currentIndex = 0
                playerStatus = "Список видео загружен"
            } else {
                errorMessage = "Видео пока не найдены."
            }
        } catch (e: Exception) {
            errorMessage = "Ошибка поиска: ${e.message}"
        } finally {
            loading = false
        }
    }

    LaunchedEffect(Unit) {
        loadVideos()
    }

    val currentVideo = videos.getOrNull(currentIndex)

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color.Black
    ) {
        Box(modifier = Modifier.fillMaxSize()) {

            if (currentVideo != null) {

                AndroidView(
                    factory = { webView },
                    modifier = Modifier.fillMaxSize(),
                    update = { view ->

                        view.onSwipe = { direction ->
                            if (
                                direction > 0 &&
                                currentIndex < videos.lastIndex
                            ) {
                                currentIndex++
                                playerStatus = "Переключаем видео..."
                            } else if (
                                direction < 0 &&
                                currentIndex > 0
                            ) {
                                currentIndex--
                                playerStatus = "Переключаем видео..."
                            }
                        }

                        view.onPlayerStatus = { message ->
                            playerStatus = message
                        }

                        if (view.tag != currentVideo.embedUrl) {
                            view.tag = currentVideo.embedUrl

                            playerStatus =
                                "Открываем PeerTube в режиме web-video..."

                            view.loadUrl(
                                buildPlayerUrl(currentVideo.embedUrl)
                            )
                        }
                    }
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .background(Color(0xDD000000))
                        .padding(14.dp)
                ) {
                    Text(
                        text = currentVideo.name,
                        color = Color.White,
                        fontSize = 18.sp
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = currentVideo.channel,
                        color = Color.LightGray,
                        fontSize = 13.sp
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Диагностика: $playerStatus",
                        color = Color.Yellow,
                        fontSize = 12.sp
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "${currentIndex + 1} / ${videos.size}",
                        color = Color.LightGray,
                        fontSize = 11.sp
                    )
                }

                Text(
                    text = "CatTok",
                    color = Color.White,
                    fontSize = 24.sp,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(18.dp)
                )

            } else {

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "🐱 CatTok",
                        color = Color.White,
                        fontSize = 32.sp
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    if (loading) {
                        CircularProgressIndicator(
                            color = Color.White
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "Ищем видео с котиками...",
                            color = Color.White
                        )
                    } else {
                        Text(
                            text = errorMessage.ifEmpty {
                                "Загружаем видео..."
                            },
                            color = Color.White,
                            fontSize = 15.sp
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        Button(
                            onClick = {
                                scope.launch {
                                    loadVideos()
                                }
                            }
                        ) {
                            Text("Повторить поиск")
                        }
                    }
                }
            }

            if (loading && currentVideo != null) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(18.dp),
                    color = Color.White
                )
            }
        }
    }
}

private fun buildPlayerUrl(originalUrl: String): String {
    return Uri.parse(originalUrl)
        .buildUpon()
        .appendQueryParameter("autoplay", "1")
        .appendQueryParameter("muted", "1")
        .appendQueryParameter("p2p", "0")
        .appendQueryParameter("mode", "web-video")
        .build()
        .toString()
}

private fun searchCatVideos(): List<CatVideo> {
    val query = URLEncoder.encode("cats", "UTF-8")

    val url = URL(
        "https://sepiasearch.org/api/v1/search/videos" +
            "?search=$query&count=20&start=0&nsfw=false&sort=-match"
    )

    val connection = url.openConnection() as HttpURLConnection

    try {
        connection.requestMethod = "GET"
        connection.connectTimeout = 15000
        connection.readTimeout = 20000

        connection.setRequestProperty(
            "User-Agent",
            "CatTok Android App"
        )

        connection.setRequestProperty(
            "Accept",
            "application/json"
        )

        val responseCode = connection.responseCode

        if (responseCode !in 200..299) {
            throw Exception("Server error: $responseCode")
        }

        val response = connection.inputStream
            .bufferedReader()
            .use { it.readText() }

        val json = JSONObject(response)
        val data = json.optJSONArray("data")
            ?: return emptyList()

        val result = mutableListOf<CatVideo>()

        for (i in 0 until data.length()) {
            val item = data.optJSONObject(i) ?: continue

            val name = item.optString(
                "name",
                "Видео с котиком"
            )

            var embedUrl = item.optString("embedUrl", "")

            if (embedUrl.isBlank()) {
                val embedPath = item.optString("embedPath", "")
                var host = item.optString("host", "")

                if (host.isBlank()) {
                    host = item.optJSONObject("account")
                        ?.optString("host", "") ?: ""
                }

                if (host.isBlank()) {
                    val videoUrl = item.optString("url", "")

                    if (videoUrl.isNotBlank()) {
                        try {
                            host = URL(videoUrl).host
                        } catch (_: Exception) {
                        }
                    }
                }

                if (embedPath.isNotBlank()) {
                    embedUrl = if (
                        embedPath.startsWith("http://") ||
                        embedPath.startsWith("https://")
                    ) {
                        embedPath
                    } else {
                        if (host.isBlank()) continue
                        "https://$host$embedPath"
                    }
                } else {
                    val shortUUID = item.optString("shortUUID", "")

                    if (host.isBlank() || shortUUID.isBlank()) {
                        continue
                    }

                    embedUrl =
                        "https://$host/videos/embed/$shortUUID"
                }
            }

            if (
                !embedUrl.startsWith("https://") &&
                !embedUrl.startsWith("http://")
            ) {
                continue
            }

            val account = item.optJSONObject("account")

            val channel = account?.optString(
                "displayName",
                account.optString("name", "PeerTube")
            ) ?: "PeerTube"

            result.add(
                CatVideo(
                    name = name,
                    embedUrl = embedUrl,
                    channel = channel
                )
            )
        }

        return result

    } finally {
        connection.disconnect()
    }
}

@SuppressLint("SetJavaScriptEnabled")
class SwipeWebView(
    context: android.content.Context
) : WebView(context) {

    var onSwipe: ((Int) -> Unit)? = null
    var onPlayerStatus: ((String) -> Unit)? = null

    private var startY = 0f

    init {
        setLayerType(View.LAYER_TYPE_HARDWARE, null)

        CookieManager.getInstance().setAcceptCookie(true)

        CookieManager.getInstance()
            .setAcceptThirdPartyCookies(this, true)

        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.databaseEnabled = true

        settings.mediaPlaybackRequiresUserGesture = false

        settings.loadWithOverviewMode = true
        settings.useWideViewPort = true

        settings.allowContentAccess = true
        settings.cacheMode = WebSettings.LOAD_DEFAULT

        settings.mixedContentMode =
            WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE

        webChromeClient = object : WebChromeClient() {

            override fun onConsoleMessage(
                consoleMessage: ConsoleMessage
            ): Boolean {
                if (
                    consoleMessage.messageLevel() ==
                    ConsoleMessage.MessageLevel.ERROR
                ) {
                    post {
                        onPlayerStatus?.invoke(
                            "Ошибка плеера: ${
                                consoleMessage.message().take(150)
                            }"
                        )
                    }
                }

                return true
            }
        }

        webViewClient = object : WebViewClient() {

            override fun onPageStarted(
                view: WebView,
                url: String,
                favicon: android.graphics.Bitmap?
            ) {
                super.onPageStarted(view, url, favicon)

                onPlayerStatus?.invoke(
                    "Страница загружается..."
                )
            }

            override fun onPageFinished(
                view: WebView,
                url: String
            ) {
                super.onPageFinished(view, url)

                val host = try {
                    URL(url).host
                } catch (_: Exception) {
                    url
                }

                onPlayerStatus?.invoke(
                    "Страница загружена: $host"
                )
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError
            ) {
                super.onReceivedError(view, request, error)

                if (request.isForMainFrame) {
                    onPlayerStatus?.invoke(
                        "Ошибка загрузки: ${error.description}"
                    )
                }
            }

            override fun onReceivedHttpError(
                view: WebView,
                request: WebResourceRequest,
                errorResponse: WebResourceResponse
            ) {
                super.onReceivedHttpError(
                    view,
                    request,
                    errorResponse
                )

                if (request.isForMainFrame) {
                    onPlayerStatus?.invoke(
                        "HTTP ошибка: ${errorResponse.statusCode}"
                    )
                }
            }
        }

        setBackgroundColor(android.graphics.Color.BLACK)
    }

    override fun onTouchEvent(
        event: android.view.MotionEvent
    ): Boolean {
        when (event.action) {
            android.view.MotionEvent.ACTION_DOWN -> {
                startY = event.y
            }

            android.view.MotionEvent.ACTION_UP -> {
                val difference = startY - event.y

                if (kotlin.math.abs(difference) > 140) {
                    if (difference > 0) {
                        onSwipe?.invoke(1)
                    } else {
                        onSwipe?.invoke(-1)
                    }
                }
            }
        }

        return super.onTouchEvent(event)
    }
}
