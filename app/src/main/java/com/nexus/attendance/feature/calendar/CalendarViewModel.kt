package com.nexus.attendance.feature.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nexus.attendance.data.repository.NexusRepositoryImpl
import com.nexus.attendance.domain.logic.AttendanceCalculator
import com.nexus.attendance.domain.model.AttendanceRules
import com.nexus.attendance.domain.model.AttendanceStatus
import com.nexus.attendance.domain.model.CalendarDayCell
import com.nexus.attendance.domain.model.LeaveStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

data class CalendarUiState(
    val displayedMonth: YearMonth = YearMonth.now(),
    val selectedDate: LocalDate = LocalDate.now(),
    val rules: AttendanceRules = AttendanceRules(),
    val cells: List<CalendarDayCell> = emptyList(),
    val selectedCell: CalendarDayCell? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class CalendarViewModel(
    private val repository: NexusRepositoryImpl
) : ViewModel() {

    private val displayedMonthFlow = MutableStateFlow(YearMonth.now())
    private val selectedDateFlow = MutableStateFlow(LocalDate.now())
    private val feedbackFlow = MutableStateFlow<Pair<String?, String?>>(null to null)

    val uiState: StateFlow<CalendarUiState> = combine(
        displayedMonthFlow,
        selectedDateFlow,
        repository.allAttendanceFlow,
        repository.allLeavesFlow,
        repository.rulesFlow,
        feedbackFlow
    ) { values ->
        val month = values[0] as YearMonth
        val selectedDate = values[1] as LocalDate
        @Suppress("UNCHECKED_CAST")
        val records = values[2] as List<com.nexus.attendance.domain.model.AttendanceRecord>
        @Suppress("UNCHECKED_CAST")
        val leaves = values[3] as List<com.nexus.attendance.domain.model.LeaveRequest>
        val rules = values[4] as AttendanceRules
        @Suppress("UNCHECKED_CAST")
        val feedback = values[5] as Pair<String?, String?>

        val today = LocalDate.now()
        val recordMap = records.associateBy { it.date }
        val holidays = buildStandardHolidays(month.year)

        val firstOfMonth = month.atDay(1)
        val leadingBlanks = firstOfMonth.dayOfWeek.value % 7
        val daysInMonth = month.lengthOfMonth()
        val totalCells = ((leadingBlanks + daysInMonth + 6) / 7) * 7
        val startDate = firstOfMonth.minusDays(leadingBlanks.toLong())

        val cells = (0 until totalCells).map { offset ->
            val date = startDate.plusDays(offset.toLong())
            val inMonth = YearMonth.from(date) == month
            val rec = recordMap[date]
            val leave = leaves.firstOrNull {
                (it.status == LeaveStatus.APPROVED || it.status == LeaveStatus.PENDING) &&
                    !date.isBefore(it.startDate) &&
                    !date.isAfter(it.endDate)
            }
            val status = if (inMonth) {
                AttendanceCalculator.resolveDayStatus(
                    date = date,
                    record = rec,
                    leaves = leaves,
                    holidays = holidays,
                    rules = rules,
                    today = today
                )
            } else null

            CalendarDayCell(
                date = date,
                isCurrentMonth = inMonth,
                isToday = date == today,
                status = status,
                record = rec,
                leaveRequest = leave,
                holidayName = holidays[date]
            )
        }

        val selectedCell = cells.firstOrNull { it.date == selectedDate }
            ?: cells.firstOrNull { it.isCurrentMonth && it.isToday }
            ?: cells.firstOrNull { it.isCurrentMonth }

        CalendarUiState(
            displayedMonth = month,
            selectedDate = selectedDate,
            rules = rules,
            cells = cells,
            selectedCell = selectedCell,
            statusMessage = feedback.first,
            errorMessage = feedback.second
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CalendarUiState()
    )

    fun previousMonth() {
        displayedMonthFlow.update { it.minusMonths(1) }
        selectedDateFlow.value = displayedMonthFlow.value.atDay(1)
        feedbackFlow.value = null to null
    }

    fun nextMonth() {
        displayedMonthFlow.update { it.plusMonths(1) }
        selectedDateFlow.value = displayedMonthFlow.value.atDay(1)
        feedbackFlow.value = null to null
    }

    fun selectDate(date: LocalDate) {
        selectedDateFlow.value = date
        feedbackFlow.value = null to null
        val targetMonth = YearMonth.from(date)
        if (targetMonth != displayedMonthFlow.value) {
            displayedMonthFlow.value = targetMonth
        }
    }

    fun editDateRecord(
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
            ).onSuccess {
                feedbackFlow.value = "Duty record saved and marked as Edited." to null
            }.onFailure { err ->
                feedbackFlow.value = null to (err.message ?: "Unable to edit duty record.")
            }
        }
    }


    fun bulkFillRange(
        startDate: LocalDate,
        endDate: LocalDate,
        status: AttendanceStatus,
        siteName: String?,
        notes: String?,
        skipWeeklyOffs: Boolean,
        skipExisting: Boolean
    ) {
        viewModelScope.launch {
            repository.bulkFillAttendance(
                startDate = startDate,
                endDate = endDate,
                status = status,
                siteName = siteName,
                notes = notes,
                skipWeeklyOffs = skipWeeklyOffs,
                skipExisting = skipExisting
            ).onSuccess { count ->
                feedbackFlow.value = if (count > 0) {
                    "Bulk filled $count day(s) as ${status.label}."
                } else {
                    "No days updated — all dates in range were skipped."
                } to null
            }.onFailure { err ->
                feedbackFlow.value = null to (err.message ?: "Bulk fill failed.")
            }
        }
    }

    private fun buildStandardHolidays(year: Int): Map<LocalDate, String> = mapOf(
        LocalDate.of(year, 1, 1) to "New Year's Day",
        LocalDate.of(year, 1, 26) to "Republic Day",
        LocalDate.of(year, 5, 1) to "Labour Day",
        LocalDate.of(year, 8, 15) to "Independence Day",
        LocalDate.of(year, 10, 2) to "Gandhi Jayanti",
        LocalDate.of(year, 12, 25) to "Christmas Day"
    )

    companion object {
        fun factory(repository: NexusRepositoryImpl): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    CalendarViewModel(repository) as T
            }
    }
}
