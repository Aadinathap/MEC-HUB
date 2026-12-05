package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Announcement
import com.example.data.ChatMessage
import com.example.data.CourseAttendance
import com.example.data.ExamResult
import com.example.data.MEC_SEMESTERS
import com.example.data.MecHubRepository
import com.example.data.StudentProfile
import com.example.data.StudyResource
import com.example.data.UiState
import com.example.data.unwrapFirestoreError
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SemesterGpa(
    val semester: String,
    val sgpa: Double,
    val totalCredits: Long,
    val subjectCount: Int
)

@OptIn(ExperimentalCoroutinesApi::class)
class MecHubViewModel(
    private val repository: MecHubRepository,
    val currentUserId: String,
    initialDisplayName: String,
    val currentUserEmail: String?
) : ViewModel() {

    private val _selectedChannel = MutableStateFlow("general")
    val selectedChannel: StateFlow<String> = _selectedChannel.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private val _newAnnouncementAlerts = MutableSharedFlow<Announcement>(extraBufferCapacity = 4)
    val newAnnouncementAlerts: SharedFlow<Announcement> = _newAnnouncementAlerts.asSharedFlow()

    private var seenAnnouncementIds: Set<String>? = null

    init {
        viewModelScope.launch {
            repository.ensureProfileInitialized(currentUserId, initialDisplayName)
        }
    }

    val profileState: StateFlow<UiState<StudentProfile>> = repository.observeProfile(currentUserId)
        .map<StudentProfile?, UiState<StudentProfile>> { profile ->
            UiState.Success(
                profile ?: StudentProfile(
                    id = currentUserId,
                    userId = currentUserId,
                    displayName = initialDisplayName.ifBlank { "MEC Student" }
                )
            )
        }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing profile", root)
            emit(UiState.Error(root.message ?: "Failed to load profile"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val coursesState: StateFlow<UiState<List<CourseAttendance>>> = repository.observeCourses(currentUserId)
        .map<List<CourseAttendance>, UiState<List<CourseAttendance>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing courses", root)
            emit(UiState.Error(root.message ?: "Failed to load courses"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val resultsState: StateFlow<UiState<List<ExamResult>>> = repository.observeExamResults(currentUserId)
        .map<List<ExamResult>, UiState<List<ExamResult>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing exam results", root)
            emit(UiState.Error(root.message ?: "Failed to load exam results"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val announcementsState: StateFlow<UiState<List<Announcement>>> = repository.observeAnnouncements()
        .onEach { list ->
            val currentIds = list.map { it.id }.toSet()
            val previous = seenAnnouncementIds
            if (previous != null) {
                val notificationsEnabled = (profileState.value as? UiState.Success)?.data?.notificationsEnabled ?: true
                if (notificationsEnabled) {
                    list.filter { it.id !in previous && it.authorId != currentUserId }
                        .forEach { _newAnnouncementAlerts.tryEmit(it) }
                }
            }
            seenAnnouncementIds = currentIds
        }
        .map<List<Announcement>, UiState<List<Announcement>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing announcements", root)
            emit(UiState.Error(root.message ?: "Failed to load announcements"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val resourcesState: StateFlow<UiState<List<StudyResource>>> = repository.observeStudyResources()
        .map<List<StudyResource>, UiState<List<StudyResource>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing study resources", root)
            emit(UiState.Error(root.message ?: "Failed to load resources"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val chatMessagesState: StateFlow<UiState<List<ChatMessage>>> = _selectedChannel
        .flatMapLatest { channel ->
            repository.observeChatMessages(channel)
                .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                .catch { error ->
                    val root = unwrapFirestoreError(error)
                    Log.w(TAG, "Error observing chat #$channel", root)
                    emit(UiState.Error(root.message ?: "Failed to load chat"))
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val isAdminUser: Boolean
        get() = currentUserEmail.equals("aadinathap@gmail.com", ignoreCase = true)

    fun selectChannel(channelId: String) {
        _selectedChannel.value = channelId
    }

    private fun currentProfileOrDefault(): StudentProfile {
        return (profileState.value as? UiState.Success)?.data
            ?: StudentProfile(userId = currentUserId, displayName = "MEC Student")
    }

    fun updateProfile(
        displayName: String,
        rollNumber: String,
        department: String,
        semester: String,
        bio: String,
        ezygoId: String,
        targetAttendance: Long,
        notificationsEnabled: Boolean
    ) {
        viewModelScope.launch {
            val res = repository.updateProfile(
                userId = currentUserId,
                displayName = displayName,
                rollNumber = rollNumber,
                department = department,
                semester = semester,
                bio = bio,
                ezygoId = ezygoId,
                targetAttendance = targetAttendance,
                notificationsEnabled = notificationsEnabled
            )
            emitResultMessage(res, "Profile updated")
        }
    }

    fun toggleNotifications(enabled: Boolean) {
        val p = currentProfileOrDefault()
        updateProfile(
            displayName = p.displayName.ifBlank { "MEC Student" },
            rollNumber = p.rollNumber,
            department = p.department,
            semester = p.semester,
            bio = p.bio,
            ezygoId = p.ezygoId,
            targetAttendance = p.targetAttendance,
            notificationsEnabled = enabled
        )
    }

    fun updateEzyGoId(ezygoId: String) {
        val p = currentProfileOrDefault()
        updateProfile(
            displayName = p.displayName.ifBlank { "MEC Student" },
            rollNumber = p.rollNumber,
            department = p.department,
            semester = p.semester,
            bio = p.bio,
            ezygoId = ezygoId,
            targetAttendance = p.targetAttendance,
            notificationsEnabled = p.notificationsEnabled
        )
    }

    fun addCourse(
        courseCode: String,
        courseName: String,
        department: String,
        semester: String,
        facultyName: String,
        attended: Long,
        total: Long,
        targetPercent: Long,
        ezygoLinked: Boolean
    ) {
        viewModelScope.launch {
            val res = repository.addCourse(
                userId = currentUserId,
                courseCode = courseCode,
                courseName = courseName,
                department = department,
                semester = semester,
                facultyName = facultyName,
                attendedClasses = attended,
                totalClasses = total,
                targetPercent = targetPercent,
                ezygoLinked = ezygoLinked
            )
            emitResultMessage(res, "Course added to attendance tracker")
        }
    }

    fun markPresent(course: CourseAttendance) {
        viewModelScope.launch {
            val res = repository.markAttendance(currentUserId, course, attendedDelta = 1L, totalDelta = 1L)
            if (res.isFailure) emitResultMessage(res, "")
        }
    }

    fun markAbsent(course: CourseAttendance) {
        viewModelScope.launch {
            val res = repository.markAttendance(currentUserId, course, attendedDelta = 0L, totalDelta = 1L)
            if (res.isFailure) emitResultMessage(res, "")
        }
    }

    fun syncCoursesWithEzyGo() {
        val courses = (coursesState.value as? UiState.Success)?.data.orEmpty()
        if (courses.isEmpty()) {
            _snackbarMessages.tryEmit("Add a department course first to sync with EzyGo.")
            return
        }
        viewModelScope.launch {
            val res = repository.markAllCoursesEzyGoSynced(currentUserId, courses)
            emitResultMessage(res, "Marked ${courses.size} courses synced with EzyGo")
        }
    }

    fun deleteCourse(courseId: String) {
        viewModelScope.launch {
            val res = repository.deleteCourse(currentUserId, courseId)
            emitResultMessage(res, "Course removed")
        }
    }

    fun addExamResult(
        semester: String,
        courseCode: String,
        courseName: String,
        credits: Long,
        grade: String,
        internalMarks: Long,
        externalMarks: Long,
        examSession: String,
        publishedStatus: String
    ) {
        viewModelScope.launch {
            val res = repository.addExamResult(
                userId = currentUserId,
                semester = semester,
                courseCode = courseCode,
                courseName = courseName,
                credits = credits,
                grade = grade,
                internalMarks = internalMarks,
                externalMarks = externalMarks,
                examSession = examSession,
                publishedStatus = publishedStatus
            )
            emitResultMessage(res, "Exam result saved")
        }
    }

    fun deleteExamResult(resultId: String) {
        viewModelScope.launch {
            val res = repository.deleteExamResult(currentUserId, resultId)
            emitResultMessage(res, "Exam result deleted")
        }
    }

    fun sendChatMessage(text: String) {
        val profile = currentProfileOrDefault()
        viewModelScope.launch {
            val res = repository.sendChatMessage(
                channelId = _selectedChannel.value,
                senderName = profile.displayName.ifBlank { "MEC Student" },
                senderDept = profile.department.ifBlank { "CSE" },
                text = text
            )
            if (res.isFailure) emitResultMessage(res, "")
        }
    }

    fun deleteChatMessage(messageId: String) {
        viewModelScope.launch {
            val res = repository.deleteChatMessage(messageId)
            emitResultMessage(res, "Message deleted")
        }
    }

    fun addStudyResource(
        resourceType: String,
        title: String,
        description: String,
        courseCode: String,
        department: String,
        semester: String,
        url: String,
        durationOrPages: String
    ) {
        val profile = currentProfileOrDefault()
        viewModelScope.launch {
            val res = repository.addStudyResource(
                resourceType = resourceType,
                title = title,
                description = description,
                courseCode = courseCode,
                department = department,
                semester = semester,
                url = url,
                durationOrPages = durationOrPages,
                authorName = profile.displayName.ifBlank { "MEC Student" }
            )
            emitResultMessage(
                res,
                if (resourceType == "recording") "Recorded class shared" else "Notes shared"
            )
        }
    }

    fun upvoteResource(resourceId: String) {
        viewModelScope.launch {
            val res = repository.upvoteStudyResource(resourceId)
            if (res.isFailure) emitResultMessage(res, "")
        }
    }

    fun deleteResource(resourceId: String) {
        viewModelScope.launch {
            val res = repository.deleteStudyResource(resourceId)
            emitResultMessage(res, "Resource removed")
        }
    }

    fun postAnnouncement(
        title: String,
        body: String,
        category: String,
        department: String,
        authorRole: String,
        pinned: Boolean
    ) {
        val profile = currentProfileOrDefault()
        viewModelScope.launch {
            val res = repository.postAnnouncement(
                title = title,
                body = body,
                category = category,
                department = department,
                authorName = profile.displayName.ifBlank { "MEC Faculty" },
                authorRole = authorRole,
                pinned = pinned
            )
            emitResultMessage(res, "Announcement published")
        }
    }

    fun deleteAnnouncement(announcementId: String) {
        viewModelScope.launch {
            val res = repository.deleteAnnouncement(announcementId)
            emitResultMessage(res, "Announcement deleted")
        }
    }

    private fun emitResultMessage(result: Result<Unit>, successText: String) {
        result.fold(
            onSuccess = { if (successText.isNotEmpty()) _snackbarMessages.tryEmit(successText) },
            onFailure = { err ->
                _snackbarMessages.tryEmit(err.message ?: "Operation failed. Please try again.")
            }
        )
    }

    companion object {
        private const val TAG = "MecHubVM"
        private const val STOP_TIMEOUT_MS = 5000L

        fun calculateSemesterGpas(results: List<ExamResult>): List<SemesterGpa> {
            return results.groupBy { it.semester }
                .map { (sem, list) ->
                    val totalCredits = list.sumOf { it.credits }.coerceAtLeast(1L)
                    val weighted = list.sumOf { it.gradePoint * it.credits }
                    SemesterGpa(
                        semester = sem,
                        sgpa = weighted / totalCredits,
                        totalCredits = totalCredits,
                        subjectCount = list.size
                    )
                }
                .sortedBy { MEC_SEMESTERS.indexOf(it.semester).let { idx -> if (idx < 0) 99 else idx } }
        }

        fun calculateCgpa(results: List<ExamResult>): Double {
            if (results.isEmpty()) return 0.0
            val totalCredits = results.sumOf { it.credits }
            if (totalCredits <= 0L) return 0.0
            return results.sumOf { it.gradePoint * it.credits } / totalCredits
        }

        fun calculateOverallAttendance(courses: List<CourseAttendance>): Double {
            val total = courses.sumOf { it.totalClasses }
            if (total <= 0L) return 0.0
            val attended = courses.sumOf { it.attendedClasses }
            return (attended.toDouble() / total.toDouble()) * 100.0
        }
    }
}
