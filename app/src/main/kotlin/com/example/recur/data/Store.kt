package com.example.recur.data

import android.util.AtomicFile
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileNotFoundException

/**
 * Holds all app data in memory and mirrors it to one JSON file.
 * Updates apply to memory at once (UI stays instant); disk writes run in order on one IO thread.
 */
class Store(private val file: File, private val scope: CoroutineScope) {
    companion object {
        const val FILE_NAME = "recur.json"
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

        /** Reads the file, or null if there is none. A damaged file is kept aside, never thrown away. */
        fun read(file: File): AppData? = try {
            json.decodeFromString(AppData.serializer(), String(AtomicFile(file).readFully(), Charsets.UTF_8))
        } catch (e: FileNotFoundException) {
            null
        } catch (e: Exception) {
            Log.e("Store", "Unreadable data file, keeping a copy", e)
            runCatching { file.copyTo(File(file.path + ".corrupt-" + System.currentTimeMillis())) }
            null
        }
    }

    private val atomic = AtomicFile(file)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val io = Dispatchers.IO.limitedParallelism(1)

    private val _data = MutableStateFlow(AppData())
    val data: StateFlow<AppData> = _data.asStateFlow()

    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    init {
        scope.launch(io) {
            _data.value = read(file) ?: AppData(settings = Settings(mainCurrency = Money.defaultMainCurrency()))
            _loaded.value = true
        }
    }

    fun update(transform: (AppData) -> AppData) {
        val before = _data.value
        val after = transform(before)
        if (after == before) return
        _data.value = after
        scope.launch(io) { write(after) }
    }

    /** Waits until all queued writes are on disk. */
    suspend fun flush() = withContext(io) {}

    private fun write(data: AppData) {
        val out = atomic.startWrite()
        try {
            out.write(json.encodeToString(AppData.serializer(), data).toByteArray(Charsets.UTF_8))
            atomic.finishWrite(out)
        } catch (e: Exception) {
            atomic.failWrite(out)
            Log.e("Store", "Write failed", e)
        }
    }
}
