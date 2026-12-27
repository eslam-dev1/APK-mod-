package com.example

import com.example.apkgod.data.ApiPricingCatalog
import com.example.apkgod.data.ApiUsageTracker
import com.example.apkgod.data.ProviderRateLimitConfig
import com.example.apkgod.data.ProviderType
import com.example.apkgod.ui.SettingsSearchCatalog
import com.example.apkgod.ui.SettingsSubPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiUsageMonitorTest {

    @Test
    fun pricingAndCostEstimatorCalculateExpectedUsd() {
        val freeOrCost = ApiPricingCatalog.calculateCostUsd(
            provider = ProviderType.OPENROUTER,
            model = "qwen/qwen-2.5-coder-32b-instruct:free",
            inputTokens = 100_000,
            outputTokens = 50_000
        )
        assertEquals(0.0, freeOrCost, 0.000001)

        // Gemini 2.5 Flash: $0.15/1M in, $0.60/1M out
        val geminiCost = ApiPricingCatalog.calculateCostUsd(
            provider = ProviderType.GEMINI,
            model = "gemini-2.5-flash",
            inputTokens = 1_000_000,
            outputTokens = 1_000_000
        )
        assertEquals(0.75, geminiCost, 0.00001)

        // Workload estimator: 2000 in + 1000 out * 100 req/day
        val estimate = ApiPricingCatalog.estimateWorkloadCost(
            provider = ProviderType.GROQ,
            model = "llama-3.3-70b-versatile",
            inputTokensPerRequest = 2_000,
            outputTokensPerRequest = 1_000,
            requestsPerDay = 100
        )
        assertTrue(estimate.perRequestUsd > 0.0)
        assertEquals(estimate.perRequestUsd * 100.0, estimate.dailyUsd, 0.00001)
        assertEquals(estimate.dailyUsd * 30.0, estimate.monthlyUsd, 0.00001)
    }

    @Test
    fun slidingWindowRateLimiterEnforcesRpmAndDecaysOverTime() {
        var clock = 1_000_000L
        val tracker = ApiUsageTracker(nowMs = { clock })
        tracker.updateProviderConfig(
            ProviderType.GEMINI,
            ProviderRateLimitConfig(rpmLimit = 2, tpmLimit = 100_000, monthlyBudgetUsd = 5.0)
        )

        assertTrue(tracker.checkRateLimit(ProviderType.GEMINI, 500).allowed)
        tracker.recordUsage(ProviderType.GEMINI, "gemini-2.5-flash", 500, 300, isExact = true, latencyMs = 420)
        clock += 5_000L
        tracker.recordUsage(ProviderType.GEMINI, "gemini-2.5-flash", 400, 200, isExact = true, latencyMs = 380)

        val blocked = tracker.checkRateLimit(ProviderType.GEMINI, 100)
        assertFalse(blocked.allowed)
        assertTrue(blocked.retryAfterSeconds > 0)

        val snapDuringCap = tracker.snapshot(clock)
        val geminiSnap = snapDuringCap.providers.first { it.provider == ProviderType.GEMINI }
        assertEquals(2, geminiSnap.requestsLastMinute)
        assertEquals(1_400, geminiSnap.tokensLastMinute)
        assertTrue(geminiSnap.isThrottled)

        // Advance past the first request's 60s window
        clock += 56_000L
        val allowedAgain = tracker.checkRateLimit(ProviderType.GEMINI, 100)
        assertTrue(allowedAgain.allowed)
        val snapAfterDecay = tracker.snapshot(clock)
        val decayedGemini = snapAfterDecay.providers.first { it.provider == ProviderType.GEMINI }
        assertEquals(1, decayedGemini.requestsLastMinute)
        assertFalse(decayedGemini.isThrottled)
    }

    @Test
    fun rateLimitHitStartsCooldownAndCountsDown() {
        var clock = 500_000L
        val tracker = ApiUsageTracker(nowMs = { clock })
        tracker.recordRateLimitHit(ProviderType.GROQ, "llama-3.3-70b-versatile", retryAfterSeconds = 20)

        val blocked = tracker.checkRateLimit(ProviderType.GROQ, 50)
        assertFalse(blocked.allowed)
        assertEquals(20, blocked.retryAfterSeconds)

        clock += 12_000L
        val snap = tracker.snapshot(clock).providers.first { it.provider == ProviderType.GROQ }
        assertEquals(8, snap.cooldownRemainingSec)
        assertEquals(1, snap.rateLimitHits)
        assertTrue(snap.isThrottled)

        clock += 9_000L
        assertTrue(tracker.checkRateLimit(ProviderType.GROQ, 50).allowed)
    }

    @Test
    fun activeStreamUpdatesLiveOutputTokensAndSparkline() {
        var clock = 2_000_000L
        val tracker = ApiUsageTracker(nowMs = { clock })
        val streamId = tracker.startStreamSession(ProviderType.OPENROUTER, "qwen/qwen-2.5-coder-32b-instruct:free")
        tracker.updateStreamProgress(streamId, 250)

        val duringStream = tracker.snapshot(clock).providers.first { it.provider == ProviderType.OPENROUTER }
        assertEquals(250L, duringStream.totalOutputTokens)
        assertEquals(0L, duringStream.totalInputTokens)
        assertEquals(250, duringStream.recentFiveSecondBuckets.last())
        assertEquals(25.0, duringStream.tokensPerSecond, 0.01)

        tracker.finishStreamSession(streamId)
        tracker.recordUsage(ProviderType.OPENROUTER, "qwen/qwen-2.5-coder-32b-instruct:free", 100, 300)
        val afterStream = tracker.snapshot(clock).providers.first { it.provider == ProviderType.OPENROUTER }
        assertEquals(100L, afterStream.totalInputTokens)
        assertEquals(300L, afterStream.totalOutputTokens)
    }

    @Test
    fun persistedJsonRoundTripsUsageAndSettings() {
        val clock = 3_000_000L
        val source = ApiUsageTracker(nowMs = { clock })
        source.setEnforceRateLimits(false)
        source.setAutoRefresh(true, intervalSec = 2)
        source.updateProviderConfig(
            ProviderType.GROQ,
            ProviderRateLimitConfig(rpmLimit = 45, tpmLimit = 25_000, monthlyBudgetUsd = 12.0)
        )
        source.recordUsage(ProviderType.GEMINI, "gemini-2.5-flash", 1000, 500, isExact = true, latencyMs = 310)
        val json = source.exportPersistedJson()

        val restored = ApiUsageTracker(nowMs = { clock })
        restored.loadPersistedState(json)
        val snap = restored.snapshot(clock)
        assertFalse(snap.enforceRateLimits)
        assertTrue(snap.autoRefreshEnabled)
        assertEquals(2, snap.refreshIntervalSec)

        val groqSnap = snap.providers.first { it.provider == ProviderType.GROQ }
        assertEquals(45, groqSnap.rpmLimit)
        assertEquals(25_000, groqSnap.tpmLimit)
        assertEquals(12.0, groqSnap.monthlyBudgetUsd, 0.001)

        val geminiSnap = snap.providers.first { it.provider == ProviderType.GEMINI }
        assertEquals(1, geminiSnap.totalRequests)
        assertEquals(1500L, geminiSnap.totalTokens)
        assertTrue(geminiSnap.estimatedCostUsd > 0.0)
    }

    @Test
    fun searchCatalogIndexesApiUsageAndCostMonitor() {
        assertTrue(SettingsSearchCatalog.filter("cost").any { it.subPage == SettingsSubPage.API_USAGE })
        assertTrue(SettingsSearchCatalog.filter("rpm").any { it.subPage == SettingsSubPage.API_USAGE })
        assertTrue(SettingsSearchCatalog.filter("auto refresh").any { it.subPage == SettingsSubPage.API_USAGE })
        assertTrue(SettingsSearchCatalog.filter("budget").any { it.subPage == SettingsSubPage.API_USAGE })
    }
}
