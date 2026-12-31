
package com.cattok.app

import android.annotation.SuppressLint
import android.net.Uri
import android.os.Bundle
import android.view.MotionEvent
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
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONTokener
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    var playerStatus by remember { mutableStateOf("Ожидание") }
    var diagnostics by remember { mutableStateOf("Диагностика ещё не запущена") }
    var diagnosticLog by remember { mutableStateOf("") }

    val createLogFile = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
                    writer.write(diagnosticLog.ifBlank { diagnostics })
                }
            } catch (e: Exception) {
                diagnostics = "Не удалось сохранить лог: ${e.message}"
            }
        }
    }

    val webView = remember(context) {
        SwipeWebView(context).apply {
            onSwipe = { direction ->
                if (direction > 0 && currentIndex < videos.lastIndex) {
                    currentIndex++
                } else if (direction < 0 && currentIndex > 0) {
                    currentIndex--
                }
            }

            onPlayerStatus = { message ->
                playerStatus = message
            }

            onDiagnostics = { message ->
                diagnostics = message
                val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
                diagnosticLog += "\n\n========== $timestamp | Видео ${currentIndex + 1} ==========\n$message"
            }
        }
    }

    suspend fun loadVideos() {
        if (loading) return

        loading = true
        errorMessage = ""

        try {
            val result = withContext(Dispatchers.IO) {
                searchCatVideos()
            }

            if (result.isNotEmpty()) {
                videos = result
                currentIndex = 0
                playerStatus = "Список видео загружен"
            } else {
                errorMessage = "Видео не найдены"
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
                        if (view.tag != currentVideo.embedUrl) {
                            view.tag = currentVideo.embedUrl
                            diagnostics = "Открываем видео: ${currentVideo.embedUrl}"
                            playerStatus = "Загрузка плеера..."

                            view.loadUrl(
                                buildPlayerUrl(currentVideo.embedUrl)
                            )
                        }
                    }
                )

                Text(
                    text = "CatTok",
                    color = Color.White,
                    fontSize = 24.sp,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(18.dp)
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .background(Color(0xE6000000))
                        .padding(10.dp)
                ) {
                    Text(
                        text = currentVideo.name,
                        color = Color.White,
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = currentVideo.channel,
                        color = Color.LightGray,
                        fontSize = 12.sp
                    )

                    Spacer(modifier = Modifier.height(5.dp))

                    Text(
                        text = "Состояние: $playerStatus",
                        color = Color.Yellow,
                        fontSize = 11.sp
                    )

                    Spacer(modifier = Modifier.height(5.dp))

                    Text(
                        text = diagnostics,
                        color = Color(0xFFB8E6FF),
                        fontSize = 10.sp,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(125.dp)
                            .verticalScroll(rememberScrollState())
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Button(
                        onClick = {
                            val fileName = "CatTok-diagnostics-" +
                                SimpleDateFormat("yyyyMMdd-HHmmss", Locale.getDefault()).format(Date()) + ".txt"
                            createLogFile.launch(fileName)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Сохранить лог")
                    }

                    Text(
                        text = "Видео ${currentIndex + 1} из ${videos.size}",
                        color = Color.LightGray,
                        fontSize = 10.sp
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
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
                        CircularProgressIndicator(color = Color.White)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Ищем видео с котиками...",
                            color = Color.White
                        )
                    } else {
                        Text(
                            text = errorMessage.ifEmpty { "Видео не загружены" },
                            color = Color.White
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        Button(
                            onClick = {
                                scope.launch { loadVideos() }
                            }
                        ) {
                            Text("Повторить поиск")
                        }
                    }
                }
            }
        }
    }
}

private fun buildPlayerUrl(originalUrl: String): String {
    return Uri.parse(originalUrl)
        .buildUpon()
        .appendQueryParameter("autoplay", "1")
        .appendQueryParameter("muted", "1")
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
        val data = json.optJSONArray("data") ?: return emptyList()
        val result = mutableListOf<CatVideo>()

        for (i in 0 until data.length()) {
            val item = data.optJSONObject(i) ?: continue

            val name = item.optString("name", "Видео с котиком")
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
                        embedPath.startsWith("https://") ||
                        embedPath.startsWith("http://")
                    ) {
                        embedPath
                    } else {
                        if (host.isBlank()) continue
                        "https://$host$embedPath"
                    }
                } else {
                    val shortUUID = item.optString("shortUUID", "")
                    if (host.isBlank() || shortUUID.isBlank()) continue

                    embedUrl = "https://$host/videos/embed/$shortUUID"
                }
            }

            if (
                !embedUrl.startsWith("https://") &&
                !embedUrl.startsWith("http://")
            ) {
                continue
            }

            val account = item.optJSONObject("account")

            val channel = if (account != null) {
                account.optString("displayName").ifBlank {
                    account.optString("name", "PeerTube")
                }
            } else {
                "PeerTube"
            }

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
    var onDiagnostics: ((String) -> Unit)? = null

    private var startY = 0f

    private val consoleErrors = mutableListOf<String>()
    private val httpErrors = mutableListOf<String>()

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
                    addConsoleError(
                        "${consoleMessage.message()} " +
                            "(${consoleMessage.sourceId()}:${consoleMessage.lineNumber()})"
                    )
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
                onPlayerStatus?.invoke("Страница загружается")
                onDiagnostics?.invoke("Загружается: $url")
                consoleErrors.clear()
                httpErrors.clear()
            }

            override fun onPageFinished(
                view: WebView,
                url: String
            ) {
                super.onPageFinished(view, url)

                onPlayerStatus?.invoke("Страница загружена")

                view.postDelayed({
                    inspectPlayer(view)
                }, 2500)

                view.postDelayed({
                    inspectPlayer(view)
                }, 6500)
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError
            ) {
                super.onReceivedError(view, request, error)

                val message =
                    "LOAD ERROR: ${error.errorCode} ${error.description}"

                if (request.isForMainFrame) {
                    onPlayerStatus?.invoke(message)
                } else {
                    addHttpError(
                        "$message | ${request.url}"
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

                val message =
                    "HTTP ${errorResponse.statusCode} " +
                        "${errorResponse.reasonPhrase} | ${request.url}"

                addHttpError(message)
            }
        }

        setBackgroundColor(android.graphics.Color.BLACK)
    }

    private fun addConsoleError(message: String) {
        post {
            if (consoleErrors.size >= 8) {
                consoleErrors.removeAt(0)
            }

            consoleErrors.add(message)
            updateErrorDisplay()
        }
    }

    private fun addHttpError(message: String) {
        post {
            if (httpErrors.size >= 8) {
                httpErrors.removeAt(0)
            }

            httpErrors.add(message)
            updateErrorDisplay()
        }
    }

    private fun updateErrorDisplay() {
        val text = buildString {
            append("ОШИБКИ СТРАНИЦЫ\n")

            if (consoleErrors.isEmpty()) {
                append("JavaScript: ошибок пока нет\n")
            } else {
                append("JavaScript:\n")
                consoleErrors.forEach {
                    append("- $it\n")
                }
            }

            if (httpErrors.isEmpty()) {
                append("Сеть: ошибок пока нет\n")
            } else {
                append("Сетевые ошибки:\n")
                httpErrors.forEach {
                    append("- $it\n")
                }
            }
        }

        onDiagnostics?.invoke(text)
    }

    private fun inspectPlayer(view: WebView) {
        val script = """
            (function() {
                try {
                    const videos = Array.from(document.querySelectorAll('video'));
                    const frames = Array.from(document.querySelectorAll('iframe'));

                    const videoInfo = videos.map((v, i) => {
                        let mediaError = "нет";
                        if (v.error) {
                            mediaError = "code=" + v.error.code +
                                ", message=" + (v.error.message || "нет текста");
                        }

                        const style = getComputedStyle(v);
                        const rect = v.getBoundingClientRect();
                        const parent = v.parentElement;
                        const parentStyle = parent ? getComputedStyle(parent) : null;
                        const parentRect = parent ? parent.getBoundingClientRect() : null;

                        return {
                            index: i,
                            src: v.getAttribute('src') || "нет",
                            currentSrc: v.currentSrc || "нет",
                            poster: v.getAttribute('poster') || "нет",
                            controls: v.controls,
                            readyState: v.readyState,
                            networkState: v.networkState,
                            paused: v.paused,
                            muted: v.muted,
                            videoWidth: v.videoWidth,
                            videoHeight: v.videoHeight,
                            error: mediaError,
                            canPlayHls: v.canPlayType('application/vnd.apple.mpegurl'),
                            canPlayMp4: v.canPlayType('video/mp4'),
                            display: style.display,
                            visibility: style.visibility,
                            opacity: style.opacity,
                            position: style.position,
                            objectFit: style.objectFit,
                            rect: {
                                x: Math.round(rect.x),
                                y: Math.round(rect.y),
                                width: Math.round(rect.width),
                                height: Math.round(rect.height)
                            },
                            parent: parent ? {
                                tag: parent.tagName,
                                display: parentStyle.display,
                                visibility: parentStyle.visibility,
                                opacity: parentStyle.opacity,
                                rect: {
                                    x: Math.round(parentRect.x),
                                    y: Math.round(parentRect.y),
                                    width: Math.round(parentRect.width),
                                    height: Math.round(parentRect.height)
                                }
                            } : null
                        };
                    });

                    const frameInfo = frames.map((f, i) => ({
                        index: i,
                        src: f.src || "нет",
                        title: f.title || "нет"
                    }));

                    const resources = performance.getEntriesByType('resource')
                        .map(r => r.name)
                        .filter(n => /\.(m3u8|mp4|webm|mpd)(\?|$)/i.test(n))
                        .slice(-12);

                    return JSON.stringify({
                        title: document.title,
                        readyState: document.readyState,
                        url: location.href,
                        videoCount: videos.length,
                        iframeCount: frames.length,
                        viewport: {
                            width: window.innerWidth,
                            height: window.innerHeight,
                            documentWidth: document.documentElement.scrollWidth,
                            documentHeight: document.documentElement.scrollHeight
                        },
                        pageBackground: getComputedStyle(document.body).backgroundColor,
                        hlsLibrary: typeof Hls,
                        videos: videoInfo,
                        iframes: frameInfo,
                        mediaResources: resources
                    });
                } catch(e) {
                    return JSON.stringify({ inspectionError: String(e) });
                }
            })();
        """.trimIndent()

        view.evaluateJavascript(script) { result ->
            try {
                val decoded = JSONTokener(result ?: "null").nextValue()
                val jsonText = decoded?.toString() ?: "Пустой ответ JavaScript"

                val pretty = try {
                    JSONObject(jsonText).toString(2)
                } catch (_: Exception) {
                    jsonText
                }

                val combined = buildString {
                    append("ДИАГНОСТИКА ПЛЕЕРА\n")
                    append(pretty)
                    append("\n\n")

                    if (consoleErrors.isNotEmpty()) {
                        append("ОШИБКИ JAVASCRIPT:\n")
                        consoleErrors.forEach {
                            append("- $it\n")
                        }
                    } else {
                        append("ОШИБКИ JAVASCRIPT: нет\n")
                    }

                    if (httpErrors.isNotEmpty()) {
                        append("\nСЕТЕВЫЕ ОШИБКИ:\n")
                        httpErrors.forEach {
                            append("- $it\n")
                        }
                    } else {
                        append("\nСЕТЕВЫЕ ОШИБКИ: нет\n")
                    }
                }

                onDiagnostics?.invoke(combined)
            } catch (e: Exception) {
                onDiagnostics?.invoke(
                    "Не удалось разобрать диагностику: ${e.message}\nОтвет: $result"
                )
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                startY = event.y
            }

            MotionEvent.ACTION_UP -> {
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
