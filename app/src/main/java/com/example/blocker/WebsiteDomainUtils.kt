package com.example.blocker

/**
 * Pure helpers for turning whatever a person types (or Chrome shows in its address bar) into a
 * bare domain, and for matching hosts against saved domains.
 */
object WebsiteDomainUtils {

    private val SCHEME_REGEX = Regex("^[a-z][a-z0-9+.-]*://")
    private val DOMAIN_REGEX =
        Regex("^[a-z0-9]([a-z0-9-]*[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)+$")

    /**
     * "https://www.Reddit.com/r/all?x=1" -> "reddit.com". Returns null when the text is not a
     * plausible domain (empty, contains spaces such as a search phrase, no dot, numeric TLD).
     */
    fun normalizeDomain(input: String): String? {
        var s = input.trim().lowercase()
        if (s.isEmpty() || s.any { it.isWhitespace() }) return null

        s = s.replaceFirst(SCHEME_REGEX, "")

        val pathStart = s.indexOfFirst { it == '/' || it == '?' || it == '#' }
        if (pathStart >= 0) s = s.substring(0, pathStart)

        val at = s.lastIndexOf('@')
        if (at >= 0) s = s.substring(at + 1)

        val colon = s.indexOf(':')
        if (colon >= 0) s = s.substring(0, colon)

        s = s.trimEnd('.')
        if (s.startsWith("www.")) s = s.removePrefix("www.")

        if (!DOMAIN_REGEX.matches(s)) return null
        if (s.substringAfterLast('.').none { it.isLetter() }) return null
        return s
    }

    /** True when [host] is [domain] itself or any subdomain of it. Both must be normalized. */
    fun hostMatchesDomain(host: String, domain: String): Boolean =
        host == domain || host.endsWith(".$domain")
}
