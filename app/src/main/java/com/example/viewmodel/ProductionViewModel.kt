package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ProductionRepository
import com.example.model.DailyTrendPoint
import com.example.model.DashboardRange
import com.example.model.GradeSummary
import com.example.model.PlantBreakdown
import com.example.model.ProductionEntry
import com.example.model.SizeTotal
import com.example.model.StockItem
import com.example.model.StockSort
import com.example.model.TileCatalog
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.UserRole
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class ProductionFilters(
    val selectedPlant: String? = null,
    val selectedSize: String? = null,
    val modelQuery: String = "",
    val selectedModelExact: String? = null,
    val selectedDate: String? = null,
    val dashboardRange: DashboardRange = DashboardRange.DAYS_14,
    val stockSort: StockSort = StockSort.TOTAL_SQM
)

data class DashboardMetrics(
    val overallSummary: GradeSummary,
    val entryCount: Int,
    val activeModelsCount: Int,
    val activeSizesCount: Int,
    val trendPoints: List<DailyTrendPoint>,
    val plantBreakdowns: List<PlantBreakdown>,
    val topSizes: List<SizeTotal>,
    val bestDay: DailyTrendPoint?
)

@OptIn(ExperimentalCoroutinesApi::class)
class ProductionViewModel(
    private val repository: ProductionRepository
) : ViewModel() {

    private val _filters = MutableStateFlow(ProductionFilters())
    val filters: StateFlow<ProductionFilters> = _filters.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events = _events.asSharedFlow()

    private val _profileReady = MutableStateFlow(false)
    private val _profileError = MutableStateFlow<String?>(null)
    val profileError: StateFlow<String?> = _profileError.asStateFlow()

    init {
        viewModelScope.launch {
            val result = repository.ensureCurrentUserProfile()
            result.fold(
                onSuccess = {
                    _profileError.value = null
                    _profileReady.value = true
                },
                onFailure = { err ->
                    _profileError.value = err.message ?: "Unable to verify user role."
                }
            )
        }
    }

    fun retryProfileSetup() {
        viewModelScope.launch {
            _profileError.value = null
            val result = repository.ensureCurrentUserProfile()
            result.fold(
                onSuccess = { _profileReady.value = true },
                onFailure = { err ->
                    _profileError.value = err.message ?: "Unable to verify user role."
                }
            )
        }
    }

    val currentUserProfile: StateFlow<UserProfile?> = _profileReady
        .flatMapLatest { ready ->
            if (!ready) flowOf(null)
            else repository.observeCurrentUserProfile()
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(null)
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val currentRole: StateFlow<UserRole> = currentUserProfile
        .map { it?.userRole ?: UserRole.OPERATOR }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserRole.OPERATOR)

    val teamProfiles: StateFlow<List<UserProfile>> = currentUserProfile
        .flatMapLatest { profile ->
            if (profile?.userRole != UserRole.ADMIN) {
                flowOf(emptyList())
            } else {
                repository.observeAllUserProfiles()
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        emit(emptyList())
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // Wait until profile document exists before attaching /productionEntries snapshot listener
    val entriesState: StateFlow<UiState<List<ProductionEntry>>> = combine(_profileReady, _profileError) { ready, err ->
        ready to err
    }.flatMapLatest { (ready, err) ->
        when {
            err != null -> flowOf<UiState<List<ProductionEntry>>>(UiState.Error(err))
            !ready -> flowOf<UiState<List<ProductionEntry>>>(UiState.Loading)
            else -> repository.observeEntries()
                .map<List<ProductionEntry>, UiState<List<ProductionEntry>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    emit(UiState.Error(rootError.message ?: "Unable to load production records."))
                }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading
    )

    private val allEntries: StateFlow<List<ProductionEntry>> = entriesState
        .map { state -> if (state is UiState.Success) state.data else emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val knownModels: StateFlow<List<String>> = allEntries
        .map { entries ->
            entries.map { it.model.trim() }
                .filter { it.isNotEmpty() }
                .distinctBy { it.lowercase(Locale.US) }
                .sortedBy { it.lowercase(Locale.US) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val knownSizes: StateFlow<List<String>> = allEntries
        .map { entries ->
            val presets = TileCatalog.PRESET_SIZES.map { it.label }
            val custom = entries.map { it.size.trim() }
                .filter { s -> s.isNotEmpty() && presets.none { it.equals(s, ignoreCase = true) } }
                .distinctBy { it.lowercase(Locale.US) }
                .sorted()
            presets + custom
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), TileCatalog.PRESET_SIZES.map { it.label })

    val filteredLogs: StateFlow<List<ProductionEntry>> = combine(allEntries, _filters) { entries, f ->
        entries.filter { e ->
            matchesCommonFilters(e, f) &&
                (f.selectedDate == null || e.date == f.selectedDate)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val stockItems: StateFlow<List<StockItem>> = combine(allEntries, _filters) { entries, f ->
        val filtered = entries.filter { matchesCommonFilters(it, f) }
        val grouped = filtered.groupBy { e ->
            "${e.plant}|${e.size.trim().lowercase(Locale.US)}|${e.model.trim().lowercase(Locale.US)}"
        }.map { (key, list) ->
            val first = list.first()
            StockItem(
                key = key,
                plant = first.plant,
                size = first.size,
                model = first.model,
                sqmPerBox = first.sqmPerBox,
                summary = GradeSummary.fromEntries(list),
                entryCount = list.size,
                lastDate = list.maxOf { it.date }
            )
        }
        when (f.stockSort) {
            StockSort.TOTAL_SQM -> grouped.sortedByDescending { it.summary.totalSqm }
            StockSort.A_GRADE_PCT -> grouped.sortedByDescending { it.summary.aPercent }
            StockSort.MODEL_NAME -> grouped.sortedBy { it.model.lowercase(Locale.US) }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val sizeTotals: StateFlow<List<SizeTotal>> = combine(allEntries, _filters) { entries, f ->
        entries.filter { e ->
            (f.selectedPlant == null || e.plant == f.selectedPlant) &&
                matchesModelFilter(e, f)
        }.groupBy { it.size.trim().lowercase(Locale.US) }
            .values
            .map { list ->
                val first = list.first()
                SizeTotal(
                    size = first.size,
                    sqmPerBox = first.sqmPerBox,
                    summary = GradeSummary.fromEntries(list),
                    modelCount = list.map { it.model.trim().lowercase(Locale.US) }.distinct().size
                )
            }
            .sortedByDescending { it.summary.totalSqm }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val dashboardMetrics: StateFlow<DashboardMetrics> = combine(allEntries, _filters) { entries, f ->
        val cutoffDate = f.dashboardRange.days?.let { daysAgo ->
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, -(daysAgo - 1))
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
        }
        val rangeEntries = entries.filter { e ->
            (cutoffDate == null || e.date >= cutoffDate) &&
                matchesModelFilter(e, f) &&
                (f.selectedSize == null || e.size.equals(f.selectedSize, ignoreCase = true))
        }
        val plantBreakdowns = TileCatalog.PLANTS.map { plant ->
            val plantList = rangeEntries.filter { it.plant == plant }
            PlantBreakdown(
                plant = plant,
                summary = GradeSummary.fromEntries(plantList),
                entryCount = plantList.size
            )
        }
        val scoped = if (f.selectedPlant != null) {
            rangeEntries.filter { it.plant == f.selectedPlant }
        } else {
            rangeEntries
        }
        val trendPoints = scoped.groupBy { it.date }
            .toSortedMap()
            .map { (date, list) ->
                DailyTrendPoint(date = date, summary = GradeSummary.fromEntries(list))
            }
        val topSizes = scoped.groupBy { it.size.trim().lowercase(Locale.US) }
            .values
            .map { list ->
                val first = list.first()
                SizeTotal(
                    size = first.size,
                    sqmPerBox = first.sqmPerBox,
                    summary = GradeSummary.fromEntries(list),
                    modelCount = list.map { it.model.trim().lowercase(Locale.US) }.distinct().size
                )
            }
            .sortedByDescending { it.summary.totalSqm }

        DashboardMetrics(
            overallSummary = GradeSummary.fromEntries(scoped),
            entryCount = scoped.size,
            activeModelsCount = scoped.map { it.model.trim().lowercase(Locale.US) }.distinct().size,
            activeSizesCount = scoped.map { it.size.trim().lowercase(Locale.US) }.distinct().size,
            trendPoints = trendPoints,
            plantBreakdowns = plantBreakdowns,
            topSizes = topSizes,
            bestDay = trendPoints.maxByOrNull { it.summary.totalSqm }
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        DashboardMetrics(
            overallSummary = GradeSummary(),
            entryCount = 0,
            activeModelsCount = 0,
            activeSizesCount = 0,
            trendPoints = emptyList(),
            plantBreakdowns = TileCatalog.PLANTS.map { PlantBreakdown(it, GradeSummary(), 0) },
            topSizes = emptyList(),
            bestDay = null
        )
    )

    private fun matchesCommonFilters(e: ProductionEntry, f: ProductionFilters): Boolean {
        if (f.selectedPlant != null && e.plant != f.selectedPlant) return false
        if (f.selectedSize != null && !e.size.equals(f.selectedSize, ignoreCase = true)) return false
        if (!matchesModelFilter(e, f)) return false
        return true
    }

    private fun matchesModelFilter(e: ProductionEntry, f: ProductionFilters): Boolean {
        if (f.selectedModelExact != null && !e.model.equals(f.selectedModelExact, ignoreCase = true)) {
            return false
        }
        val q = f.modelQuery.trim()
        if (q.isNotEmpty()) {
            val matches = e.model.contains(q, ignoreCase = true) ||
                e.size.contains(q, ignoreCase = true) ||
                e.plant.contains(q, ignoreCase = true)
            if (!matches) return false
        }
        return true
    }

    fun selectPlant(plant: String?) {
        _filters.update { it.copy(selectedPlant = if (it.selectedPlant == plant) null else plant) }
    }

    fun selectSize(size: String?) {
        _filters.update { it.copy(selectedSize = if (it.selectedSize == size) null else size) }
    }

    fun updateModelQuery(query: String) {
        _filters.update { it.copy(modelQuery = query) }
    }

    fun selectModelExact(model: String?) {
        _filters.update { it.copy(selectedModelExact = if (it.selectedModelExact == model) null else model) }
    }

    fun selectDateFilter(date: String?) {
        _filters.update { it.copy(selectedDate = date) }
    }

    fun selectDashboardRange(range: DashboardRange) {
        _filters.update { it.copy(dashboardRange = range) }
    }

    fun selectStockSort(sort: StockSort) {
        _filters.update { it.copy(stockSort = sort) }
    }

    fun clearAllFilters() {
        _filters.update {
            ProductionFilters(
                dashboardRange = it.dashboardRange,
                stockSort = it.stockSort
            )
        }
    }

    fun saveEntry(
        existingId: String?,
        date: String,
        plant: String,
        size: String,
        sqmPerBox: Double,
        model: String,
        aGradeBoxes: Long,
        bGradeBoxes: Long,
        rejectionBoxes: Long,
        notes: String,
        onSaved: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (!currentRole.value.canEnterData) {
            onError("Only Operators and Admins can create or edit production entries.")
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val result = if (existingId.isNullOrBlank()) {
                repository.addEntry(date, plant, size, sqmPerBox, model, aGradeBoxes, bGradeBoxes, rejectionBoxes, notes)
            } else {
                repository.updateEntry(existingId, date, plant, size, sqmPerBox, model, aGradeBoxes, bGradeBoxes, rejectionBoxes, notes)
            }
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    _events.tryEmit(if (existingId.isNullOrBlank()) "Production entry saved." else "Production entry updated.")
                    onSaved()
                },
                onFailure = { err ->
                    onError(err.message ?: "Failed to save production entry.")
                }
            )
        }
    }

    fun deleteEntry(entry: ProductionEntry) {
        if (!currentRole.value.canEnterData) {
            _events.tryEmit("Only Operators and Admins can delete production entries.")
            return
        }
        viewModelScope.launch {
            val result = repository.deleteEntry(entry.id)
            result.fold(
                onSuccess = { _events.tryEmit("Entry deleted.") },
                onFailure = { err -> _events.tryEmit(err.message ?: "Failed to delete entry.") }
            )
        }
    }

    fun updateMemberRole(targetUid: String, newRole: UserRole) {
        if (!currentRole.value.canManageRoles) {
            _events.tryEmit("Only Admins can modify user roles.")
            return
        }
        viewModelScope.launch {
            val result = repository.updateUserRole(targetUid, newRole)
            result.fold(
                onSuccess = { _events.tryEmit("Role updated to ${newRole.displayName}.") },
                onFailure = { err -> _events.tryEmit(err.message ?: "Failed to update role.") }
            )
        }
    }

    fun notifyMessage(message: String) {
        _events.tryEmit(message)
    }
}
