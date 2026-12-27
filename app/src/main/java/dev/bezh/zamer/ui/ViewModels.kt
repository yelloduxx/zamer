package dev.bezh.zamer.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.bezh.zamer.AppContainer
import dev.bezh.zamer.ReadingTarget
import dev.bezh.zamer.ble.FoundDevice
import dev.bezh.zamer.ble.LinkState
import dev.bezh.zamer.ble.PairOutcome
import dev.bezh.zamer.data.HistoryEntry
import dev.bezh.zamer.data.Settings
import dev.bezh.zamer.domain.Background
import dev.bezh.zamer.domain.Draft
import dev.bezh.zamer.domain.MeasureMode
import dev.bezh.zamer.domain.Note
import dev.bezh.zamer.domain.Pt
import dev.bezh.zamer.domain.Reading
import dev.bezh.zamer.domain.Rect
import dev.bezh.zamer.domain.Segment
import dev.bezh.zamer.domain.SideRef
import dev.bezh.zamer.domain.Sketch
import dev.bezh.zamer.domain.SketchDoc
import dev.bezh.zamer.domain.Workspace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ViewModelFactory(private val container: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when (modelClass) {
        MeasureViewModel::class.java -> MeasureViewModel(container)
        PairingViewModel::class.java -> PairingViewModel(container)
        SketchViewModel::class.java -> SketchViewModel(container)
        else -> error("Unknown ViewModel $modelClass")
    } as T
}

data class MeasureUiState(
    val workspace: Workspace? = null,
    val heightGuideHidden: Boolean = false,
    val lastPut: LastPut? = null,
    val link: LinkState = LinkState.Searching,
    val settings: Settings = Settings(),
    val recent: List<Int> = emptyList(),
    val saved: Map<Long, HistoryEntry> = emptyMap(),
)

/** [id] is new for every put, so the readout can animate a repeated value. */
data class LastPut(val mm: Int, val id: Long)

class MeasureViewModel(private val c: AppContainer) : ViewModel() {
    private val lastPut = MutableStateFlow<LastPut?>(null)

    private val stored = combine(c.store.workspace, c.store.history, c.store.readings, c.store.heightGuideHidden) { ws, history, log, hidden ->
        val ids = ws.drafts.values.mapNotNullTo(HashSet()) { (it as? Draft.Complete)?.savedId }
        MeasureUiState(
            workspace = ws,
            heightGuideHidden = hidden,
            recent = log.recentValues(),
            saved = history.filter { it.id in ids }.associateBy { it.id },
        )
    }

    val ui: StateFlow<MeasureUiState> =
        combine(stored, lastPut, c.repository.state, c.store.settings) { st, last, link, settings ->
            st.copy(lastPut = last, link = link, settings = settings)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MeasureUiState())

    /** Readings from the rangefinder from the moment a collector starts; earlier ones are not replayed. */
    val deviceReadings: Flow<Reading> = c.readings(ReadingTarget.MEASURE)

    init {
        viewModelScope.launch { deviceReadings.collect { put(it.mm) } }
    }

    fun put(mm: Int) {
        val id = System.nanoTime()
        lastPut.value = LastPut(mm, id)
        viewModelScope.launch {
            var completed: HistoryEntry? = null
            c.store.updateWorkspace { ws ->
                val put = ws.put(mm, id)
                completed = put.completed?.let { HistoryEntry(id, System.currentTimeMillis(), it.mode, it.valuesMm) }
                put.workspace
            }
            completed?.let { c.store.addHistory(it) }
        }
    }

    fun rename(entryId: Long, title: String) {
        viewModelScope.launch { c.store.renameHistory(entryId, title) }
    }

    fun setMode(mode: MeasureMode) {
        lastPut.value = null
        edit { it.copy(mode = mode) }
    }

    fun hideHeightGuide() {
        viewModelScope.launch { c.store.hideHeightGuide() }
    }

    fun selectSlot(index: Int) = edit { it.select(index) }

    fun undo() = edit { it.undo() }

    fun reset() {
        lastPut.value = null
        edit { it.reset() }
    }

    private fun edit(transform: (Workspace) -> Workspace) {
        viewModelScope.launch { c.store.updateWorkspace(transform) }
    }
}

private fun List<Reading>.recentValues() = map { it.mm }.distinct().take(RECENT_CHIPS)

private const val RECENT_CHIPS = 10

enum class SketchTool { LINE, RECT, TEXT }

data class SketchUiState(
    val sketches: List<SketchDoc>? = null,
    val openId: Long? = null,
    /** Increments with every device reading that measured a side, so the UI can buzz. */
    val assignedCount: Int = 0,
    val link: LinkState = LinkState.Searching,
    val settings: Settings = Settings(),
    val recent: List<Int> = emptyList(),
) {
    val open: SketchDoc? get() = sketches?.firstOrNull { it.id == openId }
}

class SketchViewModel(private val c: AppContainer) : ViewModel() {
    private val assigned = MutableStateFlow(0)
    private val openId = MutableStateFlow<Long?>(null)

    val ui: StateFlow<SketchUiState> =
        combine(c.store.sketches, openId, assigned, c.repository.state, c.store.settings) { sketches, open, n, link, settings ->
            SketchUiState(sketches, open, n, link, settings)
        }.combine(c.store.readings) { ui, log -> ui.copy(recent = log.recentValues()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SketchUiState())

    init {
        viewModelScope.launch { c.readings(ReadingTarget.SKETCH).collect { put(it.mm, fromDevice = true) } }
    }

    fun open(id: Long?) {
        openId.value = id
    }

    fun newPlan(): Long {
        val now = System.currentTimeMillis()
        viewModelScope.launch { c.store.addSketch(SketchDoc(id = now, created = now)) }
        return now
    }

    fun newCameraShot(): Uri = c.photos.newCameraShot()

    fun newPhoto(uri: Uri, onCreated: (Long) -> Unit, onFailed: () -> Unit) {
        viewModelScope.launch {
            val photo = try {
                c.photos.import(uri)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                onFailed()
                return@launch
            }
            val now = System.currentTimeMillis()
            c.store.addSketch(SketchDoc(id = now, created = now, background = photo))
            onCreated(now)
        }
    }

    suspend fun photo(file: String, maxSide: Int): ImageBitmap? = c.photos.load(file, maxSide)?.asImageBitmap()

    suspend fun exportPhoto(file: String): Bitmap? = c.photos.load(file, software = true)

    fun rename(id: Long, title: String) {
        viewModelScope.launch { c.store.updateSketch(id) { it.renamed(title) } }
    }

    fun delete(id: Long) {
        viewModelScope.launch {
            val gone = c.store.deleteSketch(id)
            (gone?.background as? Background.Photo)?.let { c.photos.delete(it.file) }
        }
    }

    fun put(mm: Int, fromDevice: Boolean = false) {
        val id = openId.value ?: return
        viewModelScope.launch {
            var measured = false
            c.store.updateSketch(id) { doc ->
                measured = doc.sketch.target != null
                doc.put(mm)
            }
            if (measured && fromDevice) assigned.update { it + 1 }
        }
    }

    fun draw(tool: SketchTool, a: Pt, b: Pt) {
        val id = System.nanoTime()
        val shape = when (tool) {
            SketchTool.LINE -> Segment(id, a, b)
            SketchTool.RECT -> Rect(id, a, b)
            SketchTool.TEXT -> return
        }
        edit { it.add(shape) }
    }

    fun note(at: Pt, text: String) = edit { it.add(Note(System.nanoTime(), at, text.trim())) }

    fun write(id: Long, text: String) = edit { it.write(id, text) }

    fun erase(id: Long) = edit { it.delete(id) }

    fun select(ref: SideRef) = edit { it.select(ref) }

    fun move(id: Long, d: Pt) = edit { it.move(id, d) }

    fun deleteSelected() = edit { s -> s.target?.let { s.delete(it.shapeId) } ?: s }

    fun undo() = edit { it.undo() }

    fun clear() = edit { it.clear() }

    private fun edit(transform: (Sketch) -> Sketch) {
        val id = openId.value ?: return
        viewModelScope.launch { c.store.updateSketch(id) { it.copy(sketch = transform(it.sketch)) } }
    }
}

sealed interface PairPhase {
    data object Scanning : PairPhase
    data class Pairing(val device: FoundDevice) : PairPhase
    data class Failed(val message: String) : PairPhase
}

data class PairingUiState(
    val found: List<FoundDevice> = emptyList(),
    val phase: PairPhase = PairPhase.Scanning,
)

class PairingViewModel(private val c: AppContainer) : ViewModel() {
    private val _ui = MutableStateFlow(PairingUiState())
    val ui: StateFlow<PairingUiState> = _ui
    private var scanJob: Job? = null

    /** Needs Bluetooth permission and Bluetooth on. */
    fun startScan() {
        if (scanJob?.isActive == true) return
        _ui.update { PairingUiState() }
        scanJob = viewModelScope.launch {
            try {
                c.scanner.scan().collect { d ->
                    _ui.update { s ->
                        s.copy(found = (s.found.filterNot { it.address == d.address } + d).sortedByDescending { it.rssi })
                    }
                }
            } catch (e: Exception) {
                _ui.update { it.copy(phase = PairPhase.Failed(e.message ?: "Scan failed")) }
            }
        }
    }

    fun stopScan() {
        scanJob?.cancel()
        scanJob = null
    }

    fun pair(device: FoundDevice) {
        stopScan()
        _ui.update { it.copy(phase = PairPhase.Pairing(device)) }
        viewModelScope.launch {
            when (val outcome = c.repository.pair(device)) {
                PairOutcome.Success -> Unit // the stored device switches the app to the main screen
                is PairOutcome.Failure -> _ui.update { it.copy(phase = PairPhase.Failed(outcome.message)) }
            }
        }
    }

    fun retry() {
        stopScan()
        startScan()
    }

    override fun onCleared() = stopScan()
}
