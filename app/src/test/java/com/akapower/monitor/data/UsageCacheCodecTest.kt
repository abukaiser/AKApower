package com.akapower.monitor.data

import org.junit.Test

/**
 * org.json is an Android framework class (stubbed in plain JVM unit tests), so the
 * JSON round-trip is covered by the on-device checklist instead. This test only
 * guards the empty-state defaults the widget relies on.
 */
class UsageCacheCodecTest {
    @Test
    fun `empty state has no snapshots and unknown permission`() {
        val s = CacheState()
        assert(s.snapshots.isEmpty())
        assert(s.usageAccessGranted == null)
        assert(s.refreshRequestedAt == 0L)
    }
}
