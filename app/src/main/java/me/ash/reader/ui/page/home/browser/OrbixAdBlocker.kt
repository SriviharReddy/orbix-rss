package me.ash.reader.ui.page.home.browser

import android.content.Context
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import java.io.ByteArrayInputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * Lightweight, offline-first ad, tracker & paywall bypass engine for [InAppBrowserPage].
 *
 * Uses exact + parent-domain suffix matching against bundled `assets/adblock_hosts.txt`,
 * targeted URL-path rules for first-party ad endpoints, and safe cosmetic CSS to collapse
 * leftover empty ad containers. Paywall filter lists bundled in `assets/paywall_filters`
 * (Anti-paywall + BPC paywall filter) add ABP/uBO-style network rules, cosmetic hiding,
 * `:style(...)`/`:upward(...)` rules and scriptlets.
 */
object OrbixAdBlocker {
    private const val PREFS_NAME = "orbix_adblock"
    private const val KEY_DISABLED_HOSTS = "disabled_hosts"
    private const val ASSETS_HOST_FILE = "adblock_hosts.txt"
    private const val ASSETS_PAYWALL_DIR = "paywall_filters"
    private val PAYWALL_ASSET_FILES = listOf("antipaywall.txt", "bpc-paywall-filter.txt")

    @Volatile
    private var blockedDomains: Set<String>? = null

    @Volatile
    private var paywallFilters: PaywallFilterDatabase? = null

    private val scriptletCache = ConcurrentHashMap<String, String>()

    private val disabledHostsCache: MutableSet<String> = ConcurrentHashMap.newKeySet()

    @Volatile
    private var prefsLoaded = false

    private val blockedPathPatterns = listOf(
        "/pagead/",
        "/adsbygoogle",
        "/gpt.js",
        "/pubads_impl",
        "/prebid",
        "/safeframe/",
        "/adserver/",
        "/ads/display",
        "/ad_status.js",
        "/dfp.js",
        "/taboola/",
        "/outbrain/",
    )

    // Specific, safe selectors so generic class substrings like "header", "loading", or "card" never break.
    val COSMETIC_HIDE_JS: String = """
        (function() {
            var styleId = 'orbix-adblock-style';
            if (document.getElementById(styleId)) return;
            var css = [
                'ins.adsbygoogle',
                '.adsbygoogle',
                '[id^="google_ads_iframe"]',
                '[id^="div-gpt-ad"]',
                '[data-ad-slot]',
                '[data-ad-unit]',
                '[data-google-query-id]',
                '[id^="taboola-"]',
                '.taboola-widget',
                '.trc_related_container',
                '.OUTBRAIN',
                '.outbrain',
                '.ob-widget',
                '[id^="rcjsload"]',
                '.rc-wc',
                '.mgbox',
                '.ad-container',
                '.ad-wrapper',
                '.ad-slot',
                '.ad-banner',
                '.ad-box',
                '.ad-unit',
                '.ad-block',
                '.ad-leaderboard',
                '.ad-sidebar',
                '.ad-sticky',
                '.adslot',
                '.adsbox',
                '.advert',
                '.advertisement',
                '.advert-container',
                '.advertising-container',
                '.dfp-ad',
                '.gpt-ad',
                '.sponsored-ad',
                '.sticky-ad',
                '.top-ad',
                '.header-ad',
                '.banner-ad',
                '.native-ad',
                '.nbc_ad',
                '.nbc-ad',
                '.intro-ad',
                '.article-ad',
                '.in-article-ad',
                '.ad_placeholder',
                '.ad-placeholder',
                'iframe[src*="doubleclick.net"]',
                'iframe[src*="googlesyndication.com"]',
                'iframe[src*="amazon-adsystem.com"]',
                'iframe[src*="taboola.com"]',
                'iframe[src*="outbrain.com"]',
                'iframe[id^="google_ads_iframe"]',
                'amp-ad',
                'amp-embed[type="taboola"]',
                'amp-embed[type="outbrain"]'
            ].join(',') + ' { display: none !important; height: 0 !important; min-height: 0 !important; max-height: 0 !important; margin: 0 !important; padding: 0 !important; overflow: hidden !important; visibility: hidden !important; }';
            var style = document.createElement('style');
            style.id = styleId;
            style.type = 'text/css';
            style.appendChild(document.createTextNode(css));
            (document.head || document.documentElement).appendChild(style);
        })();
    """.trimIndent()

    fun ensureInitialized(context: Context) {
        if (blockedDomains == null || paywallFilters == null) {
            synchronized(this) {
                if (blockedDomains == null) {
                    val loaded = HashSet<String>(512)
                    runCatching {
                        context.assets.open(ASSETS_HOST_FILE).bufferedReader().useLines { lines ->
                            lines.forEach { raw ->
                                val line = raw.substringBefore('#').trim().lowercase()
                                if (line.isNotEmpty()) {
                                    loaded.add(line)
                                }
                            }
                        }
                    }
                    blockedDomains = loaded
                }
                if (paywallFilters == null) {
                    val lines = ArrayList<String>(1600)
                    for (file in PAYWALL_ASSET_FILES) {
                        runCatching {
                            context.assets.open("$ASSETS_PAYWALL_DIR/$file").bufferedReader().useLines { seq ->
                                seq.forEach { lines.add(it) }
                            }
                        }
                    }
                    paywallFilters = parsePaywallFilters(lines)
                    scriptletCache.clear()
                }
            }
        }
        if (!prefsLoaded) {
            synchronized(this) {
                if (!prefsLoaded) {
                    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    val saved = prefs.getStringSet(KEY_DISABLED_HOSTS, emptySet()).orEmpty()
                    disabledHostsCache.addAll(saved.map { it.lowercase() })
                    prefsLoaded = true
                }
            }
        }
    }

    fun isEnabledForHost(context: Context, host: String): Boolean {
        ensureInitialized(context)
        val normalized = normalizeHost(host)
        if (normalized.isEmpty()) return true
        return !disabledHostsCache.contains(normalized)
    }

    fun setEnabledForHost(context: Context, host: String, enabled: Boolean) {
        ensureInitialized(context)
        val normalized = normalizeHost(host)
        if (normalized.isEmpty()) return
        if (enabled) {
            disabledHostsCache.remove(normalized)
        } else {
            disabledHostsCache.add(normalized)
        }
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putStringSet(KEY_DISABLED_HOSTS, HashSet(disabledHostsCache)).apply()
    }

    fun shouldBlock(context: Context, request: WebResourceRequest, mainHost: String): Boolean {
        if (request.isForMainFrame) return false
        ensureInitialized(context)
        val normalizedMain = normalizeHost(mainHost)
        if (normalizedMain.isNotEmpty() && disabledHostsCache.contains(normalizedMain)) {
            return false
        }

        val uri = request.url ?: return false
        val reqHost = normalizeHost(uri.host.orEmpty())
        if (reqHost.isEmpty()) return false

        val domains = blockedDomains
        if (domains != null && matchesDomainSet(reqHost, domains)) {
            return true
        }

        // Targeted first-party ad script/endpoint path check
        val pathLower = uri.encodedPath?.lowercase().orEmpty()
        if (pathLower.isNotEmpty() && blockedPathPatterns.any { pathLower.contains(it) }) {
            return true
        }

        // Paywall / anti-paywall network rules from bundled filter lists.
        val filters = paywallFilters
        if (filters != null) {
            val kind = inferResourceKind(request, uri)
            if (filters.shouldBlockNetwork(uri.toString(), mainHost, kind)) {
                return true
            }
        }

        return false
    }

    fun emptyResponse(): WebResourceResponse =
        WebResourceResponse(
            "text/plain",
            "utf-8",
            200,
            "OK",
            mapOf("Cache-Control" to "no-store"),
            ByteArrayInputStream(ByteArray(0)),
        )

    fun injectCosmeticFilter(view: WebView?, url: String? = null) {
        view ?: return
        view.evaluateJavascript(COSMETIC_HIDE_JS, null)
        val host = filterHostFromUrl(url)
        val css = if (host.isNotEmpty()) {
            paywallFilters?.cosmeticCss(host).orEmpty()
        } else {
            ""
        }
        view.evaluateJavascript(buildPaywallStyleJs(css), null)
    }

    /**
     * Builds the document-start scriptlet script for [host], or null when no rule applies.
     */
    fun scriptletScriptForHost(context: Context, host: String): String? {
        ensureInitialized(context)
        val normalized = normalizeFilterHost(host)
        if (normalized.isEmpty()) return null
        val cached = scriptletCache[normalized]
        if (cached != null) return cached.ifEmpty { null }
        val filters = paywallFilters ?: return null
        val scriptlets = filters.scriptletsForHost(normalized)
        val procedures = filters.proceduralForHost(normalized)
        val script = if (scriptlets.isEmpty() && procedures.isEmpty()) {
            ""
        } else {
            PaywallScriptletBuilder.build(scriptlets, procedures)
        }
        scriptletCache[normalized] = script
        return script.ifEmpty { null }
    }

    private fun buildPaywallStyleJs(css: String): String {
        val cssLiteral = paywallJsString(css)
        return "(function(){var id='orbix-paywall-style';var css=$cssLiteral;" +
            "var s=document.getElementById(id);if(!s){if(!css)return;" +
            "s=document.createElement('style');s.id=id;s.type='text/css';" +
            "(document.head||document.documentElement).appendChild(s);}s.textContent=css;})();"
    }

    private fun inferResourceKind(request: WebResourceRequest, uri: Uri): PaywallResourceKind {
        val headers = runCatching { request.requestHeaders }.getOrNull().orEmpty()
        var dest = ""
        var accept = ""
        for ((key, value) in headers) {
            if (key.equals("Sec-Fetch-Dest", ignoreCase = true)) dest = value.lowercase()
            if (key.equals("Accept", ignoreCase = true)) accept = value.lowercase()
        }
        when (dest) {
            "script", "worker", "sharedworker" -> return PaywallResourceKind.SCRIPT
            "style" -> return PaywallResourceKind.STYLESHEET
            "iframe", "frame", "fencedframe" -> return PaywallResourceKind.SUBDOCUMENT
            "image" -> return PaywallResourceKind.IMAGE
            "font" -> return PaywallResourceKind.FONT
            "video", "audio", "track" -> return PaywallResourceKind.MEDIA
            "empty" -> return PaywallResourceKind.XHR
        }
        val path = uri.path?.lowercase().orEmpty()
        val ext = path.substringAfterLast('.', "")
        when (ext) {
            "js", "mjs", "cjs" -> return PaywallResourceKind.SCRIPT
            "css" -> return PaywallResourceKind.STYLESHEET
            "json" -> return PaywallResourceKind.XHR
            "png", "jpg", "jpeg", "gif", "webp", "svg", "ico", "bmp", "avif" -> return PaywallResourceKind.IMAGE
            "woff", "woff2", "ttf", "otf", "eot" -> return PaywallResourceKind.FONT
            "mp4", "webm", "mp3", "m4a", "ogg", "wav", "m3u8" -> return PaywallResourceKind.MEDIA
        }
        if (accept.contains("text/css")) return PaywallResourceKind.STYLESHEET
        if (accept.contains("javascript")) return PaywallResourceKind.SCRIPT
        if (accept.contains("application/json")) return PaywallResourceKind.XHR
        if (accept.contains("text/html")) return PaywallResourceKind.SUBDOCUMENT
        if (accept.startsWith("image/")) return PaywallResourceKind.IMAGE
        if (accept.startsWith("font/")) return PaywallResourceKind.FONT
        return PaywallResourceKind.OTHER
    }

    private fun matchesDomainSet(host: String, domains: Set<String>): Boolean {
        var candidate = host
        while (true) {
            if (domains.contains(candidate)) return true
            val dot = candidate.indexOf('.')
            if (dot == -1) return false
            candidate = candidate.substring(dot + 1)
            if (candidate.indexOf('.') == -1) return false
        }
    }

    private fun normalizeHost(host: String): String =
        host.trim().lowercase().removePrefix("www.")
}
