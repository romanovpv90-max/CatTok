
package com.cattok.app

import android.annotation.SuppressLint
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.abs

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CatTokApp()
        }
    }
}

data class CatVideo(
    val title: String,
    val embedUrl: String,
    val host: String
)

@SuppressLint("SetJavaScriptEnabled")
class SwipeWebView(
    context: android.content.Context
) : WebView(context) {

    var onSwipe: ((Boolean) -> Unit)? = null
    private var startY = 0f

    init {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.mediaPlaybackRequiresUserGesture = false
        settings.loadWithOverviewMode = true
        settings.useWideViewPort = true

        webChromeClient = WebChromeClient()
        webViewClient = WebViewClient()
        setBackgroundColor(android.graphics.Color.BLACK)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                startY = event.y
            }

            MotionEvent.ACTION_UP -> {
                val difference = event.y - startY

                if (abs(difference) > 120) {
                    onSwipe?.invoke(difference < 0)
                }
            }
        }

        return super.onTouchEvent(event)
    }

    fun showVideo(embedUrl: String) {
        val html = """
            <!DOCTYPE html>
            <html>
            <head>
                <meta name="viewport"
                    content="width=device-width, initial-scale=1.0">
                <style>
                    html, body {
                        margin: 0;
                        padding: 0;
                        width: 100%;
                        height: 100%;
                        background: black;
                        overflow: hidden;
                    }
                    iframe {
                        width: 100%;
                        height: 100%;
                        border: 0;
                    }
                </style>
            </head>
            <body>
                <iframe
                    src="$embedUrl"
                    allow="autoplay; fullscreen; picture-in-picture"
                    allowfullscreen>
                </iframe>
            </body>
            </html>
        """.trimIndent()

        loadDataWithBaseURL(
            "https://sepiasearch.org",
            html,
            "text/html",
            "UTF-8",
            null
        )
    }
}

@Composable
fun CatTokApp() {
    val videos = remember { mutableStateListOf<CatVideo>() }

    var current by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var page by remember { mutableIntStateOf(0) }

    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    fun loadVideos() {
        if (loading) return

        loading = true
        error = ""

        Thread {
            try {
                val search = URLEncoder.encode("cats", "UTF-8")
                val address =
                    "https://sepiasearch.org/api/v1/search/videos" +
                    "?search=$search&count=20&start=${page * 20}" +
                    "&nsfw=false&sort=-match"

                val connection =
                    URL(address).openConnection() as HttpURLConnection

                connection.requestMethod = "GET"
                connection.connectTimeout = 15000
                connection.readTimeout = 15000
                connection.setRequestProperty(
                    "Accept",
                    "application/json"
                )

                val response = connection.inputStream
                    .bufferedReader()
                    .use { it.readText() }

                connection.disconnect()

                val data = JSONObject(response)
                    .optJSONArray("data")

                val found = mutableListOf<CatVideo>()

                if (data != null) {
                    for (i in 0 until data.length()) {
                        val item = data.optJSONObject(i) ?: continue

                        if (item.optBoolean("nsfw", false)) continue

                        val embedPath =
                            item.optString("embedPath", "")

                        val account =
                            item.optJSONObject("account")

                        val host = account?.optString("host", "")
                            ?.takeIf { it.isNotBlank() }
                            ?: item.optString("host", "")

                        if (embedPath.isBlank() || host.isBlank()) {
                            continue
                        }

                        val embedUrl = if (
                            embedPath.startsWith("https://")
                        ) {
                            embedPath
                        } else {
                            "https://$host$embedPath"
                        }

                        found.add(
                            CatVideo(
                                title = item.optString(
                                    "name",
                                    "Котик"
                                ),
                                embedUrl = embedUrl,
                                host = host
                            )
                        )
                    }
                }

                mainHandler.post {
                    if (found.isNotEmpty()) {
                        videos.addAll(found)
                        page++
                    } else if (videos.isEmpty()) {
                        error = "Видео пока не найдены."
                    }

                    loading = false
                }

            } catch (e: Exception) {
                mainHandler.post {
                    error = "Не удалось загрузить видео. Проверь интернет."
                    loading = false
                }
            }
        }.start()
    }

    LaunchedEffect(Unit) {
        loadVideos()
    }

    val webView = remember {
        SwipeWebView(
            androidx.compose.ui.platform.LocalContext.current
        )
    }

    val activeVideo = videos.getOrNull(current)

    MaterialTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            AndroidView(
                factory = { webView },
                modifier = Modifier.fillMaxSize(),
                update = { view ->
                    view.onSwipe = { next ->
                        if (next) {
                            if (current < videos.lastIndex) {
                                current++
                            } else if (!loading) {
                                loadVideos()
                            }
                        } else if (current > 0) {
                            current--
                        }
                    }

                    val video = activeVideo

                    if (
                        video != null &&
                        view.tag != video.embedUrl
                    ) {
                        view.tag = video.embedUrl
                        view.showVideo(video.embedUrl)
                    }
                }
            )

            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(20.dp)
            ) {
                Text(
                    text = "CatTok",
                    color = Color.White,
                    fontSize = 30.sp
                )

                Text(
                    text = "Только коты. Ничего лишнего.",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 13.sp
                )
            }

            if (loading && videos.isEmpty()) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = Color.White
                )
            }

            if (error.isNotEmpty() && videos.isEmpty()) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = error,
                        color = Color.White,
                        fontSize = 15.sp
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Попробуем ещё раз при следующем запуске",
                        color = Color.LightGray,
                        fontSize = 12.sp
                    )
                }
            }

            if (activeVideo != null) {
                Text(
                    text = activeVideo.title,
                    color = Color.White,
                    fontSize = 15.sp,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(20.dp)
                        .fillMaxWidth(0.85f)
                )
            }

            Text(
                text = "Свайп вверх / вниз",
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 12.sp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp)
            )
        }
    }
}
