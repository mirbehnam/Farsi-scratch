package ir.behnamapps.fascratch.home

import java.security.MessageDigest

/** Local cache namespace only; targeting is decided by the server, never by these claims. */
internal object HomeBannerAudienceKey {
    fun of(secret: String, market: String, enabled: Boolean, paidCourses: List<String>): String {
        val source = listOf(secret, market, enabled.toString(), paidCourses.distinct().sorted().joinToString(",")).joinToString("\n")
        return MessageDigest.getInstance("SHA-256").digest(source.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }
}
