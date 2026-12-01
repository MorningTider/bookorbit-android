package com.bookorbit.feature.bookdetail

import com.bookorbit.core.model.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class PersonalRatingContractTest {
    @Test
    fun capabilitiesDoNotDependOnVersionGuessing() {
        val legacy = Json.decodeFromString<AppInfo>("""{"version":"3.11.0"}""")
        assertFalse(legacy.supportsPersonalRatings())
        val server =
            AppInfo("custom", features = listOf("personal-book-rating", "half-star-ratings"))
        assertTrue(server.supportsHalfStarRatings())
        assertFalse(
            AppInfo("custom", features = listOf("half-star-ratings")).supportsHalfStarRatings()
        )
    }

    @Test
    fun fractionalValuesAndExplicitClearUsePersonalContract() {
        assertEquals("{\"rating\":3.5}", Json.encodeToString(PersonalRatingRequest(3.5)))
        assertEquals(
            "{\"rating\":null}",
            Json { explicitNulls = false }.encodeToString(PersonalRatingRequest(null)),
        )
        assertTrue(validPersonalRating(.5, true))
        assertTrue(validPersonalRating(null, false))
        assertFalse(validPersonalRating(3.5, false))
        listOf(Double.NaN, Double.POSITIVE_INFINITY, 0.0, 5.5, 3.25).forEach {
            assertFalse(validPersonalRating(it, true))
        }
    }
}
