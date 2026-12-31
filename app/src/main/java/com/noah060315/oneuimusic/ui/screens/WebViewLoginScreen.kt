package com.noah060315.oneuimusic.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.noah060315.oneuimusic.R
import com.noah060315.oneuimusic.data.model.AuthValidation
import com.noah060315.oneuimusic.ui.components.OneUiIcon
import com.noah060315.oneuimusic.ui.components.OneUiLinearProgressBar
import com.noah060315.oneuimusic.ui.components.OneUiLoadingIndicator
import com.noah060315.oneuimusic.ui.components.OneUiText
import com.noah060315.oneuimusic.ui.components.oneUiRecoilClickable
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiTheme

private const val YOUTUBE_MUSIC_ORIGIN = "https://music.youtube.com"
private const val GOOGLE_SIGN_IN_URL =
    "https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fmusic.youtube.com%2F"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebViewLoginScreen(
    isAuthenticating: Boolean,
    errorMessage: String?,
    onSignedIn: (cookie: String, visitorData: String?, dataSyncId: String?, authUser: String) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = OneUiTheme.colors
    var loadProgress by remember { mutableIntStateOf(0) }
    var isCompleting by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var captureCompleted by remember { mutableStateOf(false) }

    LaunchedEffect(errorMessage, isAuthenticating) {
        if (!isAuthenticating && !errorMessage.isNullOrBlank()) {
            isCompleting = false
            captureCompleted = false
        }
    }

    BackHandler(onBack = onBackClick)

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.let { view ->
                runCatching {
                    view.stopLoading()
                    view.webChromeClient = null
                    (view.parent as? ViewGroup)?.removeView(view)
                    view.destroy()
                }
            }
            webViewRef = null
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding(),
    ) {
        // One UI Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .testTag("login_back_button")
                    .oneUiRecoilClickable(
                        scaleDown = OneUiMotion.RecoilButtonScale,
                        shape = OneUiShapes.Pill,
                        onClick = onBackClick,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                OneUiIcon(
                    resId = R.drawable.ic_oui_back,
                    contentDescription = "Back",
                    tint = colors.onSurfaceHighest,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            OneUiIcon(
                resId = R.drawable.ic_oui_lock_outline,
                contentDescription = null,
                tint = colors.primaryHigh,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                OneUiText(
                    text = "Sign in to YouTube Music",
                    color = colors.onSurfaceHighest,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                OneUiText(
                    text = "accounts.google.com • encrypted on device",
                    color = colors.onSurfaceLowest,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .testTag("login_reload_button")
                    .oneUiRecoilClickable(
                        scaleDown = OneUiMotion.RecoilButtonScale,
                        shape = OneUiShapes.Pill,
                        onClick = {
                            captureCompleted = false
                            isCompleting = false
                            webViewRef?.reload()
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                OneUiIcon(
                    resId = R.drawable.ic_oui_refresh,
                    contentDescription = "Reload sign-in page",
                    tint = colors.onSurfaceLow,
                    modifier = Modifier.size(21.dp),
                )
            }
        }

        if (loadProgress in 1..99) {
            OneUiLinearProgressBar(
                progress = loadProgress / 100f,
                color = colors.primary,
                trackColor = colors.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
            )
        }

        if (!errorMessage.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.functionalRed.copy(alpha = 0.14f))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                OneUiText(
                    text = errorMessage,
                    color = colors.functionalRed,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    runCatching {
                        WebView(context).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                            val cookieManager = CookieManager.getInstance()
                            cookieManager.setAcceptCookie(true)
                            cookieManager.setAcceptThirdPartyCookies(this, true)

                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                allowFileAccess = false
                                allowContentAccess = false
                                setSupportMultipleWindows(false)
                                javaScriptCanOpenWindowsAutomatically = false
                                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                cacheMode = WebSettings.LOAD_DEFAULT
                                useWideViewPort = true
                                loadWithOverviewMode = true
                            }

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    loadProgress = newProgress
                                }
                            }

                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                ): Boolean {
                                    val uri = request?.url ?: return true
                                    return !AuthValidation.isAllowedAuthUrl(uri.scheme, uri.host)
                                }

                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    super.onPageStarted(view, url, favicon)
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    if (url != null && !captureCompleted) {
                                        maybeCaptureSession(
                                            view = view,
                                            url = url,
                                            onStart = { isCompleting = true },
                                            onCaptured = { cookie, visitorData, dataSyncId, authUser ->
                                                if (!captureCompleted) {
                                                    captureCompleted = true
                                                    onSignedIn(cookie, visitorData, dataSyncId, authUser)
                                                }
                                            },
                                        )
                                    }
                                }
                            }

                            webViewRef = this
                            loadUrl(GOOGLE_SIGN_IN_URL)
                        }
                    }.getOrElse {
                        android.widget.TextView(context).apply {
                            text = "Sign-in browser is currently unavailable on this device. Please update Android System WebView and try again."
                            setTextColor(android.graphics.Color.WHITE)
                            textSize = 14f
                            setPadding(48, 48, 48, 48)
                        }
                    }
                },
            )

            if (isCompleting || isAuthenticating) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.background.copy(alpha = 0.84f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        OneUiLoadingIndicator(
                            color = colors.primary,
                            modifier = Modifier.size(32.dp),
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        OneUiText(
                            text = "Connecting your YouTube Music library...",
                            color = colors.onSurfaceHighest,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

private fun maybeCaptureSession(
    view: WebView?,
    url: String,
    onStart: () -> Unit,
    onCaptured: (cookie: String, visitorData: String?, dataSyncId: String?, authUser: String) -> Unit,
) {
    val parsed = runCatching { android.net.Uri.parse(url) }.getOrNull() ?: return
    if (!parsed.scheme.equals("https", ignoreCase = true)) return
    val host = parsed.host?.lowercase() ?: return
    if (host != "music.youtube.com") return

    val cookieManager = CookieManager.getInstance()
    val rawCookie = cookieManager.getCookie(YOUTUBE_MUSIC_ORIGIN) ?: return
    if (!AuthValidation.hasAuthCookie(rawCookie)) return

    onStart()
    cookieManager.flush()

    val webView = view ?: run {
        onCaptured(rawCookie, null, null, "0")
        return
    }

    webView.evaluateJavascript(
        "(function(){try{var c=window.ytcfg;if(!c||!c.get)return '';return JSON.stringify({v:c.get('VISITOR_DATA')||null,d:c.get('DATASYNC_ID')||null,u:String(c.get('SESSION_INDEX')||'0')});}catch(e){return '';}})()",
    ) { rawResult ->
        val jsonText = AuthValidation.sanitizeYtCfgValue(rawResult)
        var visitorData: String? = null
        var dataSyncId: String? = null
        var authUser = "0"
        if (!jsonText.isNullOrBlank()) {
            runCatching {
                val obj = org.json.JSONObject(jsonText)
                visitorData = obj.optString("v").takeIf { it.isNotBlank() && it != "null" }
                dataSyncId = AuthValidation.normalizeDataSyncId(obj.optString("d"))
                val idx = obj.optString("u").trim()
                if (idx.isNotEmpty() && idx.all { it.isDigit() }) {
                    authUser = idx
                }
            }
        }
        onCaptured(rawCookie, visitorData, dataSyncId, authUser)
    }
}
