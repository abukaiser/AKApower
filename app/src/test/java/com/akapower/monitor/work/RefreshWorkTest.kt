package com.akapower.monitor.work

import android.app.AppOpsManager
import android.content.Context
import android.os.Process
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import com.akapower.monitor.SampleData
import com.akapower.monitor.data.UsageCache
import com.akapower.monitor.data.UsageRange
import com.akapower.monitor.widget.UsageWidgetReceiver
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class RefreshWorkTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        UsageCache.resetForTests()
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context, Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
        )
    }

    private fun setAccess(mode: Int) = shadowOf(context.getSystemService(AppOpsManager::class.java))
        .setMode(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName, mode)

    private fun periodicState(): WorkInfo.State? =
        WorkManager.getInstance(context).getWorkInfosForUniqueWork("widget-periodic-refresh").get().firstOrNull()?.state

    @Test
    fun `first widget schedules periodic work, last widget removal cancels it`() {
        val receiver = UsageWidgetReceiver()
        receiver.onEnabled(context)
        // Active = waiting for its next slot, or (in the test driver) already running its first period.
        assertTrue(periodicState() in setOf(WorkInfo.State.ENQUEUED, WorkInfo.State.RUNNING))

        // Re-scheduling (onUpdate after reboot) keeps the same request.
        val id = WorkManager.getInstance(context).getWorkInfosForUniqueWork("widget-periodic-refresh").get().single().id
        RefreshScheduler.schedulePeriodic(context)
        assertEquals(id, WorkManager.getInstance(context).getWorkInfosForUniqueWork("widget-periodic-refresh").get().single().id)

        receiver.onDisabled(context)
        assertEquals(WorkInfo.State.CANCELLED, periodicState())
    }

    @Test
    fun `periodic interval is about 30 minutes`() {
        RefreshScheduler.schedulePeriodic(context)
        val info = WorkManager.getInstance(context).getWorkInfosForUniqueWork("widget-periodic-refresh").get().single()
        assertEquals(30 * 60_000L, info.periodicityInfo!!.repeatIntervalMillis)
    }

    @Test
    fun `worker records revoked permission and still succeeds`() = runBlocking {
        setAccess(AppOpsManager.MODE_IGNORED)
        val cache = UsageCache.get(context)
        val result = TestListenableWorkerBuilder<UsageRefreshWorker>(context).build().doWork()
        assertEquals(ListenableWorker.Result.success(), result)
        assertEquals(false, cache.state.value.usageAccessGranted)
        assertNotNull(cache.state.value.battery)
    }

    @Test
    fun `failed refresh keeps the previous data, records the failure and retries`() = runBlocking {
        setAccess(AppOpsManager.MODE_ALLOWED)
        val cache = UsageCache.get(context)
        val old = SampleData.snapshot()
        cache.saveSnapshot(old)
        // Robolectric has no real network statistics service, so the query fails like a broken refresh.
        val result = TestListenableWorkerBuilder<UsageRefreshWorker>(context).build().doWork()
        assertEquals(ListenableWorker.Result.retry(), result)
        assertEquals(old, cache.state.value.snapshots[UsageRange.TODAY])
        assertNotNull(cache.state.value.failures[UsageRange.TODAY])
        assertTrue(cache.state.value.usageAccessGranted == true)
        assertFalse(cache.state.value.refreshRequestedAt > 0)
    }
}
