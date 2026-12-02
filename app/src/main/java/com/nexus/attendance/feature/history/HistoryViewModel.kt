package com.nexus.attendance.feature.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nexus.attendance.core.util.DateTimeUtils
import com.nexus.attendance.data.repository.NexusRepositoryImpl
import com.nexus.attendance.domain.model.AttendanceRecord
import com.nexus.attendance.domain.model.AttendanceRules
import com.nexus.attendance.domain.model.AttendanceStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

data class HistoryUiState(
    val searchQuery: String = "",
    val selectedStatus: AttendanceStatus? = null,
    val selectedMonth: YearMonth? = null,
    val rules: AttendanceRules = AttendanceRules(),
    val records: List<AttendanceRecord> = emptyList(),
    val totalCount: Int = 0
)

class HistoryViewModel(
    private val repository: NexusRepositoryImpl
) : ViewModel() {

    private val queryFlow = MutableStateFlow("")
    private val statusFilterFlow = MutableStateFlow<AttendanceStatus?>(null)
    private val monthFilterFlow = MutableStateFlow<YearMonth?>(null)

    val uiState: StateFlow<HistoryUiState> = combine(
        repository.allAttendanceFlow,
        repository.rulesFlow,
        queryFlow,
        statusFilterFlow,
        monthFilterFlow
    ) { allRecords, rules, query, statusFilter, monthFilter ->
        val trimmed = query.trim().lowercase()
        val filtered = allRecords.filter { rec ->
            val matchesStatus = statusFilter == null || rec.status == statusFilter
            val matchesMonth = monthFilter == null || YearMonth.from(rec.date) == monthFilter
            val matchesQuery = trimmed.isEmpty() ||
                DateTimeUtils.formatDateDisplay(rec.date).lowercase().contains(trimmed) ||
                rec.status.label.lowercase().contains(trimmed) ||
                (rec.locationLabel?.lowercase()?.contains(trimmed) == true) ||
                (rec.notes?.lowercase()?.contains(trimmed) == true) ||
                (rec.editReason?.lowercase()?.contains(trimmed) == true) ||
                (rec.isEdited && "edited".contains(trimmed))
            matchesStatus && matchesMonth && matchesQuery
        }

        HistoryUiState(
            searchQuery = query,
            selectedStatus = statusFilter,
            selectedMonth = monthFilter,
            rules = rules,
            records = filtered,
            totalCount = allRecords.size
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HistoryUiState()
    )

    fun onSearchChange(query: String) {
        queryFlow.value = query
    }

    fun onStatusSelect(status: AttendanceStatus?) {
        statusFilterFlow.value = if (statusFilterFlow.value == status) null else status
    }

    fun onMonthSelect(month: YearMonth?) {
        monthFilterFlow.value = month
    }

    fun editRecord(
        date: LocalDate,
        checkInMillis: Long?,
        checkOutMillis: Long?,
        overrideStatus: AttendanceStatus?,
        notes: String?,
        siteName: String? = null,
        customDailyPay: Double? = null
    ) {
        viewModelScope.launch {
            repository.editAttendanceRecord(
                date = date,
                checkInMillis = checkInMillis,
                checkOutMillis = checkOutMillis,
                overrideStatus = overrideStatus,
                notes = notes,
                siteName = siteName,
                customDailyPay = customDailyPay
            )
        }
    }

    companion object {
        fun factory(repository: NexusRepositoryImpl): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    HistoryViewModel(repository) as T
            }
    }
}
