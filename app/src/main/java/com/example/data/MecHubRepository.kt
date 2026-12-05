package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MecHubRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val estimate = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: error("User must be signed in with Google before accessing Firestore.")
    }

    // --- STUDENT PROFILE ---

    fun observeProfile(userId: String): Flow<StudentProfile?> {
        val path = "users/$userId"
        return db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) snapshot.toObject(StudentProfile::class.java, estimate) else null
            }
            .catch { error ->
                val root = unwrapFirestoreError(error)
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(root, OperationType.GET, path)
                }
                throw root
            }
    }

    suspend fun ensureProfileInitialized(
        userId: String,
        defaultDisplayName: String
    ): Result<Unit> = try {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val docRef = db.collection("users").document(userId)
        val snap = docRef.get().await()
        if (!snap.exists()) {
            val safeName = defaultDisplayName.trim().ifBlank { "MEC Student" }.take(80)
            val payload = mapOf(
                "userId" to uid,
                "displayName" to safeName,
                "rollNumber" to "",
                "department" to "CSE",
                "semester" to "S5",
                "bio" to "B.Tech student at Govt. Model Engineering College, Kochi",
                "ezygoId" to "",
                "targetAttendance" to 75L,
                "notificationsEnabled" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "users/$userId")
        Result.failure(e)
    }

    suspend fun updateProfile(
        userId: String,
        displayName: String,
        rollNumber: String,
        department: String,
        semester: String,
        bio: String,
        ezygoId: String,
        targetAttendance: Long,
        notificationsEnabled: Boolean
    ): Result<Unit> = try {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val safeName = displayName.trim().take(80)
        require(safeName.isNotEmpty()) { "Display name cannot be empty" }
        val safeDept = if (department in MEC_DEPARTMENTS) department else "CSE"
        val safeSem = if (semester in MEC_SEMESTERS) semester else "S5"
        val docRef = db.collection("users").document(userId)
        docRef.update(
            mapOf(
                "displayName" to safeName,
                "rollNumber" to rollNumber.trim().take(32),
                "department" to safeDept,
                "semester" to safeSem,
                "bio" to bio.trim().take(240),
                "ezygoId" to ezygoId.trim().take(64),
                "targetAttendance" to targetAttendance.coerceIn(50L, 100L),
                "notificationsEnabled" to notificationsEnabled,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$userId")
        Result.failure(e)
    }

    // --- COURSES & EZYGO ATTENDANCE ---

    fun observeCourses(userId: String): Flow<List<CourseAttendance>> {
        val path = "users/$userId/courses"
        return db.collection("users").document(userId).collection("courses")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(CourseAttendance::class.java, estimate)
                    .sortedBy { it.courseCode.uppercase(Locale.US) }
            }
            .catch { error ->
                val root = unwrapFirestoreError(error)
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(root, OperationType.LIST, path)
                }
                throw root
            }
    }

    suspend fun addCourse(
        userId: String,
        courseCode: String,
        courseName: String,
        department: String,
        semester: String,
        facultyName: String,
        attendedClasses: Long,
        totalClasses: Long,
        targetPercent: Long,
        ezygoLinked: Boolean
    ): Result<Unit> = try {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val code = courseCode.trim().uppercase(Locale.US).take(20)
        val name = courseName.trim().take(100)
        require(code.length >= 2) { "Course code must be at least 2 characters" }
        require(name.length >= 2) { "Course name must be at least 2 characters" }
        val safeTotal = totalClasses.coerceIn(0L, 1000L)
        val safeAttended = attendedClasses.coerceIn(0L, safeTotal)
        val syncLabel = if (ezygoLinked) "Linked • ${currentShortTimestamp()}" else "Manual tracking"

        val docRef = db.collection("users").document(userId).collection("courses").document()
        val payload = mapOf(
            "courseCode" to code,
            "courseName" to name,
            "department" to (if (department in MEC_DEPARTMENTS) department else "CSE"),
            "semester" to (if (semester in MEC_SEMESTERS) semester else "S5"),
            "facultyName" to facultyName.trim().take(80),
            "attendedClasses" to safeAttended,
            "totalClasses" to safeTotal,
            "targetPercent" to targetPercent.coerceIn(50L, 100L),
            "ezygoLinked" to ezygoLinked,
            "lastSyncedLabel" to syncLabel,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        docRef.set(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "users/$userId/courses")
        Result.failure(e)
    }

    suspend fun markAttendance(
        userId: String,
        course: CourseAttendance,
        attendedDelta: Long,
        totalDelta: Long
    ): Result<Unit> = try {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        require(course.id.isNotBlank()) { "Course ID missing" }
        val nextTotal = (course.totalClasses + totalDelta).coerceIn(0L, 1000L)
        val nextAttended = (course.attendedClasses + attendedDelta).coerceIn(0L, nextTotal)
        val docRef = db.collection("users").document(userId).collection("courses").document(course.id)
        docRef.update(
            mapOf(
                "attendedClasses" to nextAttended,
                "totalClasses" to nextTotal,
                "lastSyncedLabel" to "Updated • ${currentShortTimestamp()}",
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$userId/courses/${course.id}")
        Result.failure(e)
    }

    suspend fun markAllCoursesEzyGoSynced(
        userId: String,
        courses: List<CourseAttendance>
    ): Result<Unit> = try {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val label = "EzyGo checked • ${currentShortTimestamp()}"
        val batch = db.batch()
        courses.filter { it.id.isNotBlank() }.forEach { course ->
            val ref = db.collection("users").document(userId).collection("courses").document(course.id)
            batch.update(
                ref,
                mapOf(
                    "ezygoLinked" to true,
                    "lastSyncedLabel" to label,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$userId/courses")
        Result.failure(e)
    }

    suspend fun deleteCourse(userId: String, courseId: String): Result<Unit> = try {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        require(courseId.isNotBlank()) { "Course ID missing" }
        db.collection("users").document(userId).collection("courses").document(courseId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "users/$userId/courses/$courseId")
        Result.failure(e)
    }

    // --- EXAMINATION RESULTS ---

    fun observeExamResults(userId: String): Flow<List<ExamResult>> {
        val path = "users/$userId/exam_results"
        return db.collection("users").document(userId).collection("exam_results")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ExamResult::class.java, estimate)
                    .sortedWith(
                        compareBy<ExamResult> { MEC_SEMESTERS.indexOf(it.semester).let { idx -> if (idx < 0) 99 else idx } }
                            .thenBy { it.courseCode.uppercase(Locale.US) }
                    )
            }
            .catch { error ->
                val root = unwrapFirestoreError(error)
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(root, OperationType.LIST, path)
                }
                throw root
            }
    }

    suspend fun addExamResult(
        userId: String,
        semester: String,
        courseCode: String,
        courseName: String,
        credits: Long,
        grade: String,
        internalMarks: Long,
        externalMarks: Long,
        examSession: String,
        publishedStatus: String
    ): Result<Unit> = try {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val code = courseCode.trim().uppercase(Locale.US).take(20)
        val name = courseName.trim().take(100)
        require(code.length >= 2) { "Course code must be at least 2 characters" }
        require(name.length >= 2) { "Course name must be at least 2 characters" }
        val safeGrade = if (grade in KTU_GRADE_POINTS.keys) grade else "A"
        val gradePoint = KTU_GRADE_POINTS[safeGrade] ?: 8.5
        val safeStatus = if (publishedStatus in listOf("published", "revaluation", "provisional")) {
            publishedStatus
        } else "published"

        val docRef = db.collection("users").document(userId).collection("exam_results").document()
        val payload = mapOf(
            "semester" to (if (semester in MEC_SEMESTERS) semester else "S1"),
            "courseCode" to code,
            "courseName" to name,
            "credits" to credits.coerceIn(1L, 10L),
            "grade" to safeGrade,
            "gradePoint" to gradePoint,
            "internalMarks" to internalMarks.coerceIn(0L, 50L),
            "externalMarks" to externalMarks.coerceIn(0L, 100L),
            "examSession" to examSession.trim().take(40),
            "publishedStatus" to safeStatus,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        docRef.set(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "users/$userId/exam_results")
        Result.failure(e)
    }

    suspend fun deleteExamResult(userId: String, resultId: String): Result<Unit> = try {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        require(resultId.isNotBlank()) { "Result ID missing" }
        db.collection("users").document(userId).collection("exam_results").document(resultId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "users/$userId/exam_results/$resultId")
        Result.failure(e)
    }

    // --- LIVE STUDENT CHAT ---

    fun observeChatMessages(channelId: String): Flow<List<ChatMessage>> {
        val safeChannel = if (MEC_CHAT_CHANNELS.any { it.id == channelId }) channelId else "general"
        val path = "chat_messages"
        return db.collection(path)
            .whereEqualTo("campusId", CAMPUS_ID_MEC)
            .whereEqualTo("channel", safeChannel)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ChatMessage::class.java, estimate)
                    .sortedBy { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val root = unwrapFirestoreError(error)
                if (auth.currentUser != null) {
                    handleFirestoreError(root, OperationType.LIST, "$path?channel=$safeChannel")
                }
                throw root
            }
    }

    suspend fun sendChatMessage(
        channelId: String,
        senderName: String,
        senderDept: String,
        text: String
    ): Result<Unit> = try {
        val uid = requireUserId()
        val trimmed = text.trim().take(1000)
        require(trimmed.isNotEmpty()) { "Message cannot be empty" }
        val safeChannel = if (MEC_CHAT_CHANNELS.any { it.id == channelId }) channelId else "general"
        val docRef = db.collection("chat_messages").document()
        val payload = mapOf(
            "campusId" to CAMPUS_ID_MEC,
            "channel" to safeChannel,
            "senderId" to uid,
            "senderName" to senderName.trim().ifBlank { "MEC Student" }.take(80),
            "senderDept" to senderDept.trim().ifBlank { "CSE" }.take(12),
            "text" to trimmed,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        docRef.set(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "chat_messages")
        Result.failure(e)
    }

    suspend fun deleteChatMessage(messageId: String): Result<Unit> = try {
        requireUserId()
        require(messageId.isNotBlank()) { "Message ID missing" }
        db.collection("chat_messages").document(messageId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "chat_messages/$messageId")
        Result.failure(e)
    }

    // --- SHARED NOTES & RECORDED CLASSES ---

    fun observeStudyResources(): Flow<List<StudyResource>> {
        val path = "study_resources"
        return db.collection(path)
            .whereEqualTo("campusId", CAMPUS_ID_MEC)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(StudyResource::class.java, estimate)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val root = unwrapFirestoreError(error)
                if (auth.currentUser != null) {
                    handleFirestoreError(root, OperationType.LIST, path)
                }
                throw root
            }
    }

    suspend fun addStudyResource(
        resourceType: String,
        title: String,
        description: String,
        courseCode: String,
        department: String,
        semester: String,
        url: String,
        durationOrPages: String,
        authorName: String
    ): Result<Unit> = try {
        val uid = requireUserId()
        val cleanTitle = title.trim().take(120)
        val cleanCode = courseCode.trim().uppercase(Locale.US).take(20)
        val cleanUrl = url.trim().take(1000)
        require(cleanTitle.length >= 2) { "Title must be at least 2 characters" }
        require(cleanCode.length >= 2) { "Course code must be at least 2 characters" }
        require(cleanUrl.startsWith("http://") || cleanUrl.startsWith("https://")) {
            "URL must start with https:// or http://"
        }
        val safeType = if (resourceType == "recording") "recording" else "note"
        val docRef = db.collection("study_resources").document()
        val payload = mapOf(
            "campusId" to CAMPUS_ID_MEC,
            "resourceType" to safeType,
            "title" to cleanTitle,
            "description" to description.trim().take(500),
            "courseCode" to cleanCode,
            "department" to (if (department in MEC_DEPARTMENT_SCOPES) department else "ALL"),
            "semester" to (if (semester in MEC_SEMESTERS) semester else "S5"),
            "url" to cleanUrl,
            "durationOrPages" to durationOrPages.trim().take(32),
            "authorId" to uid,
            "authorName" to authorName.trim().ifBlank { "MEC Student" }.take(80),
            "upvotes" to 0L,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        docRef.set(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "study_resources")
        Result.failure(e)
    }

    suspend fun upvoteStudyResource(resourceId: String): Result<Unit> = try {
        requireUserId()
        require(resourceId.isNotBlank()) { "Resource ID missing" }
        db.collection("study_resources").document(resourceId).update(
            mapOf(
                "upvotes" to FieldValue.increment(1L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "study_resources/$resourceId")
        Result.failure(e)
    }

    suspend fun deleteStudyResource(resourceId: String): Result<Unit> = try {
        requireUserId()
        require(resourceId.isNotBlank()) { "Resource ID missing" }
        db.collection("study_resources").document(resourceId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "study_resources/$resourceId")
        Result.failure(e)
    }

    // --- FACULTY-TO-STUDENT ANNOUNCEMENTS ---

    fun observeAnnouncements(): Flow<List<Announcement>> {
        val path = "announcements"
        return db.collection(path)
            .whereEqualTo("campusId", CAMPUS_ID_MEC)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Announcement::class.java, estimate)
                    .sortedWith(
                        compareByDescending<Announcement> { it.pinned }
                            .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                    )
            }
            .catch { error ->
                val root = unwrapFirestoreError(error)
                if (auth.currentUser != null) {
                    handleFirestoreError(root, OperationType.LIST, path)
                }
                throw root
            }
    }

    suspend fun postAnnouncement(
        title: String,
        body: String,
        category: String,
        department: String,
        authorName: String,
        authorRole: String,
        pinned: Boolean
    ): Result<Unit> = try {
        val uid = requireUserId()
        val cleanTitle = title.trim().take(140)
        val cleanBody = body.trim().take(2000)
        require(cleanTitle.length >= 2) { "Title must be at least 2 characters" }
        require(cleanBody.length >= 2) { "Announcement text must be at least 2 characters" }
        val safeCategory = if (category in ANNOUNCEMENT_CATEGORIES) category else "general"
        val docRef = db.collection("announcements").document()
        val payload = mapOf(
            "campusId" to CAMPUS_ID_MEC,
            "title" to cleanTitle,
            "body" to cleanBody,
            "category" to safeCategory,
            "department" to (if (department in MEC_DEPARTMENT_SCOPES) department else "ALL"),
            "authorId" to uid,
            "authorName" to authorName.trim().ifBlank { "MEC Faculty" }.take(80),
            "authorRole" to authorRole.trim().ifBlank { "Faculty" }.take(50),
            "pinned" to pinned,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        docRef.set(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "announcements")
        Result.failure(e)
    }

    suspend fun deleteAnnouncement(announcementId: String): Result<Unit> = try {
        requireUserId()
        require(announcementId.isNotBlank()) { "Announcement ID missing" }
        db.collection("announcements").document(announcementId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "announcements/$announcementId")
        Result.failure(e)
    }

    private fun currentShortTimestamp(): String {
        return SimpleDateFormat("dd MMM, h:mm a", Locale.getDefault()).format(Date())
    }
}
