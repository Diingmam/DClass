package com.diing.helper.feature.plan

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.os.Handler
import android.os.Looper
import android.util.Log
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.diing.helper.domain.CredentialScene
import com.diing.helper.domain.EmptyClassroomFlow
import com.diing.helper.feature.auth.CredentialAssistantHost
import com.diing.helper.ui.ApplePrimaryButton
import com.diing.helper.ui.GlassFill
import com.diing.helper.ui.GlassIconButton
import com.diing.helper.ui.IsDark
import com.diing.helper.ui.Primary
import com.diing.helper.ui.SimpleTopBar
import com.diing.helper.ui.TextMain
import com.diing.helper.ui.TextSub
import com.diing.helper.ui.glassSurface

private const val EMPTY_CLASSROOM_DESKTOP_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
        "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

/** 请求最新教室数据时带上的头，避免中间层把关卡在缓存里。 */
private val NO_CACHE_HEADERS = mapOf(
    "Cache-Control" to "no-cache",
    "Pragma" to "no-cache"
)

/** 上一次追加的时间戳参数，换新的之前先去掉，避免地址越堆越长。 */
private val CACHE_BUST_PARAM = Regex("[?&]_t=\\d+")

/**
 * 给地址加一个时间戳参数。
 * WebView 的网页缓存是按完整地址存的，地址每次都不同，
 * 上一次的空闲教室页面就不可能被当成这次的结果直接拿出来用。
 */
private fun withCacheBust(url: String): String {
    val clean = url.replace(CACHE_BUST_PARAM, "")
    val separator = if (clean.contains("?")) "&" else "?"
    return "$clean$separator" + "_t=" + System.currentTimeMillis()
}

/**
 * 空闲教室查询的内置网页容器，不跳出 D课表。
 *
 * 流程：先在同一个 WebView 里登录教务系统，
 * 登录成功离开登录页后，直接把当前页面地址替换成空闲教室地址。
 * 不再把旧 jwxt 直达链接作为初始入口，也不新开浏览器。
 *
 * 会话与数据分离：
 * - 会话：登录成功后 Cookie 交给 WebView 默认档案自己持久化，
 *   应用关闭、重启都不主动清理，下次进来只要学校服务器还认这个会话，就不用再登录。
 * - 数据：空闲教室页和刷新一律换用带时间戳的新地址，配合 LOAD_NO_CACHE 和
 *   no-cache 头，每次都是真正向学校服务器请求，缓存里的旧页面不会被顶上来；
 *   主文档没取到就明确提示，不把旧页面当当前数据。
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun EmptyClassroomScreen(onBack: () -> Unit) {
    var progress by remember { mutableIntStateOf(0) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var currentUrl by remember { mutableStateOf("") }
    var finishedUrl by remember { mutableStateOf("") }
    var pageToken by remember { mutableIntStateOf(0) }
    var phase by remember { mutableStateOf(EmptyClassroomFlow.Phase.AUTH) }
    var targetAttempts by remember { mutableIntStateOf(0) }
    var authSucceeded by remember { mutableStateOf(false) }
    var finalReached by remember { mutableStateOf(false) }
    var enteringTarget by remember { mutableStateOf(false) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    // 进入页面时应用内是否还留着教务系统会话。
    // 有会话就先直接打开空闲教室地址，免去一次统一认证往返。
    val initialHasSession = remember {
        runCatching {
            CookieManager.getInstance()
                .getCookie(EmptyClassroomFlow.TARGET_URL)
                .orEmpty()
                .isNotBlank()
        }.getOrDefault(false)
    }
    var probingSession by remember { mutableStateOf(initialHasSession) }
    // 起点是统一认证页时，说明已经走过登录入口，不再重复回退。
    var authEntryTried by remember { mutableStateOf(!initialHasSession) }
    // 主文档是否加载失败：失败时不能把旧页面当成“已进入空闲教室”。
    var mainFrameFailed by remember { mutableStateOf(false) }

    fun flushCookies() {
        runCatching { CookieManager.getInstance().flush() }
    }

    fun loadAuth(view: WebView?) {
        view ?: return
        // 认证页允许用缓存里的静态资源，登录 Cookie 不受影响。
        view.settings.cacheMode = WebSettings.LOAD_DEFAULT
        view.loadUrl(EmptyClassroomFlow.AUTH_URL)
    }

    fun loadTargetFresh(view: WebView?) {
        view ?: return
        // 空闲教室是动态数据：换一个带时间戳的地址 + 禁缓存 + no-cache 头，
        // 保证这次一定是向学校服务器重新取，而不是拿缓存里的页面顶替。
        val url = withCacheBust(EmptyClassroomFlow.TARGET_URL)
        Log.d("EmptyClassroom", "loadTargetFresh cacheMode=NO_CACHE")
        view.settings.cacheMode = WebSettings.LOAD_NO_CACHE
        view.loadUrl(url, NO_CACHE_HEADERS)
    }

    fun navigate(view: WebView?, url: String) {
        if (url == EmptyClassroomFlow.TARGET_URL) loadTargetFresh(view) else loadAuth(view)
    }

    val goBack: () -> Unit = {
        if (webView != null && webView!!.canGoBack()) {
            webView?.goBack()
        } else {
            onBack()
        }
    }

    BackHandler(onBack = goBack)

    DisposableEffect(Unit) {
        onDispose {
            webView?.apply {
                stopLoading()
                removeAllViews()
                destroy()
            }
            webView = null
            // 把刚写入的登录 Cookie 落盘，方便下次启动继续用。
            flushCookies()
        }
    }

    fun handleFinished(view: WebView?, url: String?) {
        if (url.isNullOrBlank()) return
        if (mainFrameFailed) {
            // 本次主文档没取到：页面可能还停在上一屏，绝不能当成实时数据。
            enteringTarget = false
            return
        }
        val previousPhase = phase
        val alreadyReplacing = enteringTarget
        val decision = EmptyClassroomFlow.onPageFinished(url, previousPhase, targetAttempts)
        Log.d("EmptyClassroom", "finished url=$url previous=$previousPhase attempts=$targetAttempts -> ${decision.phase} load=${decision.loadUrl} attempts=${decision.targetAttempts}")
        phase = decision.phase
        targetAttempts = decision.targetAttempts
        if (decision.authSucceeded) authSucceeded = true
        if (EmptyClassroomFlow.shouldFallBackToAuthLogin(
                decision.phase,
                probingSession,
                authEntryTried
            )
        ) {
            // 直接打开空闲教室被学校退回账号密码页：会话真的失效了，改走一次统一认证。
            probingSession = false
            authEntryTried = true
            enteringTarget = false
            errorMessage = null
            targetAttempts = 0
            loadAuth(view)
            return
        }
        if (decision.phase == EmptyClassroomFlow.Phase.AUTH) {
            enteringTarget = false
            probingSession = false
            // 从目标页被退回认证页时，给用户重新认证后一次新的进入目标页机会。
            if (previousPhase != EmptyClassroomFlow.Phase.AUTH) targetAttempts = 0
        }
        if (decision.phase == EmptyClassroomFlow.Phase.JWXT_LOGIN) {
            enteringTarget = false
            probingSession = false
            errorMessage = null
            // 这是账号密码登录页，必须等用户登录成功；
            // 登录成功后页面离开登录页，再在同一 WebView 里把地址替换成空闲教室地址。
            targetAttempts = 0
            return
        }
        if (decision.phase == EmptyClassroomFlow.Phase.SSO) {
            // 教务系统 SSO 中转页：先让学校自己完成票据交换，不替换地址。
            enteringTarget = false
            errorMessage = null
            return
        }
        if (decision.phase == EmptyClassroomFlow.Phase.DONE) {
            finalReached = true
            enteringTarget = false
            probingSession = false
            // 页面已是空闲教室页，数据由网页本次现取；顺手把会话落盘。
            flushCookies()
            return
        }
        val next = decision.loadUrl
        if (next != null && !finalReached) {
            if (alreadyReplacing) {
                // 已经替换过一次地址，后续中间页交给学校自己跳转，不再重复触发。
                enteringTarget = false
                return
            }
            enteringTarget = true
            Handler(Looper.getMainLooper()).postDelayed({
                if (!finalReached) {
                    navigate(view, next)
                }
            }, 650)
        } else if (decision.phase == EmptyClassroomFlow.Phase.TARGET && !finalReached) {
            enteringTarget = false
            errorMessage = "学校认证已完成，但未能自动进入空闲教室。请点击重新加载。"
        }
    }

    Column(Modifier.fillMaxSize()) {
        SimpleTopBar(
            title = "广西中医药大学空闲教室",
            onBack = goBack,
            actions = {
                GlassIconButton(
                    icon = Icons.Filled.Refresh,
                    contentDescription = "刷新",
                    onClick = {
                        errorMessage = null
                        progress = 0
                        // 刷新必须重新向学校服务器要一次当前数据，不能只重绘旧结果。
                        Log.d("EmptyClassroom", "refresh cacheMode=NO_CACHE")
                        finalReached = false
                        enteringTarget = false
                        targetAttempts = 0
                        webView?.let { wv ->
                            wv.settings.cacheMode = WebSettings.LOAD_NO_CACHE
                            val url = wv.url
                            if (url.isNullOrBlank() || url.startsWith("about:")) {
                                loadTargetFresh(wv)
                            } else {
                                // 用带时间戳和 no-cache 头的新地址重新导航，
                                // 保证这次一定向学校服务器发请求，而不是复用缓存页面。
                                wv.loadUrl(withCacheBust(url), NO_CACHE_HEADERS)
                            }
                        }
                    }
                )
            }
        )

        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    WebView(context).apply {
                        setBackgroundColor(
                            if (IsDark) AndroidColor.rgb(11, 18, 32) else AndroidColor.WHITE
                        )
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        settings.javaScriptCanOpenWindowsAutomatically = true
                        settings.setSupportMultipleWindows(false)
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        settings.cacheMode = WebSettings.LOAD_DEFAULT
                        settings.userAgentString = EMPTY_CLASSROOM_DESKTOP_UA
                        settings.setSupportZoom(true)
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val url = request?.url?.toString().orEmpty()
                                // http/https 全部留在内置网页里，其他协议不交给外部应用。
                                return !url.startsWith("http://") && !url.startsWith("https://")
                            }

                            override fun onPageStarted(
                                view: WebView?,
                                url: String?,
                                favicon: android.graphics.Bitmap?
                            ) {
                                super.onPageStarted(view, url, favicon)
                                Log.d("EmptyClassroom", "started url=$url")
                                progress = 10
                                errorMessage = null
                                mainFrameFailed = false
                                finishedUrl = ""
                                currentUrl = url.orEmpty()
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                progress = 100
                                finishedUrl = url.orEmpty()
                                currentUrl = url.orEmpty()
                                pageToken++
                                // 教务系统大量链接是 target=_blank，改成当前窗口打开，避免点了没反应。
                                view?.evaluateJavascript(
                                    "(function(){var as=document.querySelectorAll('a[target=_blank]');" +
                                        "for(var i=0;i<as.length;i++){as[i].target='_self';}})()",
                                    null
                                )
                                handleFinished(view, url)
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                errorDescription: android.webkit.WebResourceError?
                            ) {
                                if (request?.isForMainFrame == true) {
                                    progress = 100
                                    enteringTarget = false
                                    mainFrameFailed = true
                                    // 没拿到服务器数据就明确告知，不退回上级页面或旧结果。
                                    errorMessage = "网络不可用或学校服务器无响应，本次没有取到最新的空闲教室数据"
                                }
                            }

                            override fun onReceivedHttpError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                errorResponse: android.webkit.WebResourceResponse?
                            ) {
                                if (request?.isForMainFrame == true) {
                                    progress = 100
                                    enteringTarget = false
                                    mainFrameFailed = true
                                    errorMessage = "学校服务器返回异常（HTTP ${errorResponse?.statusCode}），本次没有取到最新的空闲教室数据"
                                }
                            }
                        }

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                progress = newProgress
                            }
                        }

                        // 还有会话就直奔空闲教室（学校认这个会话就不用再登录），
                        // 没有会话才去统一认证登录。
                        Log.d("EmptyClassroom", "entry hasSession=$initialHasSession")
                        if (initialHasSession) loadTargetFresh(this) else loadAuth(this)
                        webView = this
                    }
                }
            )

            if (errorMessage == null && progress in 1..99) {
                Box(
                    Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth(progress / 100f)
                        .height(3.dp)
                        .background(Primary)
                )
            }

            if (errorMessage == null && enteringTarget && !finalReached) {
                Text(
                    "正在完成学校认证，进入空闲教室…",
                    color = TextSub,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp)
                        .glassSurface(
                            shape = RoundedCornerShape(14.dp),
                            tint = GlassFill,
                            blur = false
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }

            if (errorMessage == null && phase == EmptyClassroomFlow.Phase.JWXT_LOGIN && !finalReached) {
                Text(
                    "请登录教务系统，登录成功后会自动进入空闲教室",
                    color = TextSub,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp)
                        .glassSurface(
                            shape = RoundedCornerShape(14.dp),
                            tint = GlassFill,
                            blur = false
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }

            CredentialAssistantHost(
                scene = CredentialScene.EMPTY_CLASSROOM,
                currentUrl = currentUrl,
                finishedUrl = finishedUrl,
                pageToken = pageToken,
                siteNameHint = "广西中医药大学统一身份认证",
                webView = webView,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 12.dp, end = 12.dp, bottom = 14.dp)
            )

            if (errorMessage != null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            if (IsDark) Color(0xEE0B1220) else Color(0xF2FFFFFF)
                        )
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("页面加载失败", fontSize = 17.sp, color = TextMain)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = errorMessage ?: "",
                        fontSize = 13.sp,
                        color = TextSub,
                        textAlign = TextAlign.Center
                    )
                    if (authSucceeded && !finalReached) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "学校认证已完成，可直接重试进入空闲教室。",
                            fontSize = 11.sp,
                            color = TextSub,
                            textAlign = TextAlign.Center
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    ApplePrimaryButton(
                        text = "重新加载",
                        onClick = {
                            errorMessage = null
                            progress = 0
                            if (authSucceeded && !finalReached) {
                                enteringTarget = true
                                loadTargetFresh(webView)
                            } else {
                                webView?.let { wv ->
                                    wv.settings.cacheMode = WebSettings.LOAD_NO_CACHE
                                    val url = wv.url
                                    if (url.isNullOrBlank() || url.startsWith("about:")) {
                                        loadAuth(wv)
                                    } else {
                                        wv.loadUrl(withCacheBust(url), NO_CACHE_HEADERS)
                                    }
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}
