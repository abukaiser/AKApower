package com.akapower.monitor.ui

import android.app.Application
import android.content.Context
import android.widget.Toast
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.akapower.monitor.R
import com.akapower.monitor.battery.BatteryReader
import com.akapower.monitor.data.BatterySnapshot
import com.akapower.monitor.data.CacheState
import com.akapower.monitor.data.NetworkUsageQuery
import com.akapower.monitor.data.SortBy
import com.akapower.monitor.data.UsageAccess
import com.akapower.monitor.data.UsageAccessMissingException
import com.akapower.monitor.data.UsageCache
import com.akapower.monitor.data.UsageRange
import com.akapower.monitor.widget.UsageWidget
import com.akapower.monitor.work.RefreshScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UiState(
    val range: UsageRange = UsageRange.TODAY,
    val sort: SortBy = SortBy.TOTAL,
    val loading: Set<UsageRange> = emptySet(),
    val selectedUid: Int? = null,
    val onboardingDone: Boolean = false,
    /** User went to Usage Access settings and came back without turning it on. */
    val returnedWithoutAccess: Boolean = false,
)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("ui", Context.MODE_PRIVATE)
    private val cache = UsageCache.get(app)
    val data: StateFlow<CacheState> = cache.state

    private val _ui = MutableStateFlow(UiState(onboardingDone = prefs.getBoolean(KEY_ONBOARDED, false)))
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    private var awaitingSettings = false

    init {
        viewModelScope.launch { cache.ensureLoaded() }
    }

    /** Called on every ON_RESUME: re-check permission (it may have been granted or revoked). */
    fun onResume() = viewModelScope.launch {
        val ctx = getApplication<Application>()
        cache.ensureLoaded()
        val before = cache.state.value.usageAccessGranted
        val granted = UsageAccess.isGranted(ctx)
        cache.setUsageAccess(granted)
        if (before != granted) UsageWidget.refreshAll(ctx) // swap setup button <-> data on the widget

        if (granted) {
            if (awaitingSettings) finishOnboarding()
            awaitingSettings = false
            _ui.update { it.copy(returnedWithoutAccess = false) }
            refresh(_ui.value.range, maxAgeMillis = 60_000)
            if (_ui.value.range != UsageRange.TODAY) refresh(UsageRange.TODAY, maxAgeMillis = 60_000)
        } else if (awaitingSettings) {
            awaitingSettings = false
            _ui.update { it.copy(returnedWithoutAccess = true) }
        }
    }

    fun openUsageAccessSettings(context: Context) {
        awaitingSettings = true
        when (UsageAccess.openSettings(context)) {
            UsageAccess.Opened.GENERAL_SETTINGS, UsageAccess.Opened.NOTHING ->
                Toast.makeText(context, R.string.usage_access_fallback_hint, Toast.LENGTH_LONG).show()
            else -> Unit
        }
    }

    fun finishOnboarding() {
        prefs.edit { putBoolean(KEY_ONBOARDED, true) }
        _ui.update { it.copy(onboardingDone = true) }
    }

    fun setRange(range: UsageRange) {
        _ui.update { it.copy(range = range) }
        refresh(range, maxAgeMillis = 60_000)
    }

    fun setSort(sort: SortBy) = _ui.update { it.copy(sort = sort) }

    fun select(uid: Int?) = _ui.update { it.copy(selectedUid = uid) }

    fun onBattery(b: BatterySnapshot) = viewModelScope.launch { cache.setBattery(b) }

    fun refreshCurrent() {
        refresh(_ui.value.range, maxAgeMillis = 0)
        if (_ui.value.range != UsageRange.TODAY) refresh(UsageRange.TODAY, maxAgeMillis = 0)
    }

    private fun refresh(range: UsageRange, maxAgeMillis: Long) {
        if (range in _ui.value.loading) return
        val existing = cache.state.value.snapshots[range]
        if (existing != null && System.currentTimeMillis() - existing.refreshedAt < maxAgeMillis) return
        _ui.update { it.copy(loading = it.loading + range) }
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            try {
                cache.saveSnapshot(NetworkUsageQuery.query(ctx, range)) // runs on Dispatchers.IO
            } catch (_: UsageAccessMissingException) {
                cache.setUsageAccess(false)
            } catch (e: Exception) {
                cache.recordFailure(range, e.message ?: e.javaClass.simpleName)
            } finally {
                _ui.update { it.copy(loading = it.loading - range) }
            }
            if (range == UsageRange.TODAY) {
                cache.setBattery(BatteryReader.read(ctx))
                UsageWidget.refreshAll(ctx)
                RefreshScheduler.reconcile(ctx)
            }
        }
    }

    private companion object {
        const val KEY_ONBOARDED = "onboarded"
    }
}
