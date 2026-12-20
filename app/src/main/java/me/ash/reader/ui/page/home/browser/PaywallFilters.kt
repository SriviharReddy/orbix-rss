package me.ash.reader.ui.page.home.browser

import java.util.Locale

internal enum class PaywallResourceKind {
    SCRIPT,
    STYLESHEET,
    XHR,
    SUBDOCUMENT,
    IMAGE,
    FONT,
    MEDIA,
    OTHER,
}

internal data class PaywallNetworkRule(
    val regex: Regex,
    val exception: Boolean,
    val important: Boolean,
    val includeDomains: List<String>,
    val excludeDomains: List<String>,
    val requiredTypes: Set<PaywallResourceKind>,
    val excludedTypes: Set<PaywallResourceKind>,
    val thirdPartyOnly: Boolean,
    val firstPartyOnly: Boolean,
) {
    fun matchesDomain(host: String): Boolean {
        if (includeDomains.isNotEmpty() && includeDomains.none { hostMatchesDomain(host, it) }) return false
        return excludeDomains.none { hostMatchesDomain(host, it) }
    }

    fun matchesType(kind: PaywallResourceKind): Boolean {
        if (requiredTypes.isNotEmpty() && kind !in requiredTypes) {
            if (kind != PaywallResourceKind.OTHER || PaywallResourceKind.OTHER in requiredTypes) return false
        }
        return kind !in excludedTypes
    }

    fun matchesParty(thirdParty: Boolean): Boolean {
        if (thirdPartyOnly && !thirdParty) return false
        if (firstPartyOnly && thirdParty) return false
        return true
    }
}

internal data class PaywallCosmeticHide(val raw: String, val selector: String)

internal data class PaywallCosmeticStyle(val raw: String, val css: String)

internal data class PaywallProceduralRule(
    val baseSelector: String,
    val upwardArg: String,
    val trailingSuffix: String,
)

internal data class PaywallScriptlet(val name: String, val args: List<String>)

internal data class PaywallScriptletRule(val domains: List<String>, val scriptlet: PaywallScriptlet)

internal data class PaywallCosmeticException(val domains: List<String>, val selector: String)

internal data class DomainScoped<T>(val domains: List<String>, val value: T)

internal class PaywallFilterDatabase(
    private val networkUnrestricted: List<PaywallNetworkRule>,
    private val networkByDomain: Map<String, List<PaywallNetworkRule>>,
    private val cosmeticHides: List<DomainScoped<PaywallCosmeticHide>>,
    private val cosmeticStyles: List<DomainScoped<PaywallCosmeticStyle>>,
    private val proceduralRules: List<DomainScoped<PaywallProceduralRule>>,
    private val cosmeticExceptions: List<PaywallCosmeticException>,
    private val scriptletRules: List<PaywallScriptletRule>,
) {
    fun shouldBlockNetwork(url: String, mainHost: String, kind: PaywallResourceKind): Boolean {
        if (networkUnrestricted.isEmpty() && networkByDomain.isEmpty()) return false
        val host = normalizeFilterHost(mainHost)
        val reqHost = filterHostFromUrl(url)
        val thirdParty = if (host.isEmpty() || reqHost.isEmpty()) {
            host.isEmpty()
        } else {
            registrableDomain(reqHost) != registrableDomain(host)
        }
        var blocked = false
        var importantBlock = false
        var excepted = false

        fun eval(rules: List<PaywallNetworkRule>) {
            for (i in rules.indices) {
                val rule = rules[i]
                if (rule.exception) {
                    if (excepted || importantBlock) continue
                } else if (importantBlock || (blocked && !rule.important)) {
                    continue
                }
                if (!rule.matchesDomain(host)) continue
                if (!rule.matchesType(kind)) continue
                if (!rule.matchesParty(thirdParty)) continue
                if (!rule.regex.containsMatchIn(url)) continue
                if (rule.exception) {
                    excepted = true
                } else {
                    blocked = true
                    if (rule.important) importantBlock = true
                }
            }
        }

        if (networkUnrestricted.isNotEmpty()) {
            eval(networkUnrestricted)
        }
        if (host.isNotEmpty() && networkByDomain.isNotEmpty()) {
            for (suffix in domainSuffixes(host)) {
                val bucket = networkByDomain[suffix] ?: continue
                eval(bucket)
            }
        }
        return blocked && (importantBlock || !excepted)
    }

    fun cosmeticCss(hostRaw: String): String {
        val host = normalizeFilterHost(hostRaw)
        if (host.isEmpty()) return ""
        val exceptions = HashSet<String>()
        for (exception in cosmeticExceptions) {
            if (exception.domains.isEmpty() || exception.domains.any { hostMatchesDomain(host, it) }) {
                exceptions.add(exception.selector)
            }
        }
        val css = StringBuilder()
        val selectors = ArrayList<String>()
        for (rule in cosmeticHides) {
            if (rule.domains.isNotEmpty() && rule.domains.none { hostMatchesDomain(host, it) }) continue
            if (rule.value.raw in exceptions) continue
            selectors.add(rule.value.selector)
        }
        if (selectors.isNotEmpty()) {
            css.append(selectors.joinToString(",")).append("{display:none!important}\n")
        }
        for (rule in cosmeticStyles) {
            if (rule.domains.isNotEmpty() && rule.domains.none { hostMatchesDomain(host, it) }) continue
            if (rule.value.raw in exceptions) continue
            css.append(rule.value.css).append('\n')
        }
        return css.toString()
    }

    fun scriptletsForHost(hostRaw: String): List<PaywallScriptlet> {
        val host = normalizeFilterHost(hostRaw)
        if (host.isEmpty()) return emptyList()
        val result = LinkedHashSet<PaywallScriptlet>()
        for (rule in scriptletRules) {
            if (rule.domains.isEmpty() || rule.domains.any { hostMatchesDomain(host, it) }) {
                result.add(rule.scriptlet)
            }
        }
        return result.toList()
    }

    fun proceduralForHost(hostRaw: String): List<PaywallProceduralRule> {
        val host = normalizeFilterHost(hostRaw)
        if (host.isEmpty()) return emptyList()
        val result = LinkedHashSet<PaywallProceduralRule>()
        for (rule in proceduralRules) {
            if (rule.domains.isEmpty() || rule.domains.any { hostMatchesDomain(host, it) }) {
                result.add(rule.value)
            }
        }
        return result.toList()
    }
}

internal fun parsePaywallFilters(lines: List<String>): PaywallFilterDatabase {
    val networkRules = ArrayList<PaywallNetworkRule>()
    val hideRules = ArrayList<DomainScoped<PaywallCosmeticHide>>()
    val styleRules = ArrayList<DomainScoped<PaywallCosmeticStyle>>()
    val procRules = ArrayList<DomainScoped<PaywallProceduralRule>>()
    val exceptions = ArrayList<PaywallCosmeticException>()
    val scriptlets = ArrayList<PaywallScriptletRule>()

    for (rawLine in lines) {
        val line = rawLine.trim()
        if (line.isEmpty() || line.startsWith("!") || line.startsWith("[")) continue
        if (line.contains("#@#")) {
            val idx = line.indexOf("#@#")
            val domains = parseDomains(line.substring(0, idx))
            val selector = line.substring(idx + 3).trim()
            if (selector.isNotEmpty()) exceptions.add(PaywallCosmeticException(domains, selector))
            continue
        }
        if (line.contains("##")) {
            val idx = line.indexOf("##")
            val domains = parseDomains(line.substring(0, idx))
            val body = line.substring(idx + 2).trim()
            if (body.isEmpty()) continue
            if (body.startsWith("+js(") && body.endsWith(")")) {
                val inner = body.substring(4, body.length - 1)
                val parts = splitScriptletArgs(inner)
                val name = parts.firstOrNull()?.trim()?.lowercase(Locale.US).orEmpty()
                if (name.isNotEmpty()) {
                    val args = parts.drop(1).map { normalizeScriptletArg(it) }
                    scriptlets.add(PaywallScriptletRule(domains, PaywallScriptlet(name, args)))
                }
                continue
            }
            val styleIdx = body.lastIndexOf(":style(")
            if (styleIdx > 0 && body.endsWith(")")) {
                val selector = body.substring(0, styleIdx).trim()
                val declaration = body.substring(styleIdx + 7, body.length - 1).trim()
                if (selector.isNotEmpty() && declaration.isNotEmpty()) {
                    styleRules.add(
                        DomainScoped(
                            domains,
                            PaywallCosmeticStyle(body, "$selector{$declaration}"),
                        )
                    )
                }
                continue
            }
            val upwardIdx = body.indexOf(":upward(")
            if (upwardIdx > 0) {
                val openIdx = upwardIdx + 7
                val close = findMatchingParen(body, openIdx)
                if (close > 0) {
                    val base = body.substring(0, upwardIdx).trim()
                    val arg = body.substring(openIdx + 1, close).trim()
                    val trailing = body.substring(close + 1).trim()
                    if (base.isNotEmpty() && arg.isNotEmpty()) {
                        procRules.add(
                            DomainScoped(domains, PaywallProceduralRule(base, arg, trailing))
                        )
                    }
                    continue
                }
            }
            if (body.endsWith(":remove()")) {
                val selector = body.removeSuffix(":remove()").trim()
                if (selector.isNotEmpty()) {
                    hideRules.add(DomainScoped(domains, PaywallCosmeticHide(body, selector)))
                }
                continue
            }
            hideRules.add(DomainScoped(domains, PaywallCosmeticHide(body, body)))
            continue
        }
        parseNetworkRule(line)?.let { networkRules.add(it) }
    }

    val unrestricted = ArrayList<PaywallNetworkRule>()
    val indexed = HashMap<String, MutableList<PaywallNetworkRule>>()
    for (rule in networkRules) {
        if (rule.includeDomains.isEmpty()) {
            unrestricted.add(rule)
        } else {
            for (domain in rule.includeDomains) {
                indexed.getOrPut(domain) { ArrayList() }.add(rule)
            }
        }
    }
    return PaywallFilterDatabase(
        networkUnrestricted = unrestricted,
        networkByDomain = indexed,
        cosmeticHides = hideRules.distinct(),
        cosmeticStyles = styleRules.distinct(),
        proceduralRules = procRules.distinct(),
        cosmeticExceptions = exceptions.distinct(),
        scriptletRules = scriptlets.distinct(),
    )
}

private fun parseDomains(prefix: String): List<String> {
    if (prefix.isBlank()) return emptyList()
    val out = ArrayList<String>(2)
    for (token in prefix.split(',')) {
        val trimmed = token.trim().lowercase(Locale.US).trimEnd('.')
        if (trimmed.isEmpty() || trimmed == "*" || trimmed.startsWith("~")) continue
        out.add(trimmed)
    }
    return out
}

private fun parseNetworkRule(rawLine: String): PaywallNetworkRule? {
    var line = rawLine
    val exception = line.startsWith("@@")
    if (exception) line = line.substring(2)
    var patternPart = line
    var optionsPart = ""
    val dollar = line.lastIndexOf('$')
    if (dollar > 0 && dollar < line.length - 1) {
        val candidate = line.substring(dollar + 1)
        if (isValidOptions(candidate)) {
            patternPart = line.substring(0, dollar)
            optionsPart = candidate
        }
    }
    if (patternPart.isEmpty()) return null
    var includeDomains: List<String> = emptyList()
    var excludeDomains: List<String> = emptyList()
    val requiredTypes = HashSet<PaywallResourceKind>()
    val excludedTypes = HashSet<PaywallResourceKind>()
    var thirdPartyOnly = false
    var firstPartyOnly = false
    var important = false
    if (optionsPart.isNotEmpty()) {
        for (rawOption in optionsPart.split(',')) {
            val option = rawOption.trim()
            if (option.isEmpty()) continue
            when {
                option.startsWith("domain=") -> {
                    val include = ArrayList<String>()
                    val exclude = ArrayList<String>()
                    for (token in option.substring(7).split('|')) {
                        val trimmed = token.trim().lowercase(Locale.US).trimEnd('.')
                        if (trimmed.isEmpty()) continue
                        if (trimmed.startsWith("~")) {
                            val domain = trimmed.substring(1)
                            if (domain.isNotEmpty()) exclude.add(domain)
                        } else {
                            include.add(trimmed)
                        }
                    }
                    includeDomains = include
                    excludeDomains = exclude
                }
                option == "important" -> important = true
                option == "third-party" || option == "3p" -> thirdPartyOnly = true
                option == "~third-party" || option == "~3p" -> firstPartyOnly = true
                option == "first-party" || option == "1p" -> firstPartyOnly = true
                option == "~first-party" || option == "~1p" -> thirdPartyOnly = true
                option == "inline-script" -> return null
                else -> {
                    val negated = option.startsWith("~")
                    val name = if (negated) option.substring(1) else option
                    val kind = resourceKindOption(name) ?: return null
                    if (negated) excludedTypes.add(kind) else requiredTypes.add(kind)
                }
            }
        }
    }
    val regex = runCatching { buildNetworkRegex(patternPart) }.getOrNull() ?: return null
    return PaywallNetworkRule(
        regex = regex,
        exception = exception,
        important = important,
        includeDomains = includeDomains,
        excludeDomains = excludeDomains,
        requiredTypes = requiredTypes,
        excludedTypes = excludedTypes,
        thirdPartyOnly = thirdPartyOnly,
        firstPartyOnly = firstPartyOnly,
    )
}

private fun isValidOptions(options: String): Boolean {
    if (options.isEmpty()) return false
    for (rawOption in options.split(',')) {
        val option = rawOption.trim()
        if (option.isEmpty()) return false
        if (option.startsWith("domain=")) {
            if (option.length <= 7) return false
            continue
        }
        val name = option.removePrefix("~")
        val known = name == "important" ||
            name == "third-party" ||
            name == "3p" ||
            name == "first-party" ||
            name == "1p" ||
            name == "inline-script" ||
            resourceKindOption(name) != null
        if (!known) return false
    }
    return true
}

private fun resourceKindOption(name: String): PaywallResourceKind? = when (name) {
    "script" -> PaywallResourceKind.SCRIPT
    "xmlhttprequest", "xhr" -> PaywallResourceKind.XHR
    "stylesheet", "css" -> PaywallResourceKind.STYLESHEET
    "subdocument" -> PaywallResourceKind.SUBDOCUMENT
    "image" -> PaywallResourceKind.IMAGE
    "font" -> PaywallResourceKind.FONT
    "media" -> PaywallResourceKind.MEDIA
    "other" -> PaywallResourceKind.OTHER
    else -> null
}

private fun buildNetworkRegex(pattern: String): Regex {
    if (pattern == "*") return Regex(".*", RegexOption.IGNORE_CASE)
    if (pattern.length >= 2 && pattern.startsWith("/") && pattern.endsWith("/")) {
        return Regex(pattern.substring(1, pattern.length - 1), RegexOption.IGNORE_CASE)
    }
    var p = pattern
    val domainAnchor: Boolean
    var startAnchor = false
    if (p.startsWith("||")) {
        domainAnchor = true
        p = p.substring(2)
    } else {
        domainAnchor = false
        if (p.startsWith("|")) {
            startAnchor = true
            p = p.substring(1)
        }
    }
    var endAnchor = false
    if (p.endsWith("|")) {
        endAnchor = true
        p = p.dropLast(1)
    }
    val sb = StringBuilder(p.length + 24)
    if (domainAnchor) {
        sb.append("^https?://(?:[a-z0-9-]+\\.)*")
    } else if (startAnchor) {
        sb.append('^')
    }
    for (c in p) {
        when (c) {
            '*' -> sb.append(".*")
            '^' -> sb.append("(?:[^a-zA-Z0-9_.%-]|$)")
            in "\\$.|?+()[]{}" -> {
                sb.append('\\')
                sb.append(c)
            }
            else -> sb.append(c)
        }
    }
    if (endAnchor) sb.append('$')
    return Regex(sb.toString(), RegexOption.IGNORE_CASE)
}

private fun findMatchingParen(text: String, openIndex: Int): Int {
    if (openIndex >= text.length || text[openIndex] != '(') return -1
    var depth = 0
    for (i in openIndex until text.length) {
        when (text[i]) {
            '(' -> depth++
            ')' -> {
                depth--
                if (depth == 0) return i
            }
        }
    }
    return -1
}

internal fun normalizeFilterHost(raw: String): String =
    raw.trim().lowercase(Locale.US).trimEnd('.')

internal fun hostMatchesDomain(host: String, domain: String): Boolean =
    host == domain || host.endsWith(".$domain")

internal fun domainSuffixes(host: String): List<String> {
    val out = ArrayList<String>(4)
    var current = host
    while (current.isNotEmpty()) {
        out.add(current)
        val dot = current.indexOf('.')
        if (dot < 0) break
        current = current.substring(dot + 1)
        if (current.isEmpty()) break
    }
    return out
}

internal fun filterHostFromUrl(url: String?): String {
    if (url.isNullOrBlank()) return ""
    val schemeIdx = url.indexOf("://")
    var rest = if (schemeIdx >= 0) url.substring(schemeIdx + 3) else url
    val end = rest.indexOfFirst { it == '/' || it == '?' || it == '#' }
    if (end >= 0) rest = rest.substring(0, end)
    val at = rest.lastIndexOf('@')
    if (at >= 0) rest = rest.substring(at + 1)
    val colon = rest.lastIndexOf(':')
    if (colon >= 0 && rest.indexOf(']') < colon) rest = rest.substring(0, colon)
    return normalizeFilterHost(rest)
}

internal fun registrableDomain(host: String): String {
    if (host.isEmpty()) return host
    val parts = host.split('.')
    if (parts.size <= 2) return host
    val lastTwo = parts[parts.size - 2] + "." + parts[parts.size - 1]
    val take = if (lastTwo in TWO_PART_TLDS) 3 else 2
    return parts.takeLast(minOf(take, parts.size)).joinToString(".")
}

private val TWO_PART_TLDS = setOf(
    "co.uk", "org.uk", "me.uk", "ac.uk", "gov.uk",
    "com.au", "net.au", "org.au", "edu.au", "gov.au",
    "co.nz", "net.nz", "org.nz",
    "co.jp", "ne.jp", "or.jp", "ac.jp",
    "com.br", "com.mx", "com.ar", "com.tr", "com.sg", "com.hk", "com.tw", "com.cn",
    "co.in", "co.za", "co.kr", "co.il", "com.ua", "com.pl", "com.es", "com.ph",
    "com.my", "co.id", "co.th", "com.vn", "com.pk", "com.eg", "com.ng", "com.co",
    "com.pe", "com.ve", "com.uy", "com.py", "com.bo", "com.ec", "com.gt", "com.do",
    "com.pr", "co.cr", "co.ke", "com.gh", "com.bd", "com.np", "com.lk", "com.mt",
    "com.cy", "co.at", "or.at", "gv.at",
)

/**
 * Splits a uBO scriptlet argument list on top-level unescaped commas, respecting
 * quotes, regex literals, nested brackets and `\,` escapes used in filter lists.
 */
internal fun splitScriptletArgs(input: String): List<String> {
    val args = ArrayList<String>(6)
    val sb = StringBuilder()
    var inSingle = false
    var inDouble = false
    var inRegex = false
    var inRegexClass = false
    var depth = 0
    var i = 0
    fun flush() {
        args.add(sb.toString().trim())
        sb.setLength(0)
    }
    while (i < input.length) {
        val c = input[i]
        if (c == '\\' && i + 1 < input.length) {
            val next = input[i + 1]
            if (next == ',' && !inSingle && !inDouble) {
                sb.append(',')
            } else {
                sb.append(c).append(next)
            }
            i += 2
            continue
        }
        if (inRegex) {
            sb.append(c)
            if (c == '[' && !inRegexClass) {
                inRegexClass = true
            } else if (c == ']' && inRegexClass) {
                inRegexClass = false
            } else if (c == '/' && !inRegexClass) {
                inRegex = false
            }
            i++
            continue
        }
        if (inSingle) {
            sb.append(c)
            if (c == '\'') inSingle = false
            i++
            continue
        }
        if (inDouble) {
            sb.append(c)
            if (c == '"') inDouble = false
            i++
            continue
        }
        when (c) {
            '\'' -> {
                inSingle = true
                sb.append(c)
            }
            '"' -> {
                inDouble = true
                sb.append(c)
            }
            '/' -> {
                val trimmed = sb.toString().trim()
                if (trimmed.isEmpty()) {
                    val next = input.getOrNull(i + 1)
                    if (next != null && next != '*' && next != '/') {
                        inRegex = true
                    }
                }
                sb.append(c)
            }
            '(', '[', '{' -> {
                depth++
                sb.append(c)
            }
            ')', ']', '}' -> {
                if (depth > 0) depth--
                sb.append(c)
            }
            ',' -> {
                if (depth == 0) flush() else sb.append(c)
            }
            else -> sb.append(c)
        }
        i++
    }
    flush()
    return args
}

internal fun normalizeScriptletArg(raw: String): String {
    var s = raw.trim()
    if (s.length >= 2) {
        val first = s.first()
        val last = s.last()
        if ((first == '\'' && last == '\'') || (first == '"' && last == '"')) {
            s = s.substring(1, s.length - 1)
            s = s.replace("\\'", "'").replace("\\\"", "\"").replace("\\\\", "\\")
        }
    }
    return s
}

internal fun paywallJsString(value: String): String {
    val sb = StringBuilder(value.length + 16)
    sb.append('"')
    for (c in value) {
        when (c) {
            '\\' -> sb.append("\\\\")
            '"' -> sb.append("\\\"")
            '\n' -> sb.append("\\n")
            '\r' -> sb.append("\\r")
            '\t' -> sb.append("\\t")
            '\u2028' -> sb.append("\\u2028")
            '\u2029' -> sb.append("\\u2029")
            else -> if (c.code < 0x20) sb.append("\\u").append(c.code.toString(16).padStart(4, '0')) else sb.append(c)
        }
    }
    sb.append('"')
    return sb.toString()
}
