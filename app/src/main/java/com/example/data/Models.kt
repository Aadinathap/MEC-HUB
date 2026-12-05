package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.ceil
import kotlin.math.floor

const val CAMPUS_ID_MEC = "mec_kochi"

val MEC_DEPARTMENTS = listOf("CSE", "ECE", "EEE", "EB", "ME", "CSBS")
val MEC_DEPARTMENT_SCOPES = listOf("ALL") + MEC_DEPARTMENTS
val MEC_SEMESTERS = listOf("S1", "S2", "S3", "S4", "S5", "S6", "S7", "S8")

data class ChatChannel(
    val id: String,
    val label: String,
    val subtitle: String
)

val MEC_CHAT_CHANNELS = listOf(
    ChatChannel("general", "General", "All MEC Kochi students"),
    ChatChannel("cse", "CSE", "Computer Science & Eng."),
    ChatChannel("ece", "ECE", "Electronics & Comm."),
    ChatChannel("eee", "EEE", "Electrical & Electronics"),
    ChatChannel("eb", "EB", "Electronics & Biomedical"),
    ChatChannel("me", "ME", "Mechanical Engineering"),
    ChatChannel("placements", "Placements", "Training & Placement Cell"),
    ChatChannel("exams", "Exams", "KTU doubts & series prep")
)

val ANNOUNCEMENT_CATEGORIES = listOf("urgent", "exam", "academic", "event", "general")

val KTU_GRADE_POINTS = linkedMapOf(
    "S" to 10.0,
    "A+" to 9.0,
    "A" to 8.5,
    "B+" to 8.0,
    "B" to 7.5,
    "C+" to 7.0,
    "C" to 6.5,
    "D" to 6.0,
    "P" to 5.5,
    "F" to 0.0
)

data class PortalLink(
    val id: String,
    val title: String,
    val subtitle: String,
    val url: String,
    val badge: String,
    val opensEzyGoApp: Boolean = false
)

val MEC_PORTAL_LINKS = listOf(
    PortalLink(
        id = "ezygo",
        title = "EzyGo Attendance",
        subtitle = "Official live attendance sync",
        url = "https://app.ezygo.app",
        badge = "APP",
        opensEzyGoApp = true
    ),
    PortalLink(
        id = "ktu_portal",
        title = "KTU Student Portal",
        subtitle = "Exam registration & results",
        url = "https://app.ktu.edu.in",
        badge = "KTU"
    ),
    PortalLink(
        id = "mec_web",
        title = "MEC Kochi Website",
        subtitle = "Notices, circulars & calendar",
        url = "https://www.mec.ac.in",
        badge = "OFFICIAL"
    ),
    PortalLink(
        id = "mec_students",
        title = "Student Corner",
        subtitle = "Forms, labs & academics",
        url = "https://www.mec.ac.in/students",
        badge = "PORTAL"
    ),
    PortalLink(
        id = "mec_placements",
        title = "Placement Cell",
        subtitle = "Drives, stats & recruiters",
        url = "https://www.mec.ac.in/placements",
        badge = "CAREER"
    ),
    PortalLink(
        id = "mec_library",
        title = "Digital Library",
        subtitle = "IEEE, journals & question banks",
        url = "https://www.mec.ac.in/library",
        badge = "DOCS"
    )
)

data class CreatorInfo(
    val name: String,
    val role: String,
    val badge: String,
    val initials: String,
    val bio: String
)

val MEC_HUB_CREATORS = listOf(
    CreatorInfo(
        name = "Aadinath AP",
        role = "CEO",
        badge = "Chief Executive Officer",
        initials = "AA",
        bio = "Founder & Chief Executive Officer leading product vision, architecture, and student-centered innovation at MEC Hub, Model Engineering College Kochi."
    ),
    CreatorInfo(
        name = "Abil Sajee",
        role = "Managing Director",
        badge = "Managing Director",
        initials = "AS",
        bio = "Managing Director directing campus operations, department outreach, academic integrations, and community growth across MEC Kochi."
    )
)

@Keep
@IgnoreExtraProperties
data class StudentProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val rollNumber: String = "",
    val department: String = "CSE",
    val semester: String = "S5",
    val bio: String = "",
    val ezygoId: String = "",
    val targetAttendance: Long = 75L,
    val notificationsEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CourseAttendance(
    @DocumentId val id: String = "",
    val courseCode: String = "",
    val courseName: String = "",
    val department: String = "CSE",
    val semester: String = "S5",
    val facultyName: String = "",
    val attendedClasses: Long = 0L,
    val totalClasses: Long = 0L,
    val targetPercent: Long = 75L,
    val ezygoLinked: Boolean = true,
    val lastSyncedLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val percentage: Double
        get() = if (totalClasses <= 0L) 0.0 else (attendedClasses.toDouble() / totalClasses.toDouble()) * 100.0

    val classesNeededForTarget: Int
        get() {
            if (totalClasses <= 0L) return 0
            val target = targetPercent.coerceIn(50L, 99L) / 100.0
            if (attendedClasses.toDouble() / totalClasses.toDouble() >= target) return 0
            val needed = (target * totalClasses - attendedClasses) / (1.0 - target)
            return ceil(needed).toInt().coerceAtLeast(0)
        }

    val safeSkipsAvailable: Int
        get() {
            if (totalClasses <= 0L) return 0
            val target = targetPercent.coerceIn(50L, 100L) / 100.0
            if (attendedClasses.toDouble() / totalClasses.toDouble() < target) return 0
            val skips = (attendedClasses / target) - totalClasses
            return floor(skips).toInt().coerceAtLeast(0)
        }
}

@Keep
@IgnoreExtraProperties
data class ExamResult(
    @DocumentId val id: String = "",
    val semester: String = "S1",
    val courseCode: String = "",
    val courseName: String = "",
    val credits: Long = 4L,
    val grade: String = "A",
    val gradePoint: Double = 8.5,
    val internalMarks: Long = 0L,
    val externalMarks: Long = 0L,
    val examSession: String = "",
    val publishedStatus: String = "published",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val campusId: String = CAMPUS_ID_MEC,
    val channel: String = "general",
    val senderId: String = "",
    val senderName: String = "",
    val senderDept: String = "CSE",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudyResource(
    @DocumentId val id: String = "",
    val campusId: String = CAMPUS_ID_MEC,
    val resourceType: String = "note", // "note" | "recording"
    val title: String = "",
    val description: String = "",
    val courseCode: String = "",
    val department: String = "CSE",
    val semester: String = "S5",
    val url: String = "",
    val durationOrPages: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val upvotes: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
    val campusId: String = CAMPUS_ID_MEC,
    val title: String = "",
    val body: String = "",
    val category: String = "general", // urgent | exam | academic | event | general
    val department: String = "ALL",
    val authorId: String = "",
    val authorName: String = "",
    val authorRole: String = "Faculty",
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
