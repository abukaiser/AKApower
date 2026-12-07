package com.akapower.monitor.data

import android.content.Context
import android.util.AtomicFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * On-phone cache (app-private file `files/usage_cache.json`). Lets the widget draw
 * immediately from the last good data. Nothing here ever leaves the device.
 */
class UsageCache private constructor(private val file: AtomicFile) {

    private val mutex = Mutex()
    private val _state = MutableStateFlow(CacheState())
    val state: StateFlow<CacheState> = _state.asStateFlow()
    @Volatile private var loaded = false

    suspend fun ensureLoaded() {
        if (loaded) return
        mutex.withLock {
            if (loaded) return
            val fromDisk = withContext(Dispatchers.IO) { readFile() }
            _state.update { current ->
                // Keep anything already set in memory this process (e.g. battery).
                fromDisk.copy(
                    battery = current.battery ?: fromDisk.battery,
                    usageAccessGranted = current.usageAccessGranted ?: fromDisk.usageAccessGranted,
                    refreshRequestedAt = current.refreshRequestedAt,
                )
            }
            loaded = true
        }
    }

    suspend fun saveSnapshot(snapshot: UsageSnapshot) = mutate {
        it.copy(
            snapshots = it.snapshots + (snapshot.range to snapshot),
            failures = it.failures - snapshot.range,
            usageAccessGranted = true,
        )
    }

    suspend fun recordFailure(range: UsageRange, message: String) = mutate {
        it.copy(failures = it.failures + (range to RefreshFailure(range, System.currentTimeMillis(), message)))
    }

    suspend fun setUsageAccess(granted: Boolean) {
        if (state.value.usageAccessGranted == granted && loaded) return
        mutate { it.copy(usageAccessGranted = granted) }
    }

    suspend fun setBattery(battery: BatterySnapshot) = mutate { it.copy(battery = battery) }

    fun markRefreshRequested() = _state.update { it.copy(refreshRequestedAt = System.currentTimeMillis()) }

    fun clearRefreshRequested() = _state.update { it.copy(refreshRequestedAt = 0L) }

    private suspend fun mutate(block: (CacheState) -> CacheState) {
        ensureLoaded()
        mutex.withLock {
            val next = block(_state.value)
            _state.value = next
            withContext(Dispatchers.IO) { writeFile(next) }
        }
    }

    // ---------- JSON (org.json is part of Android; no extra dependency) ----------

    private fun readFile(): CacheState = try {
        if (!file.baseFile.exists()) CacheState() else decode(JSONObject(String(file.readFully())))
    } catch (_: Exception) {
        CacheState() // Corrupt or old-format cache: start fresh, the next refresh refills it.
    }

    private fun writeFile(s: CacheState) {
        val out = file.startWrite()
        try {
            out.write(encode(s).toString().toByteArray())
            file.finishWrite(out)
        } catch (e: Exception) {
            file.failWrite(out)
        }
    }

    companion object {
        private const val VERSION = 1

        @Volatile private var instance: UsageCache? = null

        /** Tests only: forget the in-memory singleton. */
        internal fun resetForTests() {
            instance = null
        }

        fun get(context: Context): UsageCache = instance ?: synchronized(this) {
            instance ?: UsageCache(AtomicFile(File(context.applicationContext.filesDir, "usage_cache.json")))
                .also { instance = it }
        }

        internal fun encode(s: CacheState): JSONObject = JSONObject().apply {
            put("v", VERSION)
            s.usageAccessGranted?.let { put("access", it) }
            put("snapshots", JSONArray().apply { s.snapshots.values.forEach { put(encodeSnapshot(it)) } })
            put("failures", JSONArray().apply {
                s.failures.values.forEach {
                    put(JSONObject().put("range", it.range.name).put("at", it.at).put("msg", it.message))
                }
            })
            s.battery?.let {
                put("battery", JSONObject().apply {
                    it.percent?.let { p -> put("pct", p) }
                    put("state", it.state.name)
                    it.source?.let { src -> put("src", src) }
                    put("at", it.at)
                })
            }
        }

        private fun encodeSnapshot(s: UsageSnapshot) = JSONObject().apply {
            put("range", s.range.name)
            put("start", s.startMillis)
            put("end", s.endMillis)
            put("at", s.refreshedAt)
            put("wifiOk", s.wifiAvailable)
            put("mobileOk", s.mobileAvailable)
            s.wifiError?.let { put("wifiErr", it) }
            s.mobileError?.let { put("mobileErr", it) }
            put("rows", JSONArray().apply {
                s.rows.forEach { r ->
                    put(JSONObject().apply {
                        put("uid", r.uid)
                        put("label", r.label)
                        put("pkgs", JSONArray(r.packages))
                        put("kind", r.kind.name)
                        put("wr", r.wifiRx); put("wt", r.wifiTx)
                        put("mr", r.mobileRx); put("mt", r.mobileTx)
                    })
                }
            })
        }

        internal fun decode(o: JSONObject): CacheState {
            if (o.optInt("v") != VERSION) return CacheState()
            val snaps = o.optJSONArray("snapshots")?.let { arr ->
                (0 until arr.length()).mapNotNull { i -> runCatching { decodeSnapshot(arr.getJSONObject(i)) }.getOrNull() }
            }.orEmpty().associateBy { it.range }
            val fails = o.optJSONArray("failures")?.let { arr ->
                (0 until arr.length()).mapNotNull { i ->
                    runCatching {
                        val f = arr.getJSONObject(i)
                        RefreshFailure(UsageRange.valueOf(f.getString("range")), f.getLong("at"), f.getString("msg"))
                    }.getOrNull()
                }
            }.orEmpty().associateBy { it.range }
            val battery = o.optJSONObject("battery")?.let {
                runCatching {
                    BatterySnapshot(
                        percent = if (it.has("pct")) it.getInt("pct") else null,
                        state = ChargeState.valueOf(it.getString("state")),
                        source = if (it.has("src")) it.getString("src") else null,
                        at = it.getLong("at"),
                    )
                }.getOrNull()
            }
            return CacheState(
                snapshots = snaps,
                failures = fails,
                usageAccessGranted = if (o.has("access")) o.getBoolean("access") else null,
                battery = battery,
            )
        }

        private fun decodeSnapshot(o: JSONObject): UsageSnapshot {
            val rows = o.getJSONArray("rows")
            return UsageSnapshot(
                range = UsageRange.valueOf(o.getString("range")),
                startMillis = o.getLong("start"),
                endMillis = o.getLong("end"),
                refreshedAt = o.getLong("at"),
                wifiAvailable = o.getBoolean("wifiOk"),
                mobileAvailable = o.getBoolean("mobileOk"),
                wifiError = if (o.has("wifiErr")) o.getString("wifiErr") else null,
                mobileError = if (o.has("mobileErr")) o.getString("mobileErr") else null,
                rows = (0 until rows.length()).map { i ->
                    val r = rows.getJSONObject(i)
                    val pk = r.getJSONArray("pkgs")
                    UidUsage(
                        uid = r.getInt("uid"),
                        label = r.getString("label"),
                        packages = (0 until pk.length()).map { pk.getString(it) },
                        kind = RowKind.valueOf(r.getString("kind")),
                        wifiRx = r.getLong("wr"), wifiTx = r.getLong("wt"),
                        mobileRx = r.getLong("mr"), mobileTx = r.getLong("mt"),
                    )
                },
            )
        }
    }
}
