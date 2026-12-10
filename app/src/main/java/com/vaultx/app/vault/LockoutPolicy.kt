package com.vaultx.app.vault

/** After [FREE_ATTEMPTS] wrong tries, waits grow: 30s, 1m, 2m … capped at 1 hour. */
object LockoutPolicy {
    const val FREE_ATTEMPTS = 5
    private const val BASE_MS = 30_000L
    private const val MAX_MS = 60 * 60_000L

    fun lockoutMillis(consecutiveFailures: Int): Long {
        if (consecutiveFailures < FREE_ATTEMPTS) return 0
        val step = (consecutiveFailures - FREE_ATTEMPTS).coerceAtMost(20)
        return (BASE_MS shl step).coerceAtMost(MAX_MS)
    }

    fun attemptsLeft(consecutiveFailures: Int): Int = (FREE_ATTEMPTS - consecutiveFailures).coerceAtLeast(0)
}
