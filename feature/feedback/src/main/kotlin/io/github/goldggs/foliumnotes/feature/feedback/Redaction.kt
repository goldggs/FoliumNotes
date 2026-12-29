package io.github.goldggs.foliumnotes.feature.feedback

/**
 * Removes private details from every text field before it is previewed or sent (BUILD_PROMPT section 9.2).
 * Email addresses and IP addresses become placeholders. Paths inside the app's own folders keep only the part
 * after the app folder. Other paths, bearer tokens, and token-like strings become placeholders.
 */
public object Redaction {
    private const val APP_PACKAGE = "io.github.goldggs.foliumnotes"
    private const val APP_PATH_LABEL = "app:/"
    private const val MIN_TOKEN_LENGTH = 24

    private val appPrefixes =
        listOf(
            "/data/user/0/$APP_PACKAGE/",
            "/data/data/$APP_PACKAGE/",
            "/storage/emulated/0/Android/data/$APP_PACKAGE/",
        )
    private val email = Regex("[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}")
    private val path = Regex("(?<![A-Za-z0-9_.])(?:file://)?/[^\\s\"'<>]+")
    private val bearer = Regex("(?i)bearer\\s+\\S+")
    private val githubToken = Regex("\\b(?:gh[pousr]_|github_pat_)[A-Za-z0-9_]+")
    private val ipv6 =
        Regex(
            "\\b(?:[0-9A-Fa-f]{1,4}:){7}[0-9A-Fa-f]{1,4}\\b|\\b(?:[0-9A-Fa-f]{1,4}:)+:[0-9A-Fa-f:]*",
        )
    private val ipv4 = Regex("\\b(?:\\d{1,3}\\.){3}\\d{1,3}\\b")
    private val longRun = Regex("[A-Za-z0-9_\\-]{$MIN_TOKEN_LENGTH,}")

    /** Returns [input] with every private detail replaced. Plain words and short numbers are left alone. */
    public fun redact(input: String): String {
        var text = email.replace(input, "<email>")
        text = path.replace(text) { redactPath(it.value) }
        text = bearer.replace(text, "Bearer <token>")
        text = githubToken.replace(text, "<token>")
        text = ipv6.replace(text, "<ip>")
        text = ipv4.replace(text, "<ip>")
        return longRun.replace(text) { match ->
            if (looksLikeToken(match.value)) "<token>" else match.value
        }
    }

    private fun redactPath(raw: String): String {
        val withoutScheme = raw.removePrefix("file://")
        for (prefix in appPrefixes) {
            if (withoutScheme.startsWith(prefix)) {
                return APP_PATH_LABEL + withoutScheme.removePrefix(prefix)
            }
        }
        return "<path>"
    }

    private fun looksLikeToken(value: String): Boolean = value.any { it.isDigit() } && value.any { it.isLetter() }
}
