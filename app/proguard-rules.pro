# NEXUS Attendance App ProGuard / R8 Rules

# Keep Room entities and DAOs
-keep class com.nexus.attendance.data.local.db.** { *; }

# Keep domain models
-keep class com.nexus.attendance.domain.model.** { *; }

# Keep Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
