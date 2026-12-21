package ir.behnamapps.fascratch.home

import org.junit.Assert.*
import org.junit.Test

class HomeBannerAudienceKeyTest {
    private fun key(secret: String = "account-a", market: String = "myket", enabled: Boolean = true, courses: List<String> = listOf("a", "b")) =
        HomeBannerAudienceKey.of(secret, market, enabled, courses)

    @Test fun orderAndDuplicatePurchasesDoNotInvalidateCache() {
        assertEquals(key(), key(courses = listOf("b", "a", "a")))
    }

    @Test fun accountMarketAndPaidAccessChangesCannotReuseAnotherAudienceSnapshot() {
        listOf(key(secret = "account-b"), key(market = "cafebazaar"), key(enabled = false), key(courses = emptyList()), key(courses = listOf("a"))).forEach {
            assertNotEquals(key(), it)
        }
        assertTrue(key().matches(Regex("[a-f0-9]{64}")))
        assertFalse(key().contains("account-a"))
    }
}
