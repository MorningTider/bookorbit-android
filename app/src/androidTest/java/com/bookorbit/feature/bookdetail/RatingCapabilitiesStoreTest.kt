package com.bookorbit.feature.bookdetail

import androidx.test.platform.app.InstrumentationRegistry
import com.bookorbit.core.model.*
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class RatingCapabilitiesStoreTest {
    @Test
    fun reopenedStoreRetainsOnlyMatchingServerAndUserCapabilities() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val owner = "https://fixture-${System.nanoTime()}.invalid" to 7
        val store = RatingCapabilitiesStore(context, Json)
        val info = AppInfo("3.11.0", features = listOf("personal-book-rating", "half-star-ratings"))
        store.save(owner, info)
        val reopened = RatingCapabilitiesStore(context, Json)
        assertTrue(reopened.load(owner)!!.supportsHalfStarRatings())
        assertNull(reopened.load(owner.first to 8))
        assertNull(reopened.load("https://another.invalid" to 7))
        reopened.save(owner, AppInfo("3.10.0"))
        assertFalse(store.load(owner)!!.supportsPersonalRatings())
    }
}
