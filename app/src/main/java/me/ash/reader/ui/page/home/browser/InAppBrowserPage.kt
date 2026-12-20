package me.ash.reader.ui.page.home.browser

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import androidx.webkit.ScriptHandler
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import java.util.Date
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import me.ash.reader.infrastructure.preference.LocalSharedContent
import me.ash.reader.ui.ext.showToast
import me.ash.reader.ui.page.home.flow.SquareFeedIcon
import me.ash.reader.ui.page.nav3.key.Route
import me.ash.reader.ui.theme.formatRelativeTime

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InAppBrowserPage(
    route: Route.WebBrowser,
    onBack: () -> Unit,
    onToggleStarred: (articleId: String, isStarred: Boolean) -> Unit = { _, _ -> },
    onToggleUnread: (articleId: String, isUnread: Boolean) -> Unit = { _, _ -> },
    onOpenInReaderMode: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val sharedContent = LocalSharedContent.current
    val colorScheme = MaterialTheme.colorScheme

    var currentUrl by remember(route.url) { mutableStateOf(route.url.trim()) }
    var currentTitle by remember(route.title, route.url) {
        mutableStateOf(route.title?.takeIf { it.isNotBlank() } ?: extractCleanHost(route.url))
    }
    var loadProgress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var canGoBack by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var showBottomCard by remember { mutableStateOf(true) }
    var isStarred by remember(route.articleId, route.isStarred) { mutableStateOf(route.isStarred) }
    var isUnread by remember(route.articleId) { mutableStateOf(false) }
    var customView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val initialHost = remember(route.url) { extractCleanHost(route.url) }
    val initialRawHost = remember(route.url) { extractRawHost(route.url) }
    var adBlockEnabled by remember(initialHost) {
        mutableStateOf(OrbixAdBlocker.isEnabledForHost(context, initialHost))
    }
    var blockedCount by remember { mutableIntStateOf(0) }
    var lastCosmeticInjectedUrl by remember { mutableStateOf("") }
    val blockedCounter = remember { AtomicInteger(0) }
    val adBlockEnabledRef = remember { AtomicBoolean(adBlockEnabled) }
    val activeMainHostRef = remember { AtomicReference(initialRawHost) }
    val supportsDocumentStartScript = remember {
        runCatching { WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT) }.getOrDefault(false)
    }
    var scriptHandler by remember { mutableStateOf<ScriptHandler?>(null) }
    var registeredScriptHost by remember { mutableStateOf("") }
    var registeredScriptEnabled by remember { mutableStateOf(false) }

    val registerScriptletsForHost: (String) -> Unit = { rawHost ->
        val wv = webViewRef
        val host = rawHost.trim().lowercase().trimEnd('.')
        val enabled = host.isNotEmpty() && OrbixAdBlocker.isEnabledForHost(context, host)
        if (wv != null && (host != registeredScriptHost || enabled != registeredScriptEnabled)) {
            runCatching { scriptHandler?.remove() }
            scriptHandler = null
            registeredScriptHost = host
            registeredScriptEnabled = enabled
            if (wv != null && enabled && supportsDocumentStartScript && host.isNotEmpty()) {
                val script = OrbixAdBlocker.scriptletScriptForHost(context, host)
                if (script != null) {
                    val baseHost = host.removePrefix("www.")
                    val originRules = buildSet {
                        add("https://$host")
                        add("http://$host")
                        add("https://$baseHost")
                        add("http://$baseHost")
                        add("https://*.$baseHost")
                        add("http://*.$baseHost")
                    }
                    runCatching {
                        scriptHandler = WebViewCompat.addDocumentStartJavaScript(wv, script, originRules)
                    }
                }
            }
        }
    }

    val hasArticleContext = route.articleId != null && !route.feedName.isNullOrBlank()

    // Floating dark-glass pill styling matching X's embedded browser chrome (high contrast on light & dark sites).
    val pillContainer = Color(0xE8101618)
    val pillContent = Color(0xFFF3F7F8)
    val pillBorder = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))

    val toggleAdBlocker: () -> Unit = {
        val host = extractCleanHost(currentUrl)
        val nextEnabled = !adBlockEnabled
        OrbixAdBlocker.setEnabledForHost(context, host, nextEnabled)
        adBlockEnabled = nextEnabled
        adBlockEnabledRef.set(nextEnabled)
        blockedCounter.set(0)
        blockedCount = 0
        context.showToast(
            if (nextEnabled) "Ad blocker enabled" else "Ad blocker paused for $host"
        )
        registerScriptletsForHost(extractRawHost(currentUrl))
        webViewRef?.reload()
    }

    val closeCustomView: () -> Unit = {
        customViewCallback?.onCustomViewHidden()
        customView = null
        customViewCallback = null
    }

    LaunchedEffect(Unit) {
        OrbixAdBlocker.ensureInitialized(context)
    }

    LaunchedEffect(currentUrl) {
        val host = extractCleanHost(currentUrl)
        activeMainHostRef.set(extractRawHost(currentUrl))
        val enabled = OrbixAdBlocker.isEnabledForHost(context, host)
        adBlockEnabled = enabled
        adBlockEnabledRef.set(enabled)
    }

    BackHandler(enabled = customView != null || canGoBack) {
        when {
            customView != null -> closeCustomView()
            canGoBack -> webViewRef?.goBack()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { scriptHandler?.remove() }
            scriptHandler = null
            closeCustomView()
            webViewRef?.let { wv ->
                wv.stopLoading()
                (wv.parent as? ViewGroup)?.removeView(wv)
                wv.destroy()
            }
            webViewRef = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background),
    ) {
        // Full-bleed webpage beneath the floating controls and bottom card
        Column(modifier = Modifier.fillMaxSize()) {
            // Clean status bar strip so system icons always stay legible
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colorScheme.surfaceContainerLow),
            ) {
                Spacer(modifier = Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                            // Render with a crisp white canvas (no algorithmic darkening) so light-only
                            // sites never invert backgrounds while keeping black text unreadable.
                            setBackgroundColor(android.graphics.Color.WHITE)
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                useWideViewPort = true
                                loadWithOverviewMode = true
                                builtInZoomControls = true
                                displayZoomControls = false
                                setSupportZoom(true)
                                mediaPlaybackRequiresUserGesture = true
                                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    isAlgorithmicDarkeningAllowed = false
                                }
                            }

                            setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
                                val dy = scrollY - oldScrollY
                                if (scrollY < 48) {
                                    if (!showBottomCard) showBottomCard = true
                                } else if (dy > 28 && showBottomCard) {
                                    showBottomCard = false
                                } else if (dy < -24 && !showBottomCard) {
                                    showBottomCard = true
                                }
                            }

                            webViewClient = object : WebViewClient() {
                                override fun shouldInterceptRequest(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                ): WebResourceResponse? {
                                    if (request != null && adBlockEnabledRef.get()) {
                                        val mainHost = activeMainHostRef.get().orEmpty()
                                        if (OrbixAdBlocker.shouldBlock(ctx, request, mainHost)) {
                                            val nextCount = blockedCounter.incrementAndGet()
                                            view?.post { blockedCount = nextCount }
                                            return OrbixAdBlocker.emptyResponse()
                                        }
                                    }
                                    return super.shouldInterceptRequest(view, request)
                                }

                                override fun onPageStarted(
                                    view: WebView?,
                                    url: String?,
                                    favicon: Bitmap?,
                                ) {
                                    isLoading = true
                                    blockedCounter.set(0)
                                    blockedCount = 0
                                    lastCosmeticInjectedUrl = ""
                                    if (!url.isNullOrBlank()) {
                                        currentUrl = url
                                        val host = extractCleanHost(url)
                                        val rawHost = extractRawHost(url)
                                        activeMainHostRef.set(rawHost)
                                        val enabled = OrbixAdBlocker.isEnabledForHost(ctx, host)
                                        adBlockEnabledRef.set(enabled)
                                        adBlockEnabled = enabled
                                        registerScriptletsForHost(rawHost)
                                        if (!supportsDocumentStartScript && enabled) {
                                            OrbixAdBlocker.scriptletScriptForHost(ctx, rawHost)?.let { script ->
                                                view?.evaluateJavascript(script, null)
                                            }
                                        }
                                    }
                                    canGoBack = view?.canGoBack() == true
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    isLoading = false
                                    loadProgress = 100
                                    if (!url.isNullOrBlank()) currentUrl = url
                                    view?.title?.takeIf { it.isNotBlank() && !it.startsWith("http") }?.let {
                                        currentTitle = it
                                    }
                                    if (adBlockEnabledRef.get()) {
                                        val pageUrl = url ?: currentUrl
                                        lastCosmeticInjectedUrl = pageUrl
                                        if (!supportsDocumentStartScript) {
                                            OrbixAdBlocker.scriptletScriptForHost(ctx, extractRawHost(pageUrl))?.let { script ->
                                                view?.evaluateJavascript(script, null)
                                            }
                                        }
                                        OrbixAdBlocker.injectCosmeticFilter(view, pageUrl)
                                    }
                                    canGoBack = view?.canGoBack() == true
                                }

                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                ): Boolean {
                                    val uri = request?.url ?: return false
                                    val scheme = uri.scheme?.lowercase() ?: return false
                                    if (scheme == "http" || scheme == "https") {
                                        registerScriptletsForHost(extractRawHost(uri.toString()))
                                        return false
                                    }
                                    return handleExternalScheme(ctx, uri)
                                }
                            }

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    loadProgress = newProgress
                                    isLoading = newProgress < 100
                                    if (newProgress >= 35 && adBlockEnabledRef.get()) {
                                        val targetUrl = view?.url ?: currentUrl
                                        if (targetUrl != lastCosmeticInjectedUrl) {
                                            lastCosmeticInjectedUrl = targetUrl
                                            OrbixAdBlocker.injectCosmeticFilter(view, targetUrl)
                                        }
                                    }
                                }

                                override fun onReceivedTitle(view: WebView?, title: String?) {
                                    if (!title.isNullOrBlank() && !title.startsWith("http")) {
                                        currentTitle = title
                                    }
                                }

                                override fun onShowCustomView(
                                    view: View?,
                                    callback: CustomViewCallback?,
                                ) {
                                    if (customView != null) {
                                        callback?.onCustomViewHidden()
                                        return
                                    }
                                    customView = view
                                    customViewCallback = callback
                                }

                                override fun onHideCustomView() {
                                    customView = null
                                    customViewCallback = null
                                }
                            }

                            webViewRef = this
                            registerScriptletsForHost(initialRawHost)
                            loadUrl(route.url.trim())
                        }
                    },
                    update = { wv ->
                        wv.setBackgroundColor(android.graphics.Color.WHITE)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            wv.settings.isAlgorithmicDarkeningAllowed = false
                        }
                    },
                )

                // Hairline progress bar pinned right along the top edge (zero bulky top toolbar)
                androidx.compose.animation.AnimatedVisibility(
                    visible = isLoading && loadProgress in 1..99,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.TopCenter),
                ) {
                    LinearProgressIndicator(
                        progress = { loadProgress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp),
                        color = colorScheme.primary,
                        trackColor = Color.Transparent,
                    )
                }
            }
        }

        // X-style floating bottom chrome + collapsible Orbix article sheet
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
        ) {
            // Floating control row: [X]   [domain.com ⋮]   [Reader] [Reload]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = if (hasArticleContext && showBottomCard) 10.dp else 12.dp)
                    .then(
                        if (!hasArticleContext || !showBottomCard) Modifier.navigationBarsPadding()
                        else Modifier
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                FloatingCircleButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Close",
                    containerColor = pillContainer,
                    contentColor = pillContent,
                    border = pillBorder,
                    onClick = onBack,
                )

                // Center domain pill with overflow menu
                Box {
                    val host = remember(currentUrl) {
                        extractCleanHost(currentUrl).ifBlank { "webpage" }
                    }
                    Surface(
                        onClick = { menuExpanded = true },
                        shape = CircleShape,
                        color = pillContainer,
                        border = pillBorder,
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .height(42.dp)
                            .widthIn(max = 176.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 16.dp, end = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = host,
                                color = pillContent,
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "More options",
                                tint = pillContent.copy(alpha = 0.85f),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        shape = RoundedCornerShape(16.dp),
                        containerColor = colorScheme.surfaceContainerHigh,
                        tonalElevation = 4.dp,
                    ) {
                        val adBlockLabel = when {
                            !adBlockEnabled -> "Ad blocker paused"
                            blockedCount > 0 -> "Ad blocker · $blockedCount blocked"
                            else -> "Ad blocker on"
                        }
                        DropdownMenuItem(
                            text = { Text(adBlockLabel) },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (adBlockEnabled) Icons.Rounded.Shield else Icons.Outlined.Shield,
                                    contentDescription = null,
                                    tint = if (adBlockEnabled) colorScheme.primary else colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp),
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                toggleAdBlocker()
                            },
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            color = colorScheme.outlineVariant.copy(alpha = 0.5f),
                        )
                        DropdownMenuItem(
                            text = { Text("Copy link") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(19.dp),
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                val clipboard =
                                    context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                clipboard?.setPrimaryClip(ClipData.newPlainText("url", currentUrl))
                                context.showToast("Link copied")
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Share") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = null,
                                    modifier = Modifier.size(19.dp),
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                sharedContent.share(context, currentTitle, currentUrl)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Open in browser") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(19.dp),
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, currentUrl.toUri()))
                                }.onFailure {
                                    context.showToast("Couldn't open link")
                                }
                            },
                        )
                    }
                }

                // Right cluster: Reader Mode + Reload/Stop
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onOpenInReaderMode != null) {
                        FloatingCircleButton(
                            icon = Icons.AutoMirrored.Rounded.Article,
                            contentDescription = "Open in Reader Mode",
                            containerColor = pillContainer,
                            contentColor = pillContent,
                            border = pillBorder,
                            onClick = onOpenInReaderMode,
                        )
                    }
                    FloatingCircleButton(
                        icon = if (isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                        contentDescription = if (isLoading) "Stop loading" else "Reload",
                        containerColor = pillContainer,
                        contentColor = pillContent,
                        border = pillBorder,
                        onClick = {
                            if (isLoading) webViewRef?.stopLoading() else webViewRef?.reload()
                        },
                    )
                }
            }

            // Anchored compact Orbix bottom card (auto-tucks when scrolling down)
            if (hasArticleContext) {
                AnimatedVisibility(
                    visible = showBottomCard,
                    enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(),
                    exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut(),
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                        color = colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            colorScheme.outlineVariant.copy(alpha = 0.55f),
                        ),
                        shadowElevation = 10.dp,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding(),
                        ) {
                            // Subtle drag handle (tapping tucks the card for maximum reading room)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showBottomCard = false }
                                    .padding(top = 8.dp, bottom = 6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(34.dp)
                                        .height(4.dp)
                                        .clip(CircleShape)
                                        .background(colorScheme.onSurfaceVariant.copy(alpha = 0.35f)),
                                )
                            }

                            // Feed info header + compact action pill
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SquareFeedIcon(
                                    feedName = route.feedName.orEmpty(),
                                    iconUrl = route.feedIcon,
                                    size = 34.dp,
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = route.feedName.orEmpty(),
                                        color = colorScheme.onSurface,
                                        fontFamily = FontFamily.SansSerif,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val meta = buildString {
                                        if (!route.author.isNullOrBlank()) {
                                            append(route.author.trim())
                                        }
                                        if (route.publishedMillis > 0L) {
                                            if (isNotEmpty()) append(" · ")
                                            append(formatRelativeTime(Date(route.publishedMillis)))
                                        }
                                    }
                                    if (meta.isNotEmpty()) {
                                        Text(
                                            text = meta,
                                            color = colorScheme.onSurfaceVariant,
                                            fontFamily = FontFamily.SansSerif,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }

                            // Article title snippet
                            val cardTitle = route.title?.takeIf { it.isNotBlank() } ?: currentTitle
                            Text(
                                text = cardTitle,
                                color = colorScheme.onSurface.copy(alpha = 0.9f),
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 13.5.sp,
                                lineHeight = 18.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                            )

                            // Compact Orbix action bar
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp)
                                    .padding(bottom = 8.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                BottomSheetAction(
                                    icon = if (isStarred) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                    label = if (isStarred) "Saved" else "Save",
                                    tint = if (isStarred) colorScheme.secondary else colorScheme.onSurfaceVariant,
                                    onClick = {
                                        val next = !isStarred
                                        isStarred = next
                                        route.articleId?.let { onToggleStarred(it, next) }
                                    },
                                )
                                BottomSheetAction(
                                    icon = if (isUnread) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                                    label = if (isUnread) "Unread" else "Read",
                                    tint = if (isUnread) colorScheme.primary else colorScheme.onSurfaceVariant,
                                    onClick = {
                                        val next = !isUnread
                                        isUnread = next
                                        route.articleId?.let { onToggleUnread(it, next) }
                                    },
                                )
                                BottomSheetAction(
                                    icon = if (adBlockEnabled) Icons.Rounded.Shield else Icons.Outlined.Shield,
                                    label = when {
                                        !adBlockEnabled -> "Off"
                                        blockedCount > 0 -> "$blockedCount"
                                        else -> "On"
                                    },
                                    tint = if (adBlockEnabled) colorScheme.primary else colorScheme.onSurfaceVariant,
                                    onClick = toggleAdBlocker,
                                )
                                BottomSheetAction(
                                    icon = Icons.Outlined.Share,
                                    label = null,
                                    tint = colorScheme.onSurfaceVariant,
                                    onClick = { sharedContent.share(context, cardTitle, currentUrl) },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Fullscreen video overlay
        val videoView = customView
        if (videoView != null) {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                    }
                },
                update = { container ->
                    if (videoView.parent !== container) {
                        (videoView.parent as? ViewGroup)?.removeView(videoView)
                        container.removeAllViews()
                        container.addView(
                            videoView,
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            ),
                        )
                    }
                },
            )
        }
    }
}

@Composable
private fun FloatingCircleButton(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    contentColor: Color,
    border: BorderStroke,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = containerColor,
        border = border,
        shadowElevation = 6.dp,
        modifier = Modifier.size(42.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = contentColor,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun BottomSheetAction(
    icon: ImageVector,
    label: String?,
    tint: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(19.dp),
        )
        if (!label.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                color = tint,
                fontFamily = FontFamily.SansSerif,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

private fun extractCleanHost(url: String): String =
    runCatching {
        url.trim().toUri().host?.removePrefix("www.").orEmpty()
    }.getOrDefault("")

private fun extractRawHost(url: String): String =
    runCatching {
        url.trim().toUri().host?.lowercase()?.trimEnd('.').orEmpty()
    }.getOrDefault("")

private fun handleExternalScheme(context: Context, uri: Uri): Boolean {
    return runCatching {
        val intent = if (uri.scheme.equals("intent", ignoreCase = true)) {
            Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME)
        } else {
            Intent(Intent.ACTION_VIEW, uri)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(true)
}
