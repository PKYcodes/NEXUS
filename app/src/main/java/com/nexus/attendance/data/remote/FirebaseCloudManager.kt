package com.nexus.attendance.data.remote

import android.app.Activity
import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.nexus.attendance.domain.model.AttendanceRecord
import com.nexus.attendance.domain.model.AttendanceRules
import com.nexus.attendance.domain.model.AttendanceStatus
import com.nexus.attendance.domain.model.LeaveRequest
import com.nexus.attendance.domain.model.LeaveStatus
import com.nexus.attendance.domain.model.LeaveType
import com.nexus.attendance.domain.model.SalaryBasis
import com.nexus.attendance.domain.model.SalaryRules
import com.nexus.attendance.domain.model.SalaryTransaction
import com.nexus.attendance.domain.model.TransactionType
import com.nexus.attendance.domain.model.UserProfile
import kotlinx.coroutines.tasks.await
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.concurrent.TimeUnit

data class CloudUserSnapshot(
    val attendance: List<AttendanceRecord>,
    val leaves: List<LeaveRequest>,
    val profile: UserProfile?,
    val rules: AttendanceRules?,
    val salaryRules: SalaryRules? = null,
    val transactions: List<SalaryTransaction> = emptyList()
)

class FirebaseCloudManager(private val context: Context) {

    private val auth: FirebaseAuth?
        get() = runCatching { FirebaseAuth.getInstance() }.getOrNull()

    private val firestore: FirebaseFirestore?
        get() = runCatching { FirebaseFirestore.getInstance() }.getOrNull()

    val currentUser: FirebaseUser?
        get() = auth?.currentUser

    val currentUid: String?
        get() = auth?.currentUser?.uid

    fun isSignedIn(): Boolean = currentUser != null

    fun resolveWebClientId(): String? {
        val resId = context.resources.getIdentifier(
            "default_web_client_id",
            "string",
            context.packageName
        )
        return if (resId != 0) context.getString(resId).takeIf { it.isNotBlank() } else null
    }

    suspend fun registerWithEmail(
        fullName: String,
        email: String,
        password: String
    ): Result<FirebaseUser> = runCatching {
        val firebaseAuth = auth ?: throw IllegalStateException("Firebase Auth is not initialized.")
        val result = firebaseAuth.createUserWithEmailAndPassword(email.trim(), password).await()
        val user = result.user ?: throw IllegalStateException("Unable to create Firebase user.")
        val profileUpdate = UserProfileChangeRequest.Builder()
            .setDisplayName(fullName.trim())
            .build()
        runCatching { user.updateProfile(profileUpdate).await() }
        user
    }

    suspend fun signInWithEmail(
        email: String,
        password: String
    ): Result<FirebaseUser> = runCatching {
        val firebaseAuth = auth ?: throw IllegalStateException("Firebase Auth is not initialized.")
        val result = firebaseAuth.signInWithEmailAndPassword(email.trim(), password).await()
        result.user ?: throw IllegalStateException("Firebase sign-in returned no user.")
    }

    suspend fun sendPasswordResetEmail(email: String): Result<Unit> = runCatching {
        val firebaseAuth = auth ?: throw IllegalStateException("Firebase Auth is not initialized.")
        firebaseAuth.sendPasswordResetEmail(email.trim()).await()
    }

    suspend fun signInWithGoogle(activity: Activity): Result<FirebaseUser> = runCatching {
        val firebaseAuth = auth ?: throw IllegalStateException("Firebase Auth is not initialized.")
        val webClientId = resolveWebClientId()
            ?: throw IllegalStateException(
                "Google Sign-In is almost ready: enable Google in Firebase Console → Authentication, add your Debug SHA-1, and replace app/google-services.json."
            )

        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(webClientId)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        val credentialManager = CredentialManager.create(activity)
        val response = credentialManager.getCredential(activity, request)
        val credential = response.credential

        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCred = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
            val authResult = firebaseAuth.signInWithCredential(firebaseCred).await()
            authResult.user ?: throw IllegalStateException("Google sign-in returned no user.")
        } else {
            throw IllegalStateException("Unsupported Google credential type.")
        }
    }

    fun sendPhoneOtp(
        activity: Activity,
        phoneNumberE164: String,
        onCodeSent: (verificationId: String) -> Unit,
        onAutoVerified: (PhoneAuthCredential) -> Unit,
        onError: (String) -> Unit
    ) {
        val firebaseAuth = auth
        if (firebaseAuth == null) {
            onError("Firebase Auth is not initialized.")
            return
        }

        val normalizedPhone = if (phoneNumberE164.startsWith("+")) {
            phoneNumberE164.trim()
        } else {
            "+91${phoneNumberE164.trim().filter(Char::isDigit)}"
        }

        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                onAutoVerified(credential)
            }

            override fun onVerificationFailed(e: FirebaseException) {
                val raw = e.localizedMessage.orEmpty()
                val isRegionOrDisabled = raw.contains("region", ignoreCase = true) ||
                    raw.contains("not allowed", ignoreCase = true) ||
                    raw.contains("disabled", ignoreCase = true) ||
                    raw.contains("billing", ignoreCase = true) ||
                    raw.contains("SMS unable", ignoreCase = true)
                val friendlyMessage = if (isRegionOrDisabled) {
                    "Phone OTP login is temporarily unavailable right now. Please continue with Google or Gmail Sign In instead."
                } else {
                    "Unable to send OTP right now. Please try again or continue with Google Sign In."
                }
                onError(friendlyMessage)
            }

            override fun onCodeSent(
                verificationId: String,
                token: PhoneAuthProvider.ForceResendingToken
            ) {
                onCodeSent(verificationId)
            }
        }

        val options = PhoneAuthOptions.newBuilder(firebaseAuth)
            .setPhoneNumber(normalizedPhone)
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)
            .build()

        PhoneAuthProvider.verifyPhoneNumber(options)
    }

    suspend fun signInWithPhoneCredential(credential: PhoneAuthCredential): Result<FirebaseUser> = runCatching {
        val firebaseAuth = auth ?: throw IllegalStateException("Firebase Auth is not initialized.")
        val result = firebaseAuth.signInWithCredential(credential).await()
        result.user ?: throw IllegalStateException("Phone sign-in returned no user.")
    }

    suspend fun verifyPhoneOtp(verificationId: String, smsCode: String): Result<FirebaseUser> {
        val credential = PhoneAuthProvider.getCredential(verificationId, smsCode.trim())
        return signInWithPhoneCredential(credential)
    }

    fun signOut() {
        runCatching { auth?.signOut() }
    }

    // ---- Cloud Firestore Sync ----

    suspend fun pushAttendanceRecord(record: AttendanceRecord) {
        val uid = currentUid ?: return
        val db = firestore ?: return
        if (record.isDemo) return
        runCatching {
            val data = hashMapOf(
                "dateIso" to record.date.toString(),
                "checkInMillis" to record.checkInMillis,
                "checkOutMillis" to record.checkOutMillis,
                "workedMinutes" to record.workedMinutes,
                "status" to record.status.name,
                "locationLabel" to record.locationLabel,
                "notes" to record.notes,
                "isEdited" to record.isEdited,
                "editedAtMillis" to record.editedAtMillis,
                "editReason" to record.editReason,
                "siteName" to record.siteName,
                "customDailyPay" to record.customDailyPay
            )
            db.collection("users").document(uid)
                .collection("attendance").document(record.date.toString())
                .set(data, SetOptions.merge())
                .await()
        }
    }

    suspend fun pushLeaveRequest(leave: LeaveRequest) {
        val uid = currentUid ?: return
        val db = firestore ?: return
        if (leave.isDemo) return
        runCatching {
            val docId = "${leave.appliedAtMillis}_${leave.startDate}"
            val data = hashMapOf(
                "type" to leave.type.name,
                "startDateIso" to leave.startDate.toString(),
                "endDateIso" to leave.endDate.toString(),
                "reason" to leave.reason,
                "status" to leave.status.name,
                "appliedAtMillis" to leave.appliedAtMillis
            )
            db.collection("users").document(uid)
                .collection("leaves").document(docId)
                .set(data, SetOptions.merge())
                .await()
        }
    }

    suspend fun pushProfile(profile: UserProfile) {
        val uid = currentUid ?: return
        val db = firestore ?: return
        runCatching {
            val data = hashMapOf(
                "employeeId" to profile.employeeId,
                "fullName" to profile.fullName,
                "email" to profile.email,
                "department" to profile.department,
                "designation" to profile.designation,
                "phone" to profile.phone,
                "officeLocation" to profile.officeLocation,
                "photoUrl" to profile.photoUrl
            )
            db.collection("users").document(uid)
                .collection("meta").document("profile")
                .set(data, SetOptions.merge())
                .await()
        }
    }

    suspend fun pushRules(rules: AttendanceRules) {
        val uid = currentUid ?: return
        val db = firestore ?: return
        runCatching {
            val data = hashMapOf(
                "officeStartHour" to rules.officeStartHour,
                "officeStartMinute" to rules.officeStartMinute,
                "officeEndHour" to rules.officeEndHour,
                "officeEndMinute" to rules.officeEndMinute,
                "lateThresholdMinutes" to rules.lateThresholdMinutes,
                "gracePeriodMinutes" to rules.gracePeriodMinutes,
                "minWorkingMinutes" to rules.minWorkingMinutes,
                "halfDayMinutes" to rules.halfDayMinutes,
                "breakDurationMinutes" to rules.breakDurationMinutes,
                "weeklyOffDays" to rules.weeklyOffDays.map { it.name },
                "requireGpsVerification" to rules.requireGpsVerification
            )
            db.collection("users").document(uid)
                .collection("meta").document("rules")
                .set(data, SetOptions.merge())
                .await()
        }
    }


    suspend fun pushSalaryRules(salaryRules: SalaryRules) {
        val uid = currentUid ?: return
        val db = firestore ?: return
        runCatching {
            val data = hashMapOf(
                "monthlySalary" to salaryRules.monthlySalary,
                "basis" to salaryRules.basis.name,
                "standardDutyHoursPerDay" to salaryRules.standardDutyHoursPerDay,
                "paidWeeklyOffEnabled" to salaryRules.paidWeeklyOffEnabled,
                "paidHolidaysEnabled" to salaryRules.paidHolidaysEnabled,
                "overtimeEnabled" to salaryRules.overtimeEnabled,
                "overtimeMultiplier" to salaryRules.overtimeMultiplier,
                "currencySymbol" to salaryRules.currencySymbol
            )
            db.collection("users").document(uid)
                .collection("meta").document("salary_rules")
                .set(data, SetOptions.merge())
                .await()
        }
    }


    suspend fun pushSalaryTransaction(txn: SalaryTransaction) {
        val uid = currentUid ?: return
        val db = firestore ?: return
        runCatching {
            val docId = "${txn.createdAtMillis}_${txn.date}"
            val data = hashMapOf(
                "dateIso" to txn.date.toString(),
                "type" to txn.type.name,
                "amount" to txn.amount,
                "note" to txn.note,
                "createdAtMillis" to txn.createdAtMillis
            )
            db.collection("users").document(uid)
                .collection("transactions").document(docId)
                .set(data, SetOptions.merge())
                .await()
        }
    }

    suspend fun pullAllUserData(): Result<CloudUserSnapshot> = runCatching {
        val uid = currentUid ?: throw IllegalStateException("Not signed in to Firebase.")
        val db = firestore ?: throw IllegalStateException("Firestore unavailable.")
        val userDoc = db.collection("users").document(uid)

        val attendanceSnap = userDoc.collection("attendance").get().await()
        val attendance = attendanceSnap.documents.mapNotNull { doc ->
            val dateStr = doc.getString("dateIso") ?: doc.id
            val parsedDate = runCatching { LocalDate.parse(dateStr) }.getOrNull() ?: return@mapNotNull null
            AttendanceRecord(
                date = parsedDate,
                checkInMillis = doc.getLong("checkInMillis"),
                checkOutMillis = doc.getLong("checkOutMillis"),
                workedMinutes = doc.getLong("workedMinutes") ?: 0L,
                status = runCatching {
                    AttendanceStatus.valueOf(doc.getString("status") ?: AttendanceStatus.PRESENT.name)
                }.getOrDefault(AttendanceStatus.PRESENT),
                locationLabel = doc.getString("locationLabel"),
                notes = doc.getString("notes"),
                isDemo = false,
                isEdited = doc.getBoolean("isEdited") ?: false,
                editedAtMillis = doc.getLong("editedAtMillis"),
                editReason = doc.getString("editReason"),
                siteName = doc.getString("siteName"),
                customDailyPay = doc.getDouble("customDailyPay")
            )
        }

        val leavesSnap = userDoc.collection("leaves").get().await()
        val leaves = leavesSnap.documents.mapNotNull { doc ->
            val start = runCatching { LocalDate.parse(doc.getString("startDateIso") ?: "") }.getOrNull()
                ?: return@mapNotNull null
            val end = runCatching { LocalDate.parse(doc.getString("endDateIso") ?: "") }.getOrNull()
                ?: return@mapNotNull null
            LeaveRequest(
                type = runCatching { LeaveType.valueOf(doc.getString("type") ?: LeaveType.CASUAL.name) }
                    .getOrDefault(LeaveType.CASUAL),
                startDate = start,
                endDate = end,
                reason = doc.getString("reason") ?: "",
                status = runCatching { LeaveStatus.valueOf(doc.getString("status") ?: LeaveStatus.PENDING.name) }
                    .getOrDefault(LeaveStatus.PENDING),
                appliedAtMillis = doc.getLong("appliedAtMillis") ?: System.currentTimeMillis(),
                isDemo = false
            )
        }

        val profileDoc = userDoc.collection("meta").document("profile").get().await()
        val profile = if (profileDoc.exists()) {
            UserProfile(
                employeeId = profileDoc.getString("employeeId") ?: "",
                fullName = profileDoc.getString("fullName") ?: "",
                email = profileDoc.getString("email") ?: "",
                department = profileDoc.getString("department") ?: "",
                designation = profileDoc.getString("designation") ?: "",
                phone = profileDoc.getString("phone") ?: "",
                officeLocation = profileDoc.getString("officeLocation") ?: "",
                photoUrl = profileDoc.getString("photoUrl") ?: ""
            )
        } else null

        val rulesDoc = userDoc.collection("meta").document("rules").get().await()
        val rules = if (rulesDoc.exists()) {
            @Suppress("UNCHECKED_CAST")
            val offList = (rulesDoc.get("weeklyOffDays") as? List<String>)
                ?.mapNotNull { runCatching { DayOfWeek.valueOf(it) }.getOrNull() }
                ?.toSet()
                ?: setOf(DayOfWeek.SUNDAY)
            AttendanceRules(
                officeStartHour = (rulesDoc.getLong("officeStartHour") ?: 9L).toInt(),
                officeStartMinute = (rulesDoc.getLong("officeStartMinute") ?: 0L).toInt(),
                officeEndHour = (rulesDoc.getLong("officeEndHour") ?: 18L).toInt(),
                officeEndMinute = (rulesDoc.getLong("officeEndMinute") ?: 0L).toInt(),
                lateThresholdMinutes = (rulesDoc.getLong("lateThresholdMinutes") ?: 15L).toInt(),
                gracePeriodMinutes = (rulesDoc.getLong("gracePeriodMinutes") ?: 10L).toInt(),
                minWorkingMinutes = (rulesDoc.getLong("minWorkingMinutes") ?: 480L).toInt(),
                halfDayMinutes = (rulesDoc.getLong("halfDayMinutes") ?: 240L).toInt(),
                breakDurationMinutes = (rulesDoc.getLong("breakDurationMinutes") ?: 60L).toInt(),
                weeklyOffDays = offList,
                requireGpsVerification = rulesDoc.getBoolean("requireGpsVerification") ?: false
            )
        } else null

        val salaryDoc = userDoc.collection("meta").document("salary_rules").get().await()
        val salaryRules = if (salaryDoc.exists()) {
            SalaryRules(
                monthlySalary = salaryDoc.getDouble("monthlySalary") ?: 20_000.0,
                basis = runCatching {
                    SalaryBasis.valueOf(salaryDoc.getString("basis") ?: SalaryBasis.MONTH_DAYS_30.name)
                }.getOrDefault(SalaryBasis.MONTH_DAYS_30),
                standardDutyHoursPerDay = (salaryDoc.getLong("standardDutyHoursPerDay") ?: 8L).toInt(),
                paidWeeklyOffEnabled = salaryDoc.getBoolean("paidWeeklyOffEnabled") ?: true,
                paidHolidaysEnabled = salaryDoc.getBoolean("paidHolidaysEnabled") ?: true,
                overtimeEnabled = salaryDoc.getBoolean("overtimeEnabled") ?: true,
                overtimeMultiplier = salaryDoc.getDouble("overtimeMultiplier") ?: 1.0,
                currencySymbol = salaryDoc.getString("currencySymbol") ?: "₹"
            )
        } else null

        val txnSnap = userDoc.collection("transactions").get().await()
        val transactions = txnSnap.documents.mapNotNull { doc ->
            val date = runCatching { LocalDate.parse(doc.getString("dateIso") ?: "") }.getOrNull()
                ?: return@mapNotNull null
            SalaryTransaction(
                date = date,
                type = runCatching { TransactionType.valueOf(doc.getString("type") ?: TransactionType.ADVANCE.name) }
                    .getOrDefault(TransactionType.ADVANCE),
                amount = doc.getDouble("amount") ?: 0.0,
                note = doc.getString("note") ?: "",
                createdAtMillis = doc.getLong("createdAtMillis") ?: System.currentTimeMillis()
            )
        }

        CloudUserSnapshot(
            attendance = attendance,
            leaves = leaves,
            profile = profile,
            rules = rules,
            salaryRules = salaryRules,
            transactions = transactions
        )
    }
}
