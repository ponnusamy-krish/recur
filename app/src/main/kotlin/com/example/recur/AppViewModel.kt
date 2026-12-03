package com.example.recur

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.recur.data.AppData
import com.example.recur.data.CreditPool
import com.example.recur.data.Settings
import com.example.recur.data.Store
import com.example.recur.data.Subscription
import com.example.recur.data.sampleData
import com.example.recur.domain.UiState
import com.example.recur.domain.buildUiState
import com.example.recur.domain.rollover
import com.example.recur.domain.withRemaining
import com.example.recur.notify.ReminderWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import kotlin.random.Random

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val store = Store(File(app.filesDir, Store.FILE_NAME), viewModelScope)
    private val today = MutableStateFlow(LocalDate.now())

    /** Everything the screens show, derived off the main thread whenever data or the date changes. */
    val state: StateFlow<UiState> =
        combine(store.data, store.loaded, today) { data, loaded, day ->
            buildUiState(data, loaded, day, System.currentTimeMillis())
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.Eagerly, UiState())

    init {
        viewModelScope.launch {
            store.loaded.first { it }
            refillPools()
        }
    }

    /** Called when the app comes back to the foreground: the date may have changed. */
    fun refreshToday() {
        val now = LocalDate.now()
        if (now != today.value) today.value = now
        if (store.loaded.value) refillPools()
    }

    private fun refillPools() {
        val day = today.value
        val now = System.currentTimeMillis()
        store.update { d -> d.copy(pools = d.pools.map { it.rollover(day, now) }) }
    }

    fun newId(): Long = Random.nextLong(1, Long.MAX_VALUE)

    fun saveSubscription(sub: Subscription) {
        store.update { d -> d.copy(subscriptions = d.subscriptions.filterNot { it.id == sub.id } + sub) }
        ReminderWorker.checkSoon(getApplication())
    }

    fun deleteSubscription(id: Long): Subscription? {
        val removed = store.data.value.subscriptions.find { it.id == id } ?: return null
        store.update { d -> d.copy(subscriptions = d.subscriptions.filterNot { it.id == id }) }
        return removed
    }

    fun restoreSubscription(sub: Subscription) = saveSubscription(sub)

    fun setCancelled(id: Long, cancelled: Boolean) {
        val day = today.value.toEpochDay()
        store.update { d ->
            d.copy(subscriptions = d.subscriptions.map {
                if (it.id == id) it.copy(cancelledEpochDay = if (cancelled) day else null) else it
            })
        }
    }

    fun savePool(pool: CreditPool) {
        val now = System.currentTimeMillis()
        store.update { d ->
            val old = d.pools.find { it.id == pool.id }
            // Record a history point whenever the balance changes, so burn rate stays accurate.
            val withPoint = if (old?.remaining != pool.remaining) pool.withRemaining(pool.remaining, now) else pool
            d.copy(pools = d.pools.filterNot { it.id == pool.id } + withPoint)
        }
        ReminderWorker.checkSoon(getApplication())
    }

    fun setRemaining(id: Long, value: Double) {
        val now = System.currentTimeMillis()
        store.update { d -> d.copy(pools = d.pools.map { if (it.id == id) it.withRemaining(value, now) else it }) }
        ReminderWorker.checkSoon(getApplication())
    }

    fun deletePool(id: Long): CreditPool? {
        val removed = store.data.value.pools.find { it.id == id } ?: return null
        store.update { d -> d.copy(pools = d.pools.filterNot { it.id == id }) }
        return removed
    }

    fun restorePool(pool: CreditPool) = store.update { d -> d.copy(pools = d.pools.filterNot { it.id == pool.id } + pool) }

    fun updateSettings(transform: (Settings) -> Settings) = store.update { d -> d.copy(settings = transform(d.settings)) }

    fun loadSample() {
        store.update { d -> sampleData(today.value, System.currentTimeMillis(), d.settings) }
        ReminderWorker.checkSoon(getApplication())
    }

    fun clearAll() = store.update { d -> AppData(settings = d.settings) }
}
