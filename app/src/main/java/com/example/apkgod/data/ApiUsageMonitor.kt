package com.example.apkgod.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import kotlin.math.ceil
import kotlin.math.max

/**
 * Providers monitored by the real-time API rate limiter and cost estimator.
 */
val MONITORED_USAGE_PROVIDERS: List<ProviderType> = listOf(
    ProviderType.GEMINI,
    ProviderType.GROQ,
    ProviderType.OPENROUTER
)

data class ModelPricingRate(
    val inputUsdPerMillion: Double,
    val outputUsdPerMillion: Double,
    val isFreeTier: Boolean = false
)

data class ProviderRateLimitConfig(
    val rpmLimit: Int,
    val tpmLimit: Int,
    val monthlyBudgetUsd: Double = 5.0
)

data class TokenUsageEvent(
    val providerId: String,
    val model: String,
    val inputTokens: Int,
    val outputTokens: Int,
    val timestampMs: Long,
    val isExact: Boolean = false,
    val latencyMs: Long = 0L,
    val isRateLimited: Boolean = false
) {
    val totalTokens: Int get() = (inputTokens.coerceAtLeast(0) + outputTokens.coerceAtLeast(0))
}

data class PersistedApiUsageState(
    val events: List<TokenUsageEvent> = emptyList(),
    val cumulativeInputByProvider: Map<String, Long> = emptyMap(),
    val cumulativeOutputByProvider: Map<String, Long> = emptyMap(),
    val cumulativeRequestsByProvider: Map<String, Int> = emptyMap(),
    val cumulativeCostByProvider: Map<String, Double> = emptyMap(),
    val cumulativeRateLimitHitsByProvider: Map<String, Int> = emptyMap(),
    val lastModelByProvider: Map<String, String> = emptyMap(),
    val lastLatencyByProvider: Map<String, Long> = emptyMap(),
    val configsByProvider: Map<String, ProviderRateLimitConfig> = emptyMap(),
    val enforceRateLimits: Boolean = true,
    val autoRefreshEnabled: Boolean = true,
    val refreshIntervalSec: Int = 1
)

internal object ApiUsageStateCodec {
    fun encode(state: PersistedApiUsageState): String = buildJsonObject {
        putJsonArray("events") {
            state.events.forEach { ev ->
                addJsonObject {
                    put("providerId", ev.providerId)
                    put("model", ev.model)
                    put("inputTokens", ev.inputTokens)
                    put("outputTokens", ev.outputTokens)
                    put("timestampMs", ev.timestampMs)
                    put("isExact", ev.isExact)
                    put("latencyMs", ev.latencyMs)
                    put("isRateLimited", ev.isRateLimited)
                }
            }
        }
        putJsonObject("cumulativeInputByProvider") {
            state.cumulativeInputByProvider.forEach { (k, v) -> put(k, v) }
        }
        putJsonObject("cumulativeOutputByProvider") {
            state.cumulativeOutputByProvider.forEach { (k, v) -> put(k, v) }
        }
        putJsonObject("cumulativeRequestsByProvider") {
            state.cumulativeRequestsByProvider.forEach { (k, v) -> put(k, v) }
        }
        putJsonObject("cumulativeCostByProvider") {
            state.cumulativeCostByProvider.forEach { (k, v) -> put(k, v) }
        }
        putJsonObject("cumulativeRateLimitHitsByProvider") {
            state.cumulativeRateLimitHitsByProvider.forEach { (k, v) -> put(k, v) }
        }
        putJsonObject("lastModelByProvider") {
            state.lastModelByProvider.forEach { (k, v) -> put(k, v) }
        }
        putJsonObject("lastLatencyByProvider") {
            state.lastLatencyByProvider.forEach { (k, v) -> put(k, v) }
        }
        putJsonObject("configsByProvider") {
            state.configsByProvider.forEach { (k, cfg) ->
                putJsonObject(k) {
                    put("rpmLimit", cfg.rpmLimit)
                    put("tpmLimit", cfg.tpmLimit)
                    put("monthlyBudgetUsd", cfg.monthlyBudgetUsd)
                }
            }
        }
        put("enforceRateLimits", state.enforceRateLimits)
        put("autoRefreshEnabled", state.autoRefreshEnabled)
        put("refreshIntervalSec", state.refreshIntervalSec)
    }.toString()

    fun decode(rawJson: String?): PersistedApiUsageState? {
        if (rawJson.isNullOrBlank()) return null
        val root = runCatching { AppJson.parseToJsonElement(rawJson) as? JsonObject }.getOrNull()
            ?: return null

        val events = (root["events"] as? JsonArray).orEmpty().mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val providerId = (obj["providerId"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
            TokenUsageEvent(
                providerId = providerId,
                model = (obj["model"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                inputTokens = (obj["inputTokens"] as? JsonPrimitive)?.intOrNull ?: 0,
                outputTokens = (obj["outputTokens"] as? JsonPrimitive)?.intOrNull ?: 0,
                timestampMs = (obj["timestampMs"] as? JsonPrimitive)?.longOrNull ?: 0L,
                isExact = (obj["isExact"] as? JsonPrimitive)?.booleanOrNull ?: false,
                latencyMs = (obj["latencyMs"] as? JsonPrimitive)?.longOrNull ?: 0L,
                isRateLimited = (obj["isRateLimited"] as? JsonPrimitive)?.booleanOrNull ?: false
            )
        }

        fun JsonObject.longMap(key: String): Map<String, Long> =
            (this[key] as? JsonObject)?.mapNotNull { (k, v) ->
                (v as? JsonPrimitive)?.longOrNull?.let { k to it }
            }?.toMap().orEmpty()

        fun JsonObject.intMap(key: String): Map<String, Int> =
            (this[key] as? JsonObject)?.mapNotNull { (k, v) ->
                (v as? JsonPrimitive)?.intOrNull?.let { k to it }
            }?.toMap().orEmpty()

        fun JsonObject.doubleMap(key: String): Map<String, Double> =
            (this[key] as? JsonObject)?.mapNotNull { (k, v) ->
                (v as? JsonPrimitive)?.doubleOrNull?.let { k to it }
            }?.toMap().orEmpty()

        fun JsonObject.stringMap(key: String): Map<String, String> =
            (this[key] as? JsonObject)?.mapNotNull { (k, v) ->
                (v as? JsonPrimitive)?.contentOrNull?.let { k to it }
            }?.toMap().orEmpty()

        val configs = (root["configsByProvider"] as? JsonObject)?.mapNotNull { (k, v) ->
            val obj = v as? JsonObject ?: return@mapNotNull null
            val rpm = (obj["rpmLimit"] as? JsonPrimitive)?.intOrNull ?: return@mapNotNull null
            val tpm = (obj["tpmLimit"] as? JsonPrimitive)?.intOrNull ?: return@mapNotNull null
            val budget = (obj["monthlyBudgetUsd"] as? JsonPrimitive)?.doubleOrNull ?: 5.0
            k to ProviderRateLimitConfig(rpmLimit = rpm, tpmLimit = tpm, monthlyBudgetUsd = budget)
        }?.toMap().orEmpty()

        return PersistedApiUsageState(
            events = events,
            cumulativeInputByProvider = root.longMap("cumulativeInputByProvider"),
            cumulativeOutputByProvider = root.longMap("cumulativeOutputByProvider"),
            cumulativeRequestsByProvider = root.intMap("cumulativeRequestsByProvider"),
            cumulativeCostByProvider = root.doubleMap("cumulativeCostByProvider"),
            cumulativeRateLimitHitsByProvider = root.intMap("cumulativeRateLimitHitsByProvider"),
            lastModelByProvider = root.stringMap("lastModelByProvider"),
            lastLatencyByProvider = root.longMap("lastLatencyByProvider"),
            configsByProvider = configs,
            enforceRateLimits = (root["enforceRateLimits"] as? JsonPrimitive)?.booleanOrNull ?: true,
            autoRefreshEnabled = (root["autoRefreshEnabled"] as? JsonPrimitive)?.booleanOrNull ?: true,
            refreshIntervalSec = (root["refreshIntervalSec"] as? JsonPrimitive)?.intOrNull ?: 1
        )
    }
}

data class RateLimitDecision(
    val allowed: Boolean,
    val reason: String? = null,
    val retryAfterSeconds: Int = 0
)

data class ProviderUsageSnapshot(
    val provider: ProviderType,
    val requestsLastMinute: Int,
    val tokensLastMinute: Int,
    val tokensPerSecond: Double,
    val requestsLastHour: Int,
    val requestsToday: Int,
    val totalRequests: Int,
    val totalInputTokens: Long,
    val totalOutputTokens: Long,
    val estimatedCostUsd: Double,
    val projectedMonthlyCostUsd: Double,
    val rateLimitHits: Int,
    val lastLatencyMs: Long,
    val rpmLimit: Int,
    val tpmLimit: Int,
    val monthlyBudgetUsd: Double,
    val cooldownRemainingSec: Int,
    val isThrottled: Boolean,
    val lastModel: String,
    val lastUpdatedMs: Long,
    val recentFiveSecondBuckets: List<Int>,
    val pricingRate: ModelPricingRate
) {
    val totalTokens: Long get() = totalInputTokens + totalOutputTokens
    val rpmUtilization: Float
        get() = if (rpmLimit > 0) (requestsLastMinute.toFloat() / rpmLimit.toFloat()).coerceAtLeast(0f) else 0f
    val tpmUtilization: Float
        get() = if (tpmLimit > 0) (tokensLastMinute.toFloat() / tpmLimit.toFloat()).coerceAtLeast(0f) else 0f
    val budgetUtilization: Float
        get() = if (monthlyBudgetUsd > 0.0) (estimatedCostUsd / monthlyBudgetUsd).toFloat().coerceAtLeast(0f) else 0f
    val isNearLimit: Boolean
        get() = !isThrottled && (rpmUtilization >= 0.75f || tpmUtilization >= 0.75f || budgetUtilization >= 0.8f)
}

data class ApiUsageOverviewSnapshot(
    val providers: List<ProviderUsageSnapshot>,
    val totalRequests: Int,
    val totalInputTokens: Long,
    val totalOutputTokens: Long,
    val totalEstimatedCostUsd: Double,
    val totalProjectedMonthlyCostUsd: Double,
    val liveRequestsPerMin: Int,
    val liveTokensPerMin: Int,
    val liveTokensPerSec: Double,
    val totalRateLimitHits: Int,
    val enforceRateLimits: Boolean,
    val autoRefreshEnabled: Boolean,
    val refreshIntervalSec: Int,
    val sampledAtMs: Long
) {
    val totalTokens: Long get() = totalInputTokens + totalOutputTokens
}

data class CostEstimateResult(
    val provider: ProviderType,
    val model: String,
    val pricingRate: ModelPricingRate,
    val perRequestUsd: Double,
    val dailyUsd: Double,
    val monthlyUsd: Double
)

object ApiPricingCatalog {

    fun defaultConfigFor(provider: ProviderType): ProviderRateLimitConfig = when (provider) {
        ProviderType.GEMINI -> ProviderRateLimitConfig(rpmLimit = 15, tpmLimit = 250_000, monthlyBudgetUsd = 5.0)
        ProviderType.GROQ -> ProviderRateLimitConfig(rpmLimit = 30, tpmLimit = 12_000, monthlyBudgetUsd = 5.0)
        ProviderType.OPENROUTER -> ProviderRateLimitConfig(rpmLimit = 20, tpmLimit = 40_000, monthlyBudgetUsd = 5.0)
        else -> ProviderRateLimitConfig(rpmLimit = 30, tpmLimit = 60_000, monthlyBudgetUsd = 5.0)
    }

    /**
     * Reference USD per-1M token pricing used for local cost estimation.
     * `:free` OpenRouter models are priced at $0.00.
     */
    fun pricingFor(provider: ProviderType, model: String): ModelPricingRate {
        val m = model.trim().removePrefix("models/").lowercase()
        return when (provider) {
            ProviderType.GEMINI -> when {
                m.contains("2.5-pro") || m.contains("pro-2.5") ->
                    ModelPricingRate(inputUsdPerMillion = 1.25, outputUsdPerMillion = 10.00)
                m.contains("1.5-pro") ->
                    ModelPricingRate(inputUsdPerMillion = 1.25, outputUsdPerMillion = 5.00)
                m.contains("2.5-flash-lite") || m.contains("flash-lite") ->
                    ModelPricingRate(inputUsdPerMillion = 0.075, outputUsdPerMillion = 0.30)
                m.contains("2.5-flash") ->
                    ModelPricingRate(inputUsdPerMillion = 0.15, outputUsdPerMillion = 0.60)
                m.contains("2.0-flash") || m.contains("hydrogen") ->
                    ModelPricingRate(inputUsdPerMillion = 0.10, outputUsdPerMillion = 0.40)
                m.contains("1.5-flash") ->
                    ModelPricingRate(inputUsdPerMillion = 0.075, outputUsdPerMillion = 0.30)
                m.contains("pro") ->
                    ModelPricingRate(inputUsdPerMillion = 1.25, outputUsdPerMillion = 5.00)
                else ->
                    ModelPricingRate(inputUsdPerMillion = 0.15, outputUsdPerMillion = 0.60)
            }
            ProviderType.GROQ -> when {
                m.contains("70b") ->
                    ModelPricingRate(inputUsdPerMillion = 0.59, outputUsdPerMillion = 0.79)
                m.contains("8b") || m.contains("instant") ->
                    ModelPricingRate(inputUsdPerMillion = 0.05, outputUsdPerMillion = 0.08)
                m.contains("mixtral") ->
                    ModelPricingRate(inputUsdPerMillion = 0.24, outputUsdPerMillion = 0.24)
                m.contains("gemma") ->
                    ModelPricingRate(inputUsdPerMillion = 0.20, outputUsdPerMillion = 0.20)
                m.contains("deepseek") || m.contains("qwen") ->
                    ModelPricingRate(inputUsdPerMillion = 0.29, outputUsdPerMillion = 0.59)
                else ->
                    ModelPricingRate(inputUsdPerMillion = 0.25, outputUsdPerMillion = 0.50)
            }
            ProviderType.OPENROUTER -> when {
                m.endsWith(":free") || m.contains(":free") ->
                    ModelPricingRate(inputUsdPerMillion = 0.0, outputUsdPerMillion = 0.0, isFreeTier = true)
                m.contains("claude") && m.contains("sonnet") ->
                    ModelPricingRate(inputUsdPerMillion = 3.00, outputUsdPerMillion = 15.00)
                m.contains("gpt-4o-mini") ->
                    ModelPricingRate(inputUsdPerMillion = 0.15, outputUsdPerMillion = 0.60)
                m.contains("gpt-4o") ->
                    ModelPricingRate(inputUsdPerMillion = 2.50, outputUsdPerMillion = 10.00)
                m.contains("deepseek") ->
                    ModelPricingRate(inputUsdPerMillion = 0.27, outputUsdPerMillion = 1.10)
                m.contains("qwen") ->
                    ModelPricingRate(inputUsdPerMillion = 0.15, outputUsdPerMillion = 0.40)
                m.contains("llama") ->
                    ModelPricingRate(inputUsdPerMillion = 0.18, outputUsdPerMillion = 0.18)
                else ->
                    ModelPricingRate(inputUsdPerMillion = 0.20, outputUsdPerMillion = 0.60)
            }
            else -> ModelPricingRate(0.0, 0.0, isFreeTier = true)
        }
    }

    fun estimateTokens(text: String): Int {
        if (text.isBlank()) return 0
        return ceil(text.length / 4.0).toInt().coerceAtLeast(1)
    }

    fun calculateCostUsd(
        provider: ProviderType,
        model: String,
        inputTokens: Int,
        outputTokens: Int
    ): Double {
        val rate = pricingFor(provider, model)
        if (rate.isFreeTier) return 0.0
        val inCost = (inputTokens.coerceAtLeast(0).toDouble() / 1_000_000.0) * rate.inputUsdPerMillion
        val outCost = (outputTokens.coerceAtLeast(0).toDouble() / 1_000_000.0) * rate.outputUsdPerMillion
        return inCost + outCost
    }

    fun estimateWorkloadCost(
        provider: ProviderType,
        model: String,
        inputTokensPerRequest: Int,
        outputTokensPerRequest: Int,
        requestsPerDay: Int
    ): CostEstimateResult {
        val rate = pricingFor(provider, model)
        val perReq = calculateCostUsd(provider, model, inputTokensPerRequest, outputTokensPerRequest)
        val daily = perReq * requestsPerDay.coerceAtLeast(0)
        return CostEstimateResult(
            provider = provider,
            model = model,
            pricingRate = rate,
            perRequestUsd = perReq,
            dailyUsd = daily,
            monthlyUsd = daily * 30.0
        )
    }

    fun formatUsd(amount: Double): String {
        return when {
            amount <= 0.0 -> "$0.00"
            amount < 0.0001 -> String.format("%.6f", amount).let { "$$it" }
            amount < 0.01 -> String.format("%.4f", amount).let { "$$it" }
            amount < 100.0 -> String.format("%.3f", amount).let { "$$it" }
            else -> String.format("%.2f", amount).let { "$$it" }
        }
    }

    fun formatCompactTokens(tokens: Long): String {
        val safe = tokens.coerceAtLeast(0L)
        return when {
            safe >= 1_000_000L -> String.format("%.2fM", safe / 1_000_000.0)
            safe >= 10_000L -> String.format("%.1fK", safe / 1_000.0)
            safe >= 1_000L -> String.format("%.2fK", safe / 1_000.0)
            else -> safe.toString()
        }
    }

    fun formatRatePerSecond(tps: Double): String =
        if (tps <= 0.05) "0.0" else String.format("%.1f", tps)
}

/**
 * Thread-safe sliding-window rate limiter, real-time token tracker, and cost estimator.
 * Instances can be created directly in unit tests with deterministic clocks.
 */
class ApiUsageTracker(
    private val nowMs: () -> Long = { System.currentTimeMillis() },
    private val onStateChanged: ((PersistedApiUsageState) -> Unit)? = null
) {
    private val lock = Any()

    private val recentEvents = ArrayDeque<TokenUsageEvent>()
    private val activeStreamOutput = mutableMapOf<String, Pair<ProviderType, Int>>() // streamId -> (provider, outputTokens)
    private val activeStreamTimestamps = mutableMapOf<String, Pair<Long, String>>() // streamId -> (timestampMs, model)
    private val cooldownUntilMs = mutableMapOf<ProviderType, Long>()

    private val cumulativeInput = mutableMapOf<ProviderType, Long>()
    private val cumulativeOutput = mutableMapOf<ProviderType, Long>()
    private val cumulativeRequests = mutableMapOf<ProviderType, Int>()
    private val cumulativeCost = mutableMapOf<ProviderType, Double>()
    private val cumulativeRateLimitHits = mutableMapOf<ProviderType, Int>()
    private val lastModel = mutableMapOf<ProviderType, String>()
    private val lastLatencyMs = mutableMapOf<ProviderType, Long>()
    private val lastUpdatedMs = mutableMapOf<ProviderType, Long>()
    private val configs = mutableMapOf<ProviderType, ProviderRateLimitConfig>().apply {
        MONITORED_USAGE_PROVIDERS.forEach { put(it, ApiPricingCatalog.defaultConfigFor(it)) }
    }

    private var enforceRateLimits: Boolean = true
    private var autoRefreshEnabled: Boolean = true
    private var refreshIntervalSec: Int = 1

    private val _revision = MutableStateFlow(0L)
    val revision: StateFlow<Long> = _revision.asStateFlow()

    fun loadPersistedState(rawJson: String?) {
        val parsed = ApiUsageStateCodec.decode(rawJson) ?: return
        synchronized(lock) {
            recentEvents.clear()
            val cutoff = nowMs() - WINDOW_24H_MS
            parsed.events
                .filter { it.timestampMs >= cutoff }
                .takeLast(MAX_RECENT_EVENTS)
                .forEach { recentEvents.addLast(it) }

            MONITORED_USAGE_PROVIDERS.forEach { p ->
                cumulativeInput[p] = parsed.cumulativeInputByProvider[p.id] ?: 0L
                cumulativeOutput[p] = parsed.cumulativeOutputByProvider[p.id] ?: 0L
                cumulativeRequests[p] = parsed.cumulativeRequestsByProvider[p.id] ?: 0
                cumulativeCost[p] = parsed.cumulativeCostByProvider[p.id] ?: 0.0
                cumulativeRateLimitHits[p] = parsed.cumulativeRateLimitHitsByProvider[p.id] ?: 0
                parsed.lastModelByProvider[p.id]?.takeIf { it.isNotBlank() }?.let { lastModel[p] = it }
                parsed.lastLatencyByProvider[p.id]?.let { lastLatencyMs[p] = it }
                parsed.configsByProvider[p.id]?.let { cfg ->
                    configs[p] = cfg.copy(
                        rpmLimit = cfg.rpmLimit.coerceIn(1, 500),
                        tpmLimit = cfg.tpmLimit.coerceIn(1_000, 2_000_000),
                        monthlyBudgetUsd = cfg.monthlyBudgetUsd.coerceIn(0.5, 500.0)
                    )
                }
            }
            enforceRateLimits = parsed.enforceRateLimits
            autoRefreshEnabled = parsed.autoRefreshEnabled
            refreshIntervalSec = parsed.refreshIntervalSec.coerceIn(1, 10)
        }
        notifyChanged(persist = false)
    }

    fun exportPersistedJson(): String = synchronized(lock) {
        ApiUsageStateCodec.encode(buildPersistedStateLocked())
    }

    fun checkRateLimit(provider: ProviderType, estimatedInputTokens: Int = 0): RateLimitDecision {
        if (provider !in MONITORED_USAGE_PROVIDERS) {
            return RateLimitDecision(allowed = true)
        }
        val now = nowMs()
        synchronized(lock) {
            pruneOldEventsLocked(now)
            if (!enforceRateLimits) {
                return RateLimitDecision(allowed = true)
            }
            val cooldownEnd = cooldownUntilMs[provider] ?: 0L
            if (cooldownEnd > now) {
                val waitSec = ceil((cooldownEnd - now) / 1000.0).toInt().coerceAtLeast(1)
                return RateLimitDecision(
                    allowed = false,
                    reason = "${provider.displayName} is in cooldown after a rate limit (${waitSec}s left).",
                    retryAfterSeconds = waitSec
                )
            }
            val config = configs[provider] ?: ApiPricingCatalog.defaultConfigFor(provider)
            val minuteStart = now - WINDOW_1M_MS
            val minuteEvents = recentEvents.filter { it.providerId == provider.id && it.timestampMs >= minuteStart && !it.isRateLimited }
            val rpm = minuteEvents.size
            if (rpm >= config.rpmLimit) {
                val oldestTs = minuteEvents.minOfOrNull { it.timestampMs } ?: now
                val waitSec = ceil(((oldestTs + WINDOW_1M_MS) - now) / 1000.0).toInt().coerceAtLeast(1)
                return RateLimitDecision(
                    allowed = false,
                    reason = "${provider.displayName} RPM limit reached ($rpm/${config.rpmLimit}). Wait ${waitSec}s or raise limit in Settings.",
                    retryAfterSeconds = waitSec
                )
            }
            val tpm = minuteEvents.sumOf { it.totalTokens } + activeStreamTokensLocked(provider)
            val projected = tpm + estimatedInputTokens.coerceAtLeast(0)
            if (tpm >= config.tpmLimit || (estimatedInputTokens > 0 && projected > config.tpmLimit && tpm > 0)) {
                val oldestTs = minuteEvents.minOfOrNull { it.timestampMs } ?: now
                val waitSec = ceil(((oldestTs + WINDOW_1M_MS) - now) / 1000.0).toInt().coerceAtLeast(1)
                return RateLimitDecision(
                    allowed = false,
                    reason = "${provider.displayName} TPM limit reached ($tpm/${config.tpmLimit}). Wait ${waitSec}s or raise limit in Settings.",
                    retryAfterSeconds = waitSec
                )
            }
            return RateLimitDecision(allowed = true)
        }
    }

    fun startStreamSession(provider: ProviderType, model: String): String {
        val id = "${provider.id}_${nowMs()}_${System.nanoTime()}"
        if (provider in MONITORED_USAGE_PROVIDERS) {
            synchronized(lock) {
                activeStreamOutput[id] = provider to 0
                activeStreamTimestamps[id] = nowMs() to model
                lastModel[provider] = model
                lastUpdatedMs[provider] = nowMs()
            }
            notifyChanged(persist = false)
        }
        return id
    }

    fun updateStreamProgress(streamId: String, estimatedOutputTokens: Int) {
        synchronized(lock) {
            val existing = activeStreamOutput[streamId] ?: return
            activeStreamOutput[streamId] = existing.first to estimatedOutputTokens.coerceAtLeast(0)
            lastUpdatedMs[existing.first] = nowMs()
        }
        notifyChanged(persist = false)
    }

    fun finishStreamSession(streamId: String) {
        val removed = synchronized(lock) {
            activeStreamTimestamps.remove(streamId)
            activeStreamOutput.remove(streamId) != null
        }
        if (removed) {
            notifyChanged(persist = false)
        }
    }

    fun recordUsage(
        provider: ProviderType,
        model: String,
        inputTokens: Int,
        outputTokens: Int,
        isExact: Boolean = false,
        latencyMs: Long = 0L,
        timestampMs: Long = nowMs()
    ) {
        if (provider !in MONITORED_USAGE_PROVIDERS) return
        val safeIn = inputTokens.coerceAtLeast(0)
        val safeOut = outputTokens.coerceAtLeast(0)
        val cleanModel = model.trim().removePrefix("models/").ifBlank { provider.defaultModel }
        val cost = ApiPricingCatalog.calculateCostUsd(provider, cleanModel, safeIn, safeOut)

        synchronized(lock) {
            pruneOldEventsLocked(timestampMs)
            recentEvents.addLast(
                TokenUsageEvent(
                    providerId = provider.id,
                    model = cleanModel,
                    inputTokens = safeIn,
                    outputTokens = safeOut,
                    timestampMs = timestampMs,
                    isExact = isExact,
                    latencyMs = latencyMs.coerceAtLeast(0L),
                    isRateLimited = false
                )
            )
            trimEventsLocked()
            cumulativeInput[provider] = (cumulativeInput[provider] ?: 0L) + safeIn
            cumulativeOutput[provider] = (cumulativeOutput[provider] ?: 0L) + safeOut
            cumulativeRequests[provider] = (cumulativeRequests[provider] ?: 0) + 1
            cumulativeCost[provider] = (cumulativeCost[provider] ?: 0.0) + cost
            lastModel[provider] = cleanModel
            if (latencyMs > 0L) {
                lastLatencyMs[provider] = latencyMs
            }
            lastUpdatedMs[provider] = timestampMs
        }
        notifyChanged(persist = true)
    }

    fun recordRateLimitHit(
        provider: ProviderType,
        model: String,
        retryAfterSeconds: Int = 30,
        timestampMs: Long = nowMs()
    ) {
        if (provider !in MONITORED_USAGE_PROVIDERS) return
        val safeCooldown = retryAfterSeconds.coerceIn(5, 300)
        val cleanModel = model.trim().removePrefix("models/").ifBlank { provider.defaultModel }
        synchronized(lock) {
            pruneOldEventsLocked(timestampMs)
            recentEvents.addLast(
                TokenUsageEvent(
                    providerId = provider.id,
                    model = cleanModel,
                    inputTokens = 0,
                    outputTokens = 0,
                    timestampMs = timestampMs,
                    isExact = true,
                    latencyMs = 0L,
                    isRateLimited = true
                )
            )
            trimEventsLocked()
            cumulativeRateLimitHits[provider] = (cumulativeRateLimitHits[provider] ?: 0) + 1
            cooldownUntilMs[provider] = max(cooldownUntilMs[provider] ?: 0L, timestampMs + safeCooldown * 1000L)
            lastModel[provider] = cleanModel
            lastUpdatedMs[provider] = timestampMs
        }
        notifyChanged(persist = true)
    }

    fun updateProviderConfig(provider: ProviderType, config: ProviderRateLimitConfig) {
        if (provider !in MONITORED_USAGE_PROVIDERS) return
        synchronized(lock) {
            configs[provider] = config.copy(
                rpmLimit = config.rpmLimit.coerceIn(1, 500),
                tpmLimit = config.tpmLimit.coerceIn(1_000, 2_000_000),
                monthlyBudgetUsd = config.monthlyBudgetUsd.coerceIn(0.5, 500.0)
            )
        }
        notifyChanged(persist = true)
    }

    fun resetProviderConfig(provider: ProviderType) {
        if (provider !in MONITORED_USAGE_PROVIDERS) return
        synchronized(lock) {
            configs[provider] = ApiPricingCatalog.defaultConfigFor(provider)
        }
        notifyChanged(persist = true)
    }

    fun setEnforceRateLimits(enabled: Boolean) {
        synchronized(lock) {
            enforceRateLimits = enabled
        }
        notifyChanged(persist = true)
    }

    fun setAutoRefresh(enabled: Boolean, intervalSec: Int = refreshIntervalSec) {
        synchronized(lock) {
            autoRefreshEnabled = enabled
            refreshIntervalSec = intervalSec.coerceIn(1, 10)
        }
        notifyChanged(persist = true)
    }

    fun forceRefreshTick() {
        _revision.value = _revision.value + 1L
    }

    fun clearUsageStats() {
        synchronized(lock) {
            recentEvents.clear()
            cooldownUntilMs.clear()
            MONITORED_USAGE_PROVIDERS.forEach { p ->
                cumulativeInput[p] = 0L
                cumulativeOutput[p] = 0L
                cumulativeRequests[p] = 0
                cumulativeCost[p] = 0.0
                cumulativeRateLimitHits[p] = 0
                lastLatencyMs[p] = 0L
                lastUpdatedMs[p] = nowMs()
            }
        }
        notifyChanged(persist = true)
    }

    fun snapshot(sampledAtMs: Long = nowMs()): ApiUsageOverviewSnapshot = synchronized(lock) {
        pruneOldEventsLocked(sampledAtMs)
        val minuteStart = sampledAtMs - WINDOW_1M_MS
        val tenSecStart = sampledAtMs - WINDOW_10S_MS
        val hourStart = sampledAtMs - WINDOW_1H_MS
        val dayStart = sampledAtMs - WINDOW_24H_MS

        val snapshots = MONITORED_USAGE_PROVIDERS.map { provider ->
            val providerEvents = recentEvents.filter { it.providerId == provider.id }
            val completedEvents = providerEvents.filter { !it.isRateLimited }
            val minuteEvents = completedEvents.filter { it.timestampMs >= minuteStart }
            val tenSecEvents = completedEvents.filter { it.timestampMs >= tenSecStart }
            val hourEvents = completedEvents.filter { it.timestampMs >= hourStart }
            val dayEvents = completedEvents.filter { it.timestampMs >= dayStart }

            val activeStreamToks = activeStreamTokensLocked(provider)
            val minuteTokens = minuteEvents.sumOf { it.totalTokens } + activeStreamToks
            val tenSecTokens = tenSecEvents.sumOf { it.totalTokens } + activeStreamToks
            val tps = tenSecTokens / 10.0

            val dayCost = dayEvents.sumOf {
                ApiPricingCatalog.calculateCostUsd(provider, it.model, it.inputTokens, it.outputTokens)
            }
            val projectedMonthly = dayCost * 30.0

            val config = configs[provider] ?: ApiPricingCatalog.defaultConfigFor(provider)
            val cooldownEnd = cooldownUntilMs[provider] ?: 0L
            val cooldownRemaining = if (cooldownEnd > sampledAtMs) {
                ceil((cooldownEnd - sampledAtMs) / 1000.0).toInt().coerceAtLeast(1)
            } else {
                0
            }
            val rpmCount = minuteEvents.size
            val isThrottled = cooldownRemaining > 0 || (enforceRateLimits && (rpmCount >= config.rpmLimit || minuteTokens >= config.tpmLimit))

            // Build 12 x 5-second rolling buckets (oldest -> newest) for live sparkline.
            val buckets = MutableList(SPARKLINE_BUCKETS) { 0 }
            minuteEvents.forEach { ev ->
                val ageMs = (sampledAtMs - ev.timestampMs).coerceIn(0L, WINDOW_1M_MS - 1L)
                val bucketFromEnd = (ageMs / BUCKET_5S_MS).toInt().coerceIn(0, SPARKLINE_BUCKETS - 1)
                val idx = (SPARKLINE_BUCKETS - 1) - bucketFromEnd
                buckets[idx] += ev.totalTokens
            }
            if (activeStreamToks > 0) {
                buckets[SPARKLINE_BUCKETS - 1] += activeStreamToks
            }

            val modelName = lastModel[provider]?.takeIf { it.isNotBlank() } ?: provider.defaultModel
            ProviderUsageSnapshot(
                provider = provider,
                requestsLastMinute = rpmCount,
                tokensLastMinute = minuteTokens,
                tokensPerSecond = tps,
                requestsLastHour = hourEvents.size,
                requestsToday = dayEvents.size,
                totalRequests = cumulativeRequests[provider] ?: 0,
                totalInputTokens = cumulativeInput[provider] ?: 0L,
                totalOutputTokens = (cumulativeOutput[provider] ?: 0L) + activeStreamToks.toLong(),
                estimatedCostUsd = cumulativeCost[provider] ?: 0.0,
                projectedMonthlyCostUsd = projectedMonthly,
                rateLimitHits = cumulativeRateLimitHits[provider] ?: 0,
                lastLatencyMs = lastLatencyMs[provider] ?: 0L,
                rpmLimit = config.rpmLimit,
                tpmLimit = config.tpmLimit,
                monthlyBudgetUsd = config.monthlyBudgetUsd,
                cooldownRemainingSec = cooldownRemaining,
                isThrottled = isThrottled,
                lastModel = modelName,
                lastUpdatedMs = lastUpdatedMs[provider] ?: 0L,
                recentFiveSecondBuckets = buckets,
                pricingRate = ApiPricingCatalog.pricingFor(provider, modelName)
            )
        }

        val totalReq = snapshots.sumOf { it.totalRequests }
        val totalIn = snapshots.sumOf { it.totalInputTokens }
        val totalOut = snapshots.sumOf { it.totalOutputTokens }
        val totalCost = snapshots.sumOf { it.estimatedCostUsd }
        val totalProjected = snapshots.sumOf { it.projectedMonthlyCostUsd }
        val liveRpm = snapshots.sumOf { it.requestsLastMinute }
        val liveTpm = snapshots.sumOf { it.tokensLastMinute }
        val liveTps = snapshots.sumOf { it.tokensPerSecond }
        val totalHits = snapshots.sumOf { it.rateLimitHits }

        ApiUsageOverviewSnapshot(
            providers = snapshots,
            totalRequests = totalReq,
            totalInputTokens = totalIn,
            totalOutputTokens = totalOut,
            totalEstimatedCostUsd = totalCost,
            totalProjectedMonthlyCostUsd = totalProjected,
            liveRequestsPerMin = liveRpm,
            liveTokensPerMin = liveTpm,
            liveTokensPerSec = liveTps,
            totalRateLimitHits = totalHits,
            enforceRateLimits = enforceRateLimits,
            autoRefreshEnabled = autoRefreshEnabled,
            refreshIntervalSec = refreshIntervalSec,
            sampledAtMs = sampledAtMs
        )
    }

    private fun activeStreamTokensLocked(provider: ProviderType): Int =
        activeStreamOutput.values
            .filter { it.first == provider }
            .sumOf { it.second }

    private fun pruneOldEventsLocked(now: Long) {
        val cutoff = now - WINDOW_24H_MS
        while (recentEvents.isNotEmpty() && recentEvents.first().timestampMs < cutoff) {
            recentEvents.removeFirst()
        }
    }

    private fun trimEventsLocked() {
        while (recentEvents.size > MAX_RECENT_EVENTS) {
            recentEvents.removeFirst()
        }
    }

    private fun buildPersistedStateLocked(): PersistedApiUsageState = PersistedApiUsageState(
        events = recentEvents.toList(),
        cumulativeInputByProvider = cumulativeInput.entries.associate { it.key.id to it.value },
        cumulativeOutputByProvider = cumulativeOutput.entries.associate { it.key.id to it.value },
        cumulativeRequestsByProvider = cumulativeRequests.entries.associate { it.key.id to it.value },
        cumulativeCostByProvider = cumulativeCost.entries.associate { it.key.id to it.value },
        cumulativeRateLimitHitsByProvider = cumulativeRateLimitHits.entries.associate { it.key.id to it.value },
        lastModelByProvider = lastModel.entries.associate { it.key.id to it.value },
        lastLatencyByProvider = lastLatencyMs.entries.associate { it.key.id to it.value },
        configsByProvider = configs.entries.associate { it.key.id to it.value },
        enforceRateLimits = enforceRateLimits,
        autoRefreshEnabled = autoRefreshEnabled,
        refreshIntervalSec = refreshIntervalSec
    )

    private fun notifyChanged(persist: Boolean) {
        _revision.value = _revision.value + 1L
        if (persist) {
            val snapshot = synchronized(lock) { buildPersistedStateLocked() }
            onStateChanged?.invoke(snapshot)
        }
    }

    companion object {
        const val WINDOW_1M_MS = 60_000L
        const val WINDOW_10S_MS = 10_000L
        const val WINDOW_1H_MS = 3_600_000L
        const val WINDOW_24H_MS = 86_400_000L
        const val BUCKET_5S_MS = 5_000L
        const val SPARKLINE_BUCKETS = 12
        private const val MAX_RECENT_EVENTS = 600
    }
}

/**
 * Global singleton tracker wired into GeminiProvider, OpenAiCompatibleProvider, and SettingsRepository.
 */
object ApiUsageRegistry {
    @Volatile
    private var persistCallback: ((String) -> Unit)? = null

    val tracker: ApiUsageTracker = ApiUsageTracker(
        onStateChanged = { state ->
            runCatching {
                persistCallback?.invoke(ApiUsageStateCodec.encode(state))
            }
        }
    )

    fun attachPersistence(
        initialJson: String?,
        onPersist: (String) -> Unit
    ) {
        persistCallback = null
        tracker.loadPersistedState(initialJson)
        persistCallback = onPersist
    }
}
