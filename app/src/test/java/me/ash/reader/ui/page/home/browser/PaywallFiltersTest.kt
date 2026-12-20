package me.ash.reader.ui.page.home.browser

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaywallFiltersTest {
    private fun loadBundledLines(): List<String> {
        val dir = listOf(
            File("src/main/assets/paywall_filters"),
            File("app/src/main/assets/paywall_filters"),
        ).firstOrNull { it.isDirectory } ?: error("paywall_filters assets directory not found")
        return dir.listFiles().orEmpty()
            .filter { it.isFile && it.name.endsWith(".txt") }
            .sortedBy { it.name }
            .flatMap { it.readLines() }
    }

    @Test
    fun parsesInlineNetworkRules() {
        val db = parsePaywallFilters(
            listOf(
                "||tinypass.com^\$third-party",
                "||news.example.com/swg/\$script,third-party",
                "||example.com/meter.js\$script,domain=example.com",
                "@@||example.com/meter.js\$script,domain=example.com",
                "||qiota.com^\$third-party,important",
                "@@*\$script,domain=allowed.com",
                "||allowed.com/bad.js\$script",
                "/\\.com\\/([a-z-]){5,}\\//\$script,domain=regex.com",
            )
        )
        assertTrue(
            db.shouldBlockNetwork(
                "https://cdn.tinypass.com/api/tinypass.min.js",
                "www.site.com",
                PaywallResourceKind.SCRIPT,
            )
        )
        // Unrestricted-type third-party rule blocks other subresources as well.
        assertTrue(
            db.shouldBlockNetwork(
                "https://cdn.tinypass.com/api/tinypass.min.js",
                "www.site.com",
                PaywallResourceKind.IMAGE,
            )
        )
        // First-party-only request: third-party blocker must not match.
        assertFalse(
            db.shouldBlockNetwork(
                "https://www.site.com/tinypass.com/app.js",
                "www.site.com",
                PaywallResourceKind.SCRIPT,
            )
        )
        assertTrue(
            db.shouldBlockNetwork(
                "https://news.example.com/swg/loader.js",
                "www.site.com",
                PaywallResourceKind.SCRIPT,
            )
        )
        assertFalse(
            db.shouldBlockNetwork(
                "https://news.example.com/swg/loader.js",
                "www.site.com",
                PaywallResourceKind.IMAGE,
            )
        )
        // Domain-scoped exception allows the script.
        assertFalse(
            db.shouldBlockNetwork(
                "https://example.com/meter.js",
                "www.example.com",
                PaywallResourceKind.SCRIPT,
            )
        )
        // Important block wins over catch-all exception.
        assertTrue(
            db.shouldBlockNetwork(
                "https://qiota.com/q.js",
                "allowed.com",
                PaywallResourceKind.SCRIPT,
            )
        )
        assertFalse(
            db.shouldBlockNetwork(
                "https://allowed.com/bad.js",
                "allowed.com",
                PaywallResourceKind.SCRIPT,
            )
        )
        assertTrue(
            db.shouldBlockNetwork(
                "https://regex.com/abcdefghij/core.js",
                "regex.com",
                PaywallResourceKind.SCRIPT,
            )
        )
    }

    @Test
    fun parsesCosmeticAndScriptlets() {
        val db = parsePaywallFilters(
            listOf(
                "example.com##.paywall-overlay",
                "##.generic-gate",
                "example.com##div.locked:style(display:block!important)",
                "example.com##div.gate:remove()",
                "example.com##a.link:upward(.container)",
                "example.com##+js(set, __PAYWALL.enabled, false)",
                "example.com##+js(ra, class, .paywall, stay)",
                "example.com##+js(rc, modal-open, body.modal-open, stay)",
                "example.com##+js(cookie-remover, /^/)",
                "example.com##+js(trusted-replace-fetch-response, /\"gated\":true/, \"gated\":false, /wall/)",
                "other.com#@#.generic-gate",
            )
        )
        val css = db.cosmeticCss("www.example.com")
        assertTrue(css.contains(".paywall-overlay"))
        assertTrue(css.contains("div.locked{display:block!important}"))
        assertTrue(css.contains("div.gate"))
        assertFalse(css.contains(":remove()"))
        assertFalse(db.cosmeticCss("other.com").contains(".generic-gate"))
        assertTrue(db.cosmeticCss("unrelated.com").contains(".generic-gate"))
        assertFalse(db.cosmeticCss("unrelated.com").contains(".paywall-overlay"))

        val scriptlets = db.scriptletsForHost("www.example.com")
        assertTrue(scriptlets.any { it.name == "set" })
        assertTrue(scriptlets.any { it.name == "ra" })
        val script = PaywallScriptletBuilder.build(scriptlets, db.proceduralForHost("www.example.com"))
        assertTrue(script.contains("trapChain"))
        assertTrue(script.contains(".paywall"))
        assertTrue(script.contains("RULES="))
        // Ensure no unresolved Kotlin interpolation artifacts.
        assertFalse(script.contains("\${"))
    }

    @Test
    fun bundledListsParseAndGenerateScripts() {
        val lines = loadBundledLines()
        assertTrue(lines.size > 1000)
        val db = parsePaywallFilters(lines)

        assertTrue(
            db.shouldBlockNetwork(
                "https://cdn.tinypass.com/api/tinypass.min.js",
                "www.nytimes.com",
                PaywallResourceKind.SCRIPT,
            )
        )
        assertTrue(
            db.shouldBlockNetwork(
                "https://www.washingtonpost.com/pwapiv2/foo.js",
                "www.washingtonpost.com",
                PaywallResourceKind.SCRIPT,
            )
        )
        // Domain-scoped exception on brusselstimes.com allows piano's script.
        assertFalse(
            db.shouldBlockNetwork(
                "https://cdn.piano.io/api/tinypass.min.js",
                "www.brusselstimes.com",
                PaywallResourceKind.SCRIPT,
            )
        )
        // The same script is blocked on another publisher.
        assertTrue(
            db.shouldBlockNetwork(
                "https://cdn.piano.io/api/tinypass.min.js",
                "www.example-news.com",
                PaywallResourceKind.SCRIPT,
            )
        )

        val starCss = db.cosmeticCss("www.thestar.com")
        assertTrue(starCss.contains(".subscriber-only{display:inherit!important}"))

        val fortune = db.scriptletsForHost("fortune.com")
        assertTrue(fortune.isNotEmpty())
        val fortuneScript = PaywallScriptletBuilder.build(fortune, db.proceduralForHost("fortune.com"))
        assertNotNull(fortuneScript)
        assertTrue(fortuneScript.contains(".paywall"))

        // Every host mentioned in scriptlet rules must produce a valid, non-empty script.
        val hosts = HashSet<String>()
        for (line in lines) {
            val idx = line.indexOf("##+js(")
            if (idx <= 0) continue
            line.substring(0, idx).split(',').forEach { host ->
                val trimmed = host.trim().lowercase()
                if (trimmed.isNotEmpty() && trimmed != "*") hosts.add(trimmed)
            }
        }
        assertTrue(hosts.size > 100)
        var generated = 0
        for (host in hosts) {
            val scriptlets = db.scriptletsForHost(host)
            val procedures = db.proceduralForHost(host)
            if (scriptlets.isEmpty() && procedures.isEmpty()) continue
            val script = PaywallScriptletBuilder.build(scriptlets, procedures)
            assertFalse("Unresolved interpolation for $host", script.contains("\${"))
            assertTrue(script.startsWith("(function(){"))
            generated++
        }
        assertTrue(generated > 100)
    }
}
