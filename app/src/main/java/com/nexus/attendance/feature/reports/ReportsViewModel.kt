package com.nexus.attendance.feature.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nexus.attendance.core.util.ReportExporter
import com.nexus.attendance.data.repository.NexusRepositoryImpl
import com.nexus.attendance.domain.logic.AttendanceCalculator
import com.nexus.attendance.domain.logic.SalaryCalculator
import com.nexus.attendance.domain.model.AttendanceRecord
import com.nexus.attendance.domain.model.AttendanceRules
import com.nexus.attendance.domain.model.LeaveRequest
import com.nexus.attendance.domain.model.MonthlyReport
import com.nexus.attendance.domain.model.SalaryBreakdown
import com.nexus.attendance.domain.model.SalaryRules
import com.nexus.attendance.domain.model.SalaryTransaction
import com.nexus.attendance.domain.model.TransactionType
import com.nexus.attendance.domain.model.UserProfile
import com.nexus.attendance.domain.model.YearlyReport
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

enum class ReportPeriodMode { MONTHLY, YEARLY }

data class ReportsUiState(
    val mode: ReportPeriodMode = ReportPeriodMode.MONTHLY,
    val selectedMonth: YearMonth = YearMonth.now(),
    val selectedYear: Int = LocalDate.now().year,
    val monthlyReport: MonthlyReport? = null,
    val salaryBreakdown: SalaryBreakdown? = null,
    val monthTransactions: List<SalaryTransaction> = emptyList(),
    val yearlyReport: YearlyReport? = null,
    val exportMessage: String? = null,
    val exportError: String? = null
)

class ReportsViewModel(
    private val repository: NexusRepositoryImpl,
    private val reportExporter: ReportExporter
) : ViewModel() {

    private val modeFlow = MutableStateFlow(ReportPeriodMode.MONTHLY)
    private val monthFlow = MutableStateFlow(YearMonth.now())
    private val yearFlow = MutableStateFlow(LocalDate.now().year)
    private val statusFlow = MutableStateFlow<Pair<String?, String?>>(null to null)

    val uiState: StateFlow<ReportsUiState> = combine(
        modeFlow,
        monthFlow,
        yearFlow,
        repository.allAttendanceFlow,
        repository.allLeavesFlow,
        repository.rulesFlow,
        repository.salaryRulesFlow,
        repository.allTransactionsFlow,
        statusFlow
    ) { values ->
        val mode = values[0] as ReportPeriodMode
        val month = values[1] as YearMonth
        val year = values[2] as Int
        @Suppress("UNCHECKED_CAST")
        val records = values[3] as List<AttendanceRecord>
        @Suppress("UNCHECKED_CAST")
        val leaves = values[4] as List<LeaveRequest>
        val rules = values[5] as AttendanceRules
        val salaryRules = values[6] as SalaryRules
        @Suppress("UNCHECKED_CAST")
        val allTxns = values[7] as List<SalaryTransaction>
        @Suppress("UNCHECKED_CAST")
        val statusPair = values[8] as Pair<String?, String?>

        val today = LocalDate.now()
        val monthly = AttendanceCalculator.buildMonthlyReport(
            yearMonth = month,
            records = records,
            leaves = leaves,
            rules = rules,
            today = today
        )
        val salary = SalaryCalculator.calculateMonthlySalary(
            yearMonth = month,
            records = records,
            attendanceRules = rules,
            salaryRules = salaryRules,
            transactions = allTxns,
            today = today
        )
        val yearly = AttendanceCalculator.buildYearlyReport(
            year = year,
            records = records,
            leaves = leaves,
            rules = rules,
            today = today
        )

        ReportsUiState(
            mode = mode,
            selectedMonth = month,
            selectedYear = year,
            monthlyReport = monthly,
            salaryBreakdown = salary,
            monthTransactions = allTxns.filter { YearMonth.from(it.date) == month },
            yearlyReport = yearly,
            exportMessage = statusPair.first,
            exportError = statusPair.second
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ReportsUiState()
    )

    fun setMode(mode: ReportPeriodMode) {
        modeFlow.value = mode
        statusFlow.value = null to null
    }

    fun shiftPeriod(delta: Long) {
        if (modeFlow.value == ReportPeriodMode.MONTHLY) {
            monthFlow.update { it.plusMonths(delta) }
        } else {
            yearFlow.update { it + delta.toInt() }
        }
        statusFlow.value = null to null
    }

    fun addTransaction(type: TransactionType, amount: Double, note: String) {
        viewModelScope.launch {
            repository.addSalaryTransaction(type, amount, note, LocalDate.now())
        }
    }

    fun deleteTransaction(id: Long) {
        viewModelScope.launch {
            repository.deleteSalaryTransaction(id)
        }
    }

    fun shareWhatsAppSalarySlip() {
        val report = uiState.value.monthlyReport ?: return
        val salary = uiState.value.salaryBreakdown
        viewModelScope.launch {
            val profile: UserProfile = repository.profileFlow.first()
            reportExporter.shareWhatsAppSalarySlip(report, profile, salary)
                .onSuccess {
                    statusFlow.value = "Salary slip ready to share!" to null
                }
                .onFailure { err ->
                    statusFlow.value = null to (err.message ?: "Unable to share salary slip.")
                }
        }
    }

    fun exportCsv() {
        val report = uiState.value.monthlyReport ?: return
        val salary = uiState.value.salaryBreakdown
        viewModelScope.launch {
            val profile: UserProfile = repository.profileFlow.first()
            reportExporter.exportMonthlyCsv(report, profile, salary)
                .onSuccess { file ->
                    reportExporter.shareFile(file, "text/csv")
                    statusFlow.value = "Exported ${file.name}" to null
                }
                .onFailure { err ->
                    statusFlow.value = null to (err.message ?: "CSV export failed.")
                }
        }
    }

    fun exportPdf() {
        val report = uiState.value.monthlyReport ?: return
        val salary = uiState.value.salaryBreakdown
        viewModelScope.launch {
            val profile: UserProfile = repository.profileFlow.first()
            reportExporter.exportMonthlyPdf(report, profile, salary)
                .onSuccess { file ->
                    reportExporter.shareFile(file, "application/pdf")
                    statusFlow.value = "Exported ${file.name}" to null
                }
                .onFailure { err ->
                    statusFlow.value = null to (err.message ?: "PDF export failed.")
                }
        }
    }

    companion object {
        fun factory(
            repository: NexusRepositoryImpl,
            reportExporter: ReportExporter
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                ReportsViewModel(repository, reportExporter) as T
        }
    }
}
