package com.nexus.attendance.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nexus.attendance.data.repository.NexusRepositoryImpl
import com.nexus.attendance.domain.logic.AttendanceCalculator
import com.nexus.attendance.domain.logic.SalaryCalculator
import com.nexus.attendance.domain.model.AppPreferences
import com.nexus.attendance.domain.model.AttendanceRecord
import com.nexus.attendance.domain.model.AttendanceRules
import com.nexus.attendance.domain.model.AttendanceStatus
import com.nexus.attendance.domain.model.LeaveRequest
import com.nexus.attendance.domain.model.MonthlyReport
import com.nexus.attendance.domain.model.SalaryBreakdown
import com.nexus.attendance.domain.model.SalaryRules
import com.nexus.attendance.domain.model.SalaryTransaction
import com.nexus.attendance.domain.model.TransactionType
import com.nexus.attendance.domain.model.UserProfile
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

data class DashboardUiState(
    val isLoading: Boolean = true,
    val profile: UserProfile = UserProfile(),
    val todayRecord: AttendanceRecord? = null,
    val rules: AttendanceRules = AttendanceRules(),
    val salaryRules: SalaryRules = SalaryRules(),
    val salaryBreakdown: SalaryBreakdown? = null,
    val monthlyReport: MonthlyReport? = null,
    val recentRecords: List<AttendanceRecord> = emptyList(),
    val isDemoMode: Boolean = false
)

class DashboardViewModel(
    private val repository: NexusRepositoryImpl
) : ViewModel() {

    val uiState: StateFlow<DashboardUiState> = combine(
        repository.profileFlow,
        repository.observeTodayAttendance(LocalDate.now()),
        repository.allAttendanceFlow,
        repository.allLeavesFlow,
        repository.rulesFlow,
        repository.salaryRulesFlow,
        repository.allTransactionsFlow,
        repository.preferencesFlow
    ) { values ->
        val profile = values[0] as UserProfile
        val todayRecord = values[1] as AttendanceRecord?
        @Suppress("UNCHECKED_CAST")
        val allRecords = values[2] as List<AttendanceRecord>
        @Suppress("UNCHECKED_CAST")
        val allLeaves = values[3] as List<LeaveRequest>
        val rules = values[4] as AttendanceRules
        val salaryRules = values[5] as SalaryRules
        @Suppress("UNCHECKED_CAST")
        val transactions = values[6] as List<SalaryTransaction>
        val prefs = values[7] as AppPreferences

        val currentMonth = YearMonth.now()
        val today = LocalDate.now()
        val report = AttendanceCalculator.buildMonthlyReport(
            yearMonth = currentMonth,
            records = allRecords,
            leaves = allLeaves,
            rules = rules,
            today = today
        )
        val salary = SalaryCalculator.calculateMonthlySalary(
            yearMonth = currentMonth,
            records = allRecords,
            attendanceRules = rules,
            salaryRules = salaryRules,
            transactions = transactions,
            today = today
        )

        DashboardUiState(
            isLoading = false,
            profile = profile,
            todayRecord = todayRecord,
            rules = rules,
            salaryRules = salaryRules,
            salaryBreakdown = salary,
            monthlyReport = report,
            recentRecords = allRecords.take(5),
            isDemoMode = prefs.demoModeEnabled
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState()
    )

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

    fun addTransaction(type: TransactionType, amount: Double, note: String) {
        viewModelScope.launch {
            repository.addSalaryTransaction(type, amount, note)
        }
    }

    fun updateSalaryRules(salaryRules: SalaryRules) {
        viewModelScope.launch {
            repository.updateSalaryRules(salaryRules)
        }
    }

    companion object {
        fun factory(repository: NexusRepositoryImpl): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    DashboardViewModel(repository) as T
            }
    }
}
