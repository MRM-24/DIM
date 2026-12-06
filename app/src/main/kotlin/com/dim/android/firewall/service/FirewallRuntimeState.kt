package com.dim.android.firewall.service

import android.os.SystemClock
import com.dim.android.firewall.model.ActiveNetworkType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.atomic.AtomicLong

data class RuntimeSnapshot(
    val isRunning: Boolean = false,
    val tunnelActive: Boolean = false,
    val activeNetwork: ActiveNetworkType = ActiveNetworkType.NONE,
    val activeBlockedCount: Int = 0
)

object FirewallRuntimeState {
    internal const val TILE_TOKEN_BYTES = 32
    internal const val TILE_TOKEN_TTL_MS = 30_000L
    internal const val START_COALESCE_WINDOW_MS = 5_000L

    private data class PendingTileToken(
        val value: String,
        val expiresAtElapsedMs: Long
    )

    private val _snapshot = MutableStateFlow(RuntimeSnapshot())
    val snapshot: StateFlow<RuntimeSnapshot> = _snapshot.asStateFlow()

    private val startingUntilElapsedMs = AtomicLong(0L)
    private val secureRandom = SecureRandom()
    private val tokenLock = Any()
    private var pendingTileToken: PendingTileToken? = null

    internal var elapsedRealtimeMs: () -> Long = { SystemClock.elapsedRealtime() }

    fun isRunningOrStarting(): Boolean {
        if (_snapshot.value.isRunning) return true
        return elapsedRealtimeMs() < startingUntilElapsedMs.get()
    }

    fun tryBeginStart(): Boolean {
        val now = elapsedRealtimeMs()
        if (_snapshot.value.isRunning) return false
        while (true) {
            val currentUntil = startingUntilElapsedMs.get()
            if (now < currentUntil) return false
            if (startingUntilElapsedMs.compareAndSet(currentUntil, now + START_COALESCE_WINDOW_MS)) {
                return !_snapshot.value.isRunning
            }
        }
    }

    fun clearStarting() {
        startingUntilElapsedMs.set(0L)
    }

    fun markRunning(
        activeNetwork: ActiveNetworkType,
        blockedCount: Int,
        tunnelActive: Boolean
    ) {
        startingUntilElapsedMs.set(0L)
        _snapshot.value = RuntimeSnapshot(
            isRunning = true,
            tunnelActive = tunnelActive,
            activeNetwork = activeNetwork,
            activeBlockedCount = blockedCount
        )
    }

    fun update(
        isRunning: Boolean,
        activeNetwork: ActiveNetworkType,
        activeBlockedCount: Int,
        tunnelActive: Boolean = isRunning && activeBlockedCount > 0
    ) {
        if (isRunning) {
            startingUntilElapsedMs.set(0L)
        }
        _snapshot.value = RuntimeSnapshot(
            isRunning = isRunning,
            tunnelActive = tunnelActive,
            activeNetwork = activeNetwork,
            activeBlockedCount = activeBlockedCount
        )
    }

    fun markStopped(activeNetwork: ActiveNetworkType) {
        startingUntilElapsedMs.set(0L)
        _snapshot.value = RuntimeSnapshot(
            isRunning = false,
            tunnelActive = false,
            activeNetwork = activeNetwork,
            activeBlockedCount = 0
        )
    }

    fun issueTileEnableToken(): String {
        val bytes = ByteArray(TILE_TOKEN_BYTES)
        secureRandom.nextBytes(bytes)
        val encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        val expiresAt = elapsedRealtimeMs() + TILE_TOKEN_TTL_MS
        synchronized(tokenLock) {
            pendingTileToken = PendingTileToken(encoded, expiresAt)
        }
        return encoded
    }

    fun consumeTileEnableToken(candidate: String?): Boolean {
        if (candidate.isNullOrEmpty()) return false
        val now = elapsedRealtimeMs()
        synchronized(tokenLock) {
            val pending = pendingTileToken ?: return false
            if (now > pending.expiresAtElapsedMs) {
                pendingTileToken = null
                return false
            }
            val matches = MessageDigest.isEqual(
                pending.value.toByteArray(Charsets.UTF_8),
                candidate.toByteArray(Charsets.UTF_8)
            )
            if (matches) {
                pendingTileToken = null
            }
            return matches
        }
    }

    internal fun resetForTest() {
        startingUntilElapsedMs.set(0L)
        synchronized(tokenLock) {
            pendingTileToken = null
        }
        _snapshot.value = RuntimeSnapshot()
        elapsedRealtimeMs = { SystemClock.elapsedRealtime() }
    }
}
