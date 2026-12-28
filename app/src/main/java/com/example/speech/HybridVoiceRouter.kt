package com.example.speech

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Pure-Kotlin Smart Network & Latency Router for the Hybrid Voice Engine.
 *
 * Handles seamless `Online -> Offline -> Online` switching during live recitation
 * WITHOUT stopping the session, resetting the cursor, or losing matched words.
 *
 * Hysteresis & stability rules:
 * - Immediately falls back to OFFLINE when network drops or >= 2 consecutive network errors occur.
 * - Smoothly falls back to OFFLINE when rolling latency EMA exceeds [highLatencyFallbackMs].
 * - Requires [recoveryGoodSamples] healthy online checks (or reconnection) below [lowLatencyRecoverMs]
 *   before switching back to ONLINE, preventing rapid route flapping while commuting.
 */
class HybridVoiceRouter(
    private val highLatencyFallbackMs: Long = 2400L,
    private val lowLatencyRecoverMs: Long = 1350L,
    private val maxConsecutiveFailures: Int = 2,
    private val recoveryGoodSamples: Int = 2,
    private val minSwitchCooldownMs: Long = 2500L
) {
    private val _engineState = MutableStateFlow<HybridEngineState>(HybridEngineState.Idle)
    val engineState: StateFlow<HybridEngineState> = _engineState.asStateFlow()

    private val _activeRoute = MutableStateFlow(ActiveEngineRoute.ONLINE)
    val activeRoute: StateFlow<ActiveEngineRoute> = _activeRoute.asStateFlow()

    private val _routePreference = MutableStateFlow(EngineRoutePreference.AUTO)
    val routePreference: StateFlow<EngineRoutePreference> = _routePreference.asStateFlow()

    private var emaLatencyMs: Long = 0L
    private var consecutiveFailures: Int = 0
    private var healthyOnlineSamples: Int = 0
    private var lastSwitchAtMs: Long = -10_000L
    private var lastScopeCount: Int = 0
    private var lastScopeLabel: String = ""
    private var hasDownloadedModelPack: Boolean = false
    private var isCustomCloudAsrConfigured: Boolean = false
    private var lastConfidencePercent: Int = 0
    private var sawDisconnect = false

    fun setRoutePreference(preference: EngineRoutePreference, isConnected: Boolean, nowMs: Long): ActiveEngineRoute? {
        _routePreference.value = preference
        return when (preference) {
            EngineRoutePreference.FORCE_OFFLINE -> switchTo(ActiveEngineRoute.OFFLINE, "تحويل يدوي إلى الأوفلاين", nowMs, bypassCooldown = true)
            EngineRoutePreference.FORCE_ONLINE -> {
                if (isConnected) {
                    switchTo(ActiveEngineRoute.ONLINE, "تحويل يدوي إلى الأونلاين", nowMs, bypassCooldown = true)
                } else {
                    switchTo(ActiveEngineRoute.OFFLINE, "لا يوجد اتصال — يعمل بالأوفلاين مؤقتاً", nowMs, bypassCooldown = true)
                }
            }
            EngineRoutePreference.AUTO -> {
                evaluateNetworkHealth(NetworkHealthSnapshot(isConnected, lastLatencyMs = emaLatencyMs, consecutiveFailures = consecutiveFailures), nowMs)
            }
        }
    }

    fun updateScopeMetadata(wordCount: Int, label: String, hasModelPack: Boolean, hasCustomAsr: Boolean) {
        lastScopeCount = wordCount
        lastScopeLabel = label
        hasDownloadedModelPack = hasModelPack
        isCustomCloudAsrConfigured = hasCustomAsr
        publishActiveState()
    }

    fun updateConfidence(confidence: Float) {
        lastConfidencePercent = (confidence.coerceIn(0f, 1f) * 100f).toInt()
        publishActiveState()
    }

    fun onSessionStarted(isConnected: Boolean, nowMs: Long): ActiveEngineRoute {
        val target = when (_routePreference.value) {
            EngineRoutePreference.FORCE_OFFLINE -> ActiveEngineRoute.OFFLINE
            EngineRoutePreference.FORCE_ONLINE -> if (isConnected) ActiveEngineRoute.ONLINE else ActiveEngineRoute.OFFLINE
            EngineRoutePreference.AUTO -> if (isConnected && consecutiveFailures < maxConsecutiveFailures) {
                ActiveEngineRoute.ONLINE
            } else {
                ActiveEngineRoute.OFFLINE
            }
        }
        _activeRoute.value = target
        lastSwitchAtMs = nowMs
        publishActiveState()
        return target
    }

    fun onSessionStopped() {
        _engineState.value = HybridEngineState.Idle
    }

    fun onLatencySample(latencyMs: Long, isConnected: Boolean, nowMs: Long): ActiveEngineRoute? {
        if (latencyMs <= 0L) return null
        emaLatencyMs = if (emaLatencyMs == 0L) latencyMs else ((emaLatencyMs * 3L) + latencyMs) / 4L
        consecutiveFailures = 0
        if (isConnected && emaLatencyMs <= lowLatencyRecoverMs) {
            healthyOnlineSamples++
        } else {
            healthyOnlineSamples = 0
        }
        return evaluateNetworkHealth(
            NetworkHealthSnapshot(
                isConnected = isConnected,
                lastLatencyMs = emaLatencyMs,
                consecutiveFailures = consecutiveFailures
            ),
            nowMs
        )
    }

    fun onNetworkFailure(isConnected: Boolean, nowMs: Long): ActiveEngineRoute? {
        consecutiveFailures++
        healthyOnlineSamples = 0
        return evaluateNetworkHealth(
            NetworkHealthSnapshot(
                isConnected = isConnected,
                lastLatencyMs = emaLatencyMs,
                consecutiveFailures = consecutiveFailures
            ),
            nowMs
        )
    }

    /**
     * Evaluates network conditions and returns the NEW route ONLY if a seamless switch should happen.
     */
    fun evaluateNetworkHealth(health: NetworkHealthSnapshot, nowMs: Long): ActiveEngineRoute? {
        if (_routePreference.value == EngineRoutePreference.FORCE_OFFLINE) {
            return switchTo(ActiveEngineRoute.OFFLINE, "وضع أوفلاين يدوي", nowMs)
        }
        if (_routePreference.value == EngineRoutePreference.FORCE_ONLINE && health.isConnected) {
            return switchTo(ActiveEngineRoute.ONLINE, "وضع أونلاين يدوي", nowMs)
        }

        if (!health.isConnected) {
            sawDisconnect = true
        } else if (sawDisconnect && health.lastLatencyMs == 0L) {
            // A network event (not a latency sample) reports the connection is back: old
            // latency/failure history must not pin the session offline
            sawDisconnect = false
            resetMetrics()
            if (_routePreference.value == EngineRoutePreference.AUTO) {
                return switchTo(ActiveEngineRoute.ONLINE, "عاد الاتصال — ترقية تلقائية للأونلاين", nowMs, bypassCooldown = true)
            }
        }

        val current = _activeRoute.value
        val shouldDropOffline = !health.isConnected ||
            health.consecutiveFailures >= maxConsecutiveFailures ||
            (health.lastLatencyMs > highLatencyFallbackMs)

        if (current == ActiveEngineRoute.ONLINE && shouldDropOffline) {
            val reason = when {
                !health.isConnected -> "انقطع الاتصال — متابعة تلقائية بالأوفلاين"
                health.consecutiveFailures >= maxConsecutiveFailures -> "تعذّر المسار الأونلاين — تحويل تلقائي للأوفلاين"
                else -> "الشبكة بطيئة (${health.lastLatencyMs}ms) — تحويل تلقائي للأوفلاين"
            }
            return switchTo(ActiveEngineRoute.OFFLINE, reason, nowMs, bypassCooldown = !health.isConnected)
        }

        if (current == ActiveEngineRoute.OFFLINE && health.isConnected && _routePreference.value == EngineRoutePreference.AUTO) {
            val canRecover = health.consecutiveFailures == 0 &&
                (emaLatencyMs == 0L || emaLatencyMs <= lowLatencyRecoverMs) &&
                healthyOnlineSamples >= recoveryGoodSamples
            if (canRecover || (emaLatencyMs == 0L && (nowMs - lastSwitchAtMs) >= minSwitchCooldownMs)) {
                return switchTo(ActiveEngineRoute.ONLINE, "عاد الاتصال الجيد — ترقية تلقائية للأونلاين", nowMs)
            }
        }
        return null
    }

    private fun switchTo(
        target: ActiveEngineRoute,
        reasonArabic: String,
        nowMs: Long,
        bypassCooldown: Boolean = false
    ): ActiveEngineRoute? {
        if (_activeRoute.value == target) {
            publishActiveState()
            return null
        }
        if (!bypassCooldown && (nowMs - lastSwitchAtMs) < minSwitchCooldownMs) {
            return null
        }
        _engineState.value = if (target == ActiveEngineRoute.OFFLINE) {
            HybridEngineState.SwitchingToOffline(reasonArabic)
        } else {
            HybridEngineState.SwitchingToOnline(reasonArabic)
        }
        _activeRoute.value = target
        lastSwitchAtMs = nowMs
        publishActiveState()
        return target
    }

    /** After a slow/failed spell with the network still up, try online again every [retryAfterMs]. */
    fun maybeRetryOnline(isConnected: Boolean, nowMs: Long, retryAfterMs: Long = 45_000L): ActiveEngineRoute? {
        if (_routePreference.value != EngineRoutePreference.AUTO || !isConnected ||
            _activeRoute.value != ActiveEngineRoute.OFFLINE || nowMs - lastSwitchAtMs < retryAfterMs
        ) return null
        resetMetrics()
        return switchTo(ActiveEngineRoute.ONLINE, "إعادة تجربة المسار الأونلاين", nowMs)
    }

    fun markDownloadingPack(labelArabic: String, progress: Float) {
        _engineState.value = HybridEngineState.DownloadingPack(labelArabic, progress.coerceIn(0f, 1f))
    }

    fun publishActiveState() {
        _engineState.value = when (_activeRoute.value) {
            ActiveEngineRoute.ONLINE -> HybridEngineState.OnlineActive(
                latencyMs = emaLatencyMs,
                isCustomQuranAsr = isCustomCloudAsrConfigured,
                confidencePercent = lastConfidencePercent
            )
            ActiveEngineRoute.OFFLINE -> HybridEngineState.OfflineActive(
                constrainedWordCount = lastScopeCount,
                constrainedScopeLabel = lastScopeLabel,
                hasDownloadedModelPack = hasDownloadedModelPack,
                confidencePercent = lastConfidencePercent
            )
        }
    }

    fun resetMetrics() {
        emaLatencyMs = 0L
        consecutiveFailures = 0
        healthyOnlineSamples = 0
    }
}
