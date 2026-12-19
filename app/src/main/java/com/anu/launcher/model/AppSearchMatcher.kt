package com.anu.launcher.model

/**
 * Shared matching & ranking utilities for searching apps by display label or Android packageName
 * (e.g., typing "twitter" finds X via com.twitter.android) and word-boundary matching in the A–Z rail.
 */
object AppSearchMatcher {
    private val COMMON_PACKAGE_ROOTS = setOf(
        "com", "org", "net", "io", "co", "in", "me", "dev", "app", "edu", "gov",
        "uk", "de", "jp", "cn", "ru", "fr", "eu", "au", "ca", "br", "tv", "gg",
        "ai", "xyz", "info", "biz"
    )

    fun hasWordStartingWith(text: String, query: String): Boolean {
        val trimmed = text.trimStart()
        if (query.isEmpty() || trimmed.length <= query.length) return false
        for (i in 1..(trimmed.length - query.length)) {
            val prev = trimmed[i - 1]
            val ch = trimmed[i]
            val isBoundary = !prev.isLetterOrDigit() || (ch.isUpperCase() && prev.isLowerCase())
            if (isBoundary && trimmed.regionMatches(i, query, 0, query.length, ignoreCase = true)) {
                return true
            }
        }
        return false
    }

    fun hasWordStartingWithChar(text: String, targetUpper: Char): Boolean {
        val trimmed = text.trimStart()
        for (i in 1 until trimmed.length) {
            val ch = trimmed[i]
            if (ch.uppercaseChar() != targetUpper) continue
            val prev = trimmed[i - 1]
            val isBoundary = !prev.isLetterOrDigit() || (ch.isUpperCase() && prev.isLowerCase())
            if (isBoundary) return true
        }
        return false
    }

    /**
     * Returns 0 for a prefix match on a meaningful package segment (or dotted package prefix),
     * 1 for a substring match, or -1 if no match.
     * Skips generic leading reverse-DNS roots (com/org/net/...) unless the query contains '.'
     * so typing "com" or a single letter doesn't flood results with unrelated apps.
     */
    fun packageMatchRank(packageName: String, query: String): Int {
        val q = query.trim()
        if (q.isEmpty() || packageName.isBlank()) return -1
        if (q.contains('.')) {
            return when {
                packageName.startsWith(q, ignoreCase = true) -> 0
                packageName.contains(q, ignoreCase = true) -> 1
                else -> -1
            }
        }
        if (q.length < 2) return -1
        val segments = packageName.split('.')
        val startIdx = if (segments.size > 1 && segments[0].lowercase() in COMMON_PACKAGE_ROOTS) 1 else 0
        var hasContains = false
        for (i in startIdx until segments.size) {
            val seg = segments[i]
            if (seg.startsWith(q, ignoreCase = true)) return 0
            if (seg.contains(q, ignoreCase = true)) hasContains = true
        }
        return if (hasContains) 1 else -1
    }

    /**
     * Extracts word-start initials from [text], honoring non-alphanumeric separators and camelCase
     * transitions (e.g. "HDFC Bank App" -> "hba", "Where is My Train" -> "wimt", "MyPortfolio" -> "mp").
     */
    private fun wordInitialsLower(text: String): String {
        val trimmed = text.trimStart()
        if (trimmed.isEmpty()) return ""
        val sb = StringBuilder()
        for (i in trimmed.indices) {
            val ch = trimmed[i]
            if (!ch.isLetterOrDigit()) continue
            val isStart = if (i == 0) {
                true
            } else {
                val prev = trimmed[i - 1]
                !prev.isLetterOrDigit() || (ch.isUpperCase() && prev.isLowerCase())
            }
            if (isStart) sb.append(ch.lowercaseChar())
        }
        return sb.toString()
    }

    /**
     * Acronym match on word initials (query length >= 2, alphanumeric only):
     * 0 = initials start with query (e.g. "hb" -> "HDFC Bank", "wimt" -> "Where is My Train")
     * 1 = query is an ordered subsequence of initials (e.g. "wm" -> "Where is My Train")
     * -1 = no acronym match
     */
    fun acronymMatchRank(label: String, query: String): Int {
        val q = query.trim().lowercase()
        if (q.length < 2 || q.any { !it.isLetterOrDigit() }) return -1
        val initials = wordInitialsLower(label)
        if (initials.length < q.length) return -1
        if (initials.startsWith(q)) return 0
        var qi = 0
        for (ch in initials) {
            if (ch == q[qi]) {
                qi++
                if (qi == q.length) return 1
            }
        }
        return -1
    }

    /**
     * Ordered fuzzy subsequence match anchored to a word boundary for the first query character
     * (e.g. "trmx" -> "Termux", "gpy" -> "GPay", "ffx" -> "Firefox", "wsp" -> "WhatsApp").
     */
    fun fuzzySubsequenceMatch(label: String, query: String): Boolean {
        val q = query.trim().lowercase()
        if (q.length < 2 || q.any { it.isWhitespace() }) return false
        val trimmed = label.trimStart()
        if (trimmed.length < q.length) return false
        val lower = trimmed.lowercase()
        val firstChar = q[0]
        // Try starting from any word boundary (including index 0) where firstChar matches
        for (start in lower.indices) {
            if (lower[start] != firstChar) continue
            val isBoundary = start == 0 ||
                !trimmed[start - 1].isLetterOrDigit() ||
                (trimmed[start].isUpperCase() && trimmed[start - 1].isLowerCase())
            if (!isBoundary) continue
            var qi = 1
            var lastIdx = start
            for (i in (start + 1) until lower.length) {
                if (lower[i] == q[qi]) {
                    qi++
                    lastIdx = i
                    if (qi == q.length) {
                        // Keep fuzzy span reasonably tight so short queries don't produce noisy matches
                        val span = lastIdx - start + 1
                        val maxSpan = maxOf(q.length * 4, q.length + 6)
                        if (span <= maxSpan) return true
                        break
                    }
                }
            }
        }
        return false
    }

    /**
     * Unified search relevance tier (lower is better, -1 means no match):
     * 0 = label starts with query
     * 1 = a word in label starts with query
     * 2 = label contains query
     * 3 = word-initial acronym prefix match (e.g. "hb" -> "HDFC Bank")
     * 4 = word-initial acronym subsequence match (e.g. "wm" -> "Where is My Train")
     * 5 = packageName segment starts with query (e.g. "twitter" -> com.twitter.android)
     * 6 = packageName segment contains query
     * 7 = word-anchored fuzzy subsequence match (e.g. "trmx" -> "Termux", "gpy" -> "GPay")
     */
    fun t9DigitForChar(ch: Char): Char? = when (ch.lowercaseChar()) {
        'a', 'b', 'c' -> '2'
        'd', 'e', 'f' -> '3'
        'g', 'h', 'i' -> '4'
        'j', 'k', 'l' -> '5'
        'm', 'n', 'o' -> '6'
        'p', 'q', 'r', 's' -> '7'
        't', 'u', 'v' -> '8'
        'w', 'x', 'y', 'z' -> '9'
        in '0'..'9' -> ch
        else -> null
    }

    private val T9_WHITESPACE_REGEX = Regex("\\s+")

    fun isT9DigitQuery(query: String): Boolean {
        val q = query.trim()
        return q.isNotEmpty() &&
            q.all { it in '0'..'9' || it.isWhitespace() } &&
            q.any { it in '2'..'9' }
    }

    /**
     * T9 keypad match against [label] and [packageName] for digit queries (2-9, 0-9, spaces):
     * 1 = T9 prefix of label or ordered multi-word T9 prefix (e.g. "942" -> "WhatsApp", "43 22" -> "HDFC Bank")
     * 2 = T9 prefix of any word inside label (e.g. "226" -> "HDFC Bank")
     * 3 = T9 prefix of word initials (e.g. "42" -> "HDFC Bank")
     * 4 = T9 substring inside label (query length >= 2)
     * 6 = T9 prefix of a meaningful package segment (query length >= 3)
     */
    fun t9MatchRank(label: String, packageName: String, query: String): Int {
        val q = query.trim()
        if (!isT9DigitQuery(q)) return -1
        val tokens = q.split(T9_WHITESPACE_REGEX).filter { it.isNotEmpty() }
        val compactQuery = tokens.joinToString("")
        val trimmed = label.trimStart()
        if (trimmed.isNotEmpty()) {
            val compact = StringBuilder(trimmed.length)
            val wordStarts = ArrayList<Int>(4)
            val wordDigits = ArrayList<String>(4)
            val currentWord = StringBuilder()
            val initials = StringBuilder(6)
            for (i in trimmed.indices) {
                val ch = trimmed[i]
                val digit = t9DigitForChar(ch) ?: continue
                val isBoundary = i == 0 ||
                    !trimmed[i - 1].isLetterOrDigit() ||
                    (ch.isUpperCase() && trimmed[i - 1].isLowerCase())
                if (isBoundary) {
                    if (currentWord.isNotEmpty()) {
                        wordDigits.add(currentWord.toString())
                        currentWord.setLength(0)
                    }
                    wordStarts.add(compact.length)
                    initials.append(digit)
                }
                compact.append(digit)
                currentWord.append(digit)
            }
            if (currentWord.isNotEmpty()) {
                wordDigits.add(currentWord.toString())
            }
            if (tokens.size > 1) {
                var wordIdx = 0
                var matchedAll = true
                for (tok in tokens) {
                    var found = false
                    while (wordIdx < wordDigits.size) {
                        if (wordDigits[wordIdx].startsWith(tok)) {
                            found = true
                            wordIdx++
                            break
                        }
                        wordIdx++
                    }
                    if (!found) {
                        matchedAll = false
                        break
                    }
                }
                if (matchedAll) return 1
            }
            val compactStr = compact.toString()
            if (compactStr.startsWith(compactQuery)) return 1
            for (idx in 1 until wordStarts.size) {
                val pos = wordStarts[idx]
                if (pos + compactQuery.length <= compactStr.length &&
                    compactStr.regionMatches(pos, compactQuery, 0, compactQuery.length)
                ) {
                    return 2
                }
            }
            if (compactQuery.length >= 2 && initials.toString().startsWith(compactQuery)) return 3
            if (compactQuery.length >= 2 && compactStr.contains(compactQuery)) return 4
        }
        if (compactQuery.length >= 3 && packageName.isNotBlank()) {
            val segments = packageName.split('.')
            val startIdx = if (segments.size > 1 && segments[0].lowercase() in COMMON_PACKAGE_ROOTS) 1 else 0
            for (i in startIdx until segments.size) {
                val segDigits = buildString {
                    segments[i].forEach { c -> t9DigitForChar(c)?.let { append(it) } }
                }
                if (segDigits.startsWith(compactQuery)) return 6
            }
        }
        return -1
    }

    fun labelOrPackageMatchRank(label: String, packageName: String, query: String): Int {
        val q = query.trim()
        if (q.isEmpty()) return 0
        val trimmedLabel = label.trimStart()
        if (trimmedLabel.startsWith(q, ignoreCase = true)) return 0
        if (hasWordStartingWith(trimmedLabel, q)) return 1
        if (trimmedLabel.contains(q, ignoreCase = true)) return 2
        when (acronymMatchRank(trimmedLabel, q)) {
            0 -> return 3
            1 -> return 4
        }
        when (packageMatchRank(packageName, q)) {
            0 -> return 5
            1 -> return 6
        }
        val t9Rank = t9MatchRank(trimmedLabel, packageName, q)
        if (t9Rank >= 0) return t9Rank
        if (fuzzySubsequenceMatch(trimmedLabel, q)) return 7
        return -1
    }

    private val ALIAS_DELIMITER_REGEX = Regex("[,;\n]+")

    fun parseAliases(rawAliases: String): List<String> {
        if (rawAliases.isBlank()) return emptyList()
        val seen = HashSet<String>()
        return rawAliases
            .split(ALIAS_DELIMITER_REGEX)
            .map { it.trim() }
            .filter { it.isNotEmpty() && seen.add(it.lowercase()) }
    }

    /**
     * Matches an [AppInfo] across its effective display [AppInfo.label], its vendor
     * [AppInfo.originalLabel] (when renamed), its [AppInfo.packageName], and any
     * user-defined [AppInfo.searchAliases]. Returns the best (lowest) non-negative rank or -1.
     */
    fun appMatchRank(app: AppInfo, query: String): Int {
        val q = query.trim()
        if (q.isEmpty()) return 0
        var best = labelOrPackageMatchRank(app.label, app.packageName, q)
        if (best == 0) return 0

        if (app.originalLabel.isNotBlank() && !app.originalLabel.equals(app.label, ignoreCase = true)) {
            val origRank = labelOrPackageMatchRank(app.originalLabel, "", q)
            if (origRank >= 0 && (best < 0 || origRank < best)) {
                best = origRank
                if (best == 0) return 0
            }
        }

        if (app.searchAliases.isNotBlank()) {
            val aliases = parseAliases(app.searchAliases)
            for (alias in aliases) {
                val aliasRank = labelOrPackageMatchRank(alias, "", q)
                if (aliasRank >= 0 && (best < 0 || aliasRank < best)) {
                    best = aliasRank
                    if (best == 0) return 0
                }
            }
        }
        return best
    }
}
