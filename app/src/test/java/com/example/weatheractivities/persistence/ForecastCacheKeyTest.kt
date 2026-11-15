package com.example.weatheractivities.persistence

import org.junit.Assert.*
import org.junit.Test

class ForecastCacheKeyTest {
    @Test fun matchesSwiftUnsignedBitPatterns() {
        // IEEE 754 patterns: 1 = 0x3ff0000000000000, -1 = 0xbff0000000000000.
        assertEquals("4607182418800017408|13830554455654793216|Europe/London", ForecastCacheKey.make(1.0, -1.0, "Europe/London"))
    }

    @Test fun signedZeroIsPreserved() {
        assertEquals("0|9223372036854775808|auto", ForecastCacheKey.make(0.0, -0.0, null))
        assertNotEquals(ForecastCacheKey.make(0.0, 0.0, null), ForecastCacheKey.make(-0.0, 0.0, null))
    }

    @Test fun nullMatchesAutoButEmptyAndOtherTimezonesStayDistinct() {
        assertEquals(ForecastCacheKey.make(51.5, -0.12, null), ForecastCacheKey.make(51.5, -0.12, "auto"))
        assertNotEquals(ForecastCacheKey.make(51.5, -0.12, null), ForecastCacheKey.make(51.5, -0.12, ""))
        assertNotEquals(ForecastCacheKey.make(51.5, -0.12, "UTC"), ForecastCacheKey.make(51.5, -0.12, "Europe/London"))
    }

    @Test fun neighboringCoordinateValuesAreNotRoundedTogether() {
        assertNotEquals(ForecastCacheKey.make(51.5, -0.12, null), ForecastCacheKey.make(Math.nextUp(51.5), -0.12, null))
        assertNotEquals(ForecastCacheKey.make(51.5, -0.12, null), ForecastCacheKey.make(51.5, Math.nextUp(-0.12), null))
    }
}
