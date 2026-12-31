package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Message
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.LocalStrings
import com.example.data.remote.BackendApiClient
import com.example.ui.components.StatusChip
import org.json.JSONObject

private sealed interface OfferwallLoadState {
    data object Loading : OfferwallLoadState
    data class Ready(val url: String) : OfferwallLoadState
    data class Error(val message: String) : OfferwallLoadState
}

private fun isOfferwallHost(uri: Uri): Boolean {
    val scheme = uri.scheme?.lowercase().orEmpty()
    val host = uri.host?.lowercase().orEmpty()
    return scheme == "https" && (host == "offerwall.gg" || host.endsWith(".offerwall.gg"))
}

private fun openInExternalBrowser(context: Context, uri: Uri) {
    val scheme = uri.scheme?.lowercase().orEmpty()
    runCatching {
        when (scheme) {
            "intent" -> {
                val intent = Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (intent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(intent)
                } else {
                    val fallback = intent.getStringExtra("browser_fallback_url")
                    if (!fallback.isNullOrBlank()) {
                        val fbIntent = Intent(Intent.ACTION_VIEW, Uri.parse(fallback)).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(fbIntent)
                    }
                }
            }
            "http", "https", "market" -> {
                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun OfferwallScreen(
    onBack: () -> Unit,
) {
    val strings = LocalStrings.current
    val isBn = strings.isBengali
    val context = LocalContext.current

    var loadState by remember { mutableStateOf<OfferwallLoadState>(OfferwallLoadState.Loading) }
    var fetchNonce by remember { mutableIntStateOf(0) }
    var pageProgress by remember { mutableIntStateOf(0) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    LaunchedEffect(fetchNonce) {
        loadState = OfferwallLoadState.Loading
        if (!BackendApiClient.awaitConfigured(6000L)) {
            loadState = OfferwallLoadState.Error(
                if (isBn) "অফারওয়াল বর্তমানে সাময়িকভাবে বন্ধ আছে। কিছুক্ষণ পর আবার চেষ্টা করুন।"
                else "Offerwall is temporarily unavailable. Please try again shortly.",
            )
            return@LaunchedEffect
        }
        val res = BackendApiClient.post("/api/offerwall/signed-url", JSONObject())
        res.onSuccess { json ->
            val signedUrl = json.optString("url").trim()
            if (signedUrl.startsWith("https://offerwall.gg/")) {
                loadState = OfferwallLoadState.Ready(signedUrl)
            } else {
                loadState = OfferwallLoadState.Error(
                    if (isBn) "বৈধ অফারওয়াল লিংক পাওয়া যায়নি।"
                    else "Invalid Offerwall link received.",
                )
            }
        }.onFailure { err ->
            loadState = OfferwallLoadState.Error(
                err.message?.takeIf { it.isNotBlank() }
                    ?: if (isBn) "অফারওয়াল লোড করা যায়নি।" else "Failed to load Offerwall.",
            )
        }
    }

    BackHandler {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            onBack()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                destroy()
            }
            webViewRef = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Top Bar (48.dp touch targets enforced)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = {
                            val wv = webViewRef
                            if (wv != null && wv.canGoBack()) wv.goBack() else onBack()
                        },
                        modifier = Modifier.testTag("offerwall_back_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = if (isBn) "পিছনে" else "Back",
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isBn) "অফারওয়াল" else "Offerwall",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (isBn) "কাজ শেষ হলে পাতা অটো যোগ হবে" else "Rewards auto-credit in Leaves on completion",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    StatusChip(
                        text = if (isBn) "অটো" else "Auto",
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(4.dp))
                    IconButton(
                        onClick = {
                            val wv = webViewRef
                            if (loadState is OfferwallLoadState.Ready && wv != null) {
                                wv.reload()
                            } else {
                                fetchNonce++
                            }
                        },
                        modifier = Modifier.testTag("offerwall_reload_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = if (isBn) "রিলোড" else "Reload",
                        )
                    }
                }
                if (pageProgress in 1..99) {
                    LinearProgressIndicator(
                        progress = { pageProgress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp),
                    )
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (val current = loadState) {
                is OfferwallLoadState.Loading -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = if (isBn) "নিরাপদ অফারওয়াল চালু হচ্ছে..." else "Preparing secure Offerwall...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                is OfferwallLoadState.Error -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(44.dp),
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = current.message,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = { fetchNonce++ },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("offerwall_retry_btn"),
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isBn) "আবার চেষ্টা করুন" else "Retry")
                        }
                    }
                }

                is OfferwallLoadState.Ready -> {
                    AndroidView(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("offerwall_webview"),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                )
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.allowFileAccess = false
                                settings.allowContentAccess = false
                                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                settings.setSupportZoom(false)
                                settings.setSupportMultipleWindows(true)
                                settings.javaScriptCanOpenWindowsAutomatically = true
                                CookieManager.getInstance().setAcceptCookie(true)
                                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        pageProgress = newProgress
                                    }

                                    override fun onCreateWindow(
                                        view: WebView?,
                                        isDialog: Boolean,
                                        isUserGesture: Boolean,
                                        resultMsg: Message?,
                                    ): Boolean {
                                        val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                                        val hostCtx = view?.context ?: context
                                        val tempWebView = WebView(hostCtx).apply {
                                            webViewClient = object : WebViewClient() {
                                                override fun shouldOverrideUrlLoading(
                                                    v: WebView?,
                                                    request: WebResourceRequest?,
                                                ): Boolean {
                                                    val targetUri = request?.url ?: return true
                                                    openInExternalBrowser(hostCtx, targetUri)
                                                    v?.destroy()
                                                    return true
                                                }
                                            }
                                        }
                                        transport.webView = tempWebView
                                        resultMsg.sendToTarget()
                                        return true
                                    }
                                }
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                    ): Boolean {
                                        val uri = request?.url ?: return false
                                        // Allow subframes (e.g. embedded captchas/widgets) inside Offerwall WebView
                                        if (!request.isForMainFrame) return false
                                        // Keep only offerwall.gg itself inside the WebView
                                        if (isOfferwallHost(uri)) return false
                                        // Any external redirect/link opens in the user's external browser
                                        openInExternalBrowser(context, uri)
                                        return true
                                    }
                                }
                                loadUrl(current.url)
                                webViewRef = this
                            }
                        },
                        update = { wv ->
                            if (wv.url.isNullOrBlank()) {
                                wv.loadUrl(current.url)
                            }
                        },
                    )
                }
            }
        }
    }
}
