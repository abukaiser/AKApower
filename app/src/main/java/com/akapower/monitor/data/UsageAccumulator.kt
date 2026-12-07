package com.akapower.monitor.data

/**
 * Sums Android NetworkStats buckets per UID.
 *
 * `NetworkStatsManager.querySummary()` returns one bucket per distinct
 * (uid, state, metered, roaming, defaultNetwork) combination for the whole range.
 * Those buckets are disjoint slices of the same traffic, so summing all buckets of a
 * UID gives that UID's total exactly once. We deliberately do NOT also use
 * querySummaryForDevice / queryDetailsForUid / tagged queries, which would overlap.
 */
class UsageAccumulator {
    enum class Net { WIFI, MOBILE }

    // index: 0 wifiRx, 1 wifiTx, 2 mobileRx, 3 mobileTx
    private val totals = LinkedHashMap<Int, LongArray>()

    fun add(uid: Int, net: Net, rxBytes: Long, txBytes: Long) {
        // Defensive: Android never reports negatives, but a corrupt bucket must not
        // subtract from someone else's total.
        val rx = rxBytes.coerceAtLeast(0)
        val tx = txBytes.coerceAtLeast(0)
        val arr = totals.getOrPut(uid) { LongArray(4) }
        val base = if (net == Net.WIFI) 0 else 2
        arr[base] += rx
        arr[base + 1] += tx
    }

    /** UIDs with any non-zero traffic. */
    fun uids(): List<Int> = totals.filterValues { v -> v.any { it > 0 } }.keys.toList()

    fun get(uid: Int): LongArray = totals[uid]?.copyOf() ?: LongArray(4)

    fun build(resolve: (Int) -> ResolvedUid): List<UidUsage> = uids().map { uid ->
        val v = totals.getValue(uid)
        val r = resolve(uid)
        UidUsage(
            uid = uid,
            label = r.label,
            packages = r.packages,
            kind = r.kind,
            wifiRx = v[0],
            wifiTx = v[1],
            mobileRx = v[2],
            mobileTx = v[3],
        )
    }
}

data class ResolvedUid(val label: String, val packages: List<String>, val kind: RowKind)
