package ir.payamguard.sms.domain

import java.net.URI

data class OfflineLinkPreview(
    val fullUrl: String,
    val domain: String,
    val isHttps: Boolean,
    val isShortenedOrSuspicious: Boolean
)

object LinkParser {
    private val urlRegex = Regex(
        "(https?://[\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]+|www\\.[\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]+)",
        RegexOption.IGNORE_CASE
    )

    private val shorteners = setOf(
        "bit.ly", "tinyurl.com", "yun.ir", "b2n.ir", "zil.ink", "t.co", "rb.gy", "is.gd", "shorturl.at"
    )

    fun extractFirstLink(body: String): OfflineLinkPreview? {
        val match = urlRegex.find(body) ?: return null
        val raw = match.value.trimEnd('.', ',', ')', ']', '؛', '،')
        val normalizedUrl = if (raw.startsWith("http://", true) || raw.startsWith("https://", true)) {
            raw
        } else {
            "https://$raw"
        }
        val host = try {
            URI(normalizedUrl).host?.removePrefix("www.")?.lowercase() ?: raw
        } catch (_: Exception) {
            raw
        }
        val suspicious = shorteners.any { host == it || host.endsWith(".$it") } ||
            !normalizedUrl.startsWith("https://", true)

        return OfflineLinkPreview(
            fullUrl = normalizedUrl,
            domain = host,
            isHttps = normalizedUrl.startsWith("https://", true),
            isShortenedOrSuspicious = suspicious
        )
    }
}
