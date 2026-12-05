package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CourseAttendance
import com.example.data.ExamResult
import com.example.data.KTU_GRADE_POINTS
import com.example.data.MEC_DEPARTMENTS
import com.example.data.MEC_SEMESTERS
import com.example.data.StudentProfile
import com.example.data.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import com.example.util.ExternalIntents
import com.example.viewmodel.MecHubViewModel
import java.util.Locale

@Composable
fun AcademicsScreen(
    profileState: UiState<StudentProfile>,
    coursesState: UiState<List<CourseAttendance>>,
    resultsState: UiState<List<ExamResult>>,
    onAddCourse: (code: String, name: String, dept: String, sem: String, faculty: String, attended: Long, total: Long, target: Long, linked: Boolean) -> Unit,
    onMarkPresent: (CourseAttendance) -> Unit,
    onMarkAbsent: (CourseAttendance) -> Unit,
    onSyncEzyGo: () -> Unit,
    onUpdateEzyGoId: (String) -> Unit,
    onDeleteCourse: (String) -> Unit,
    onAddExamResult: (sem: String, code: String, name: String, credits: Long, grade: String, internal: Long, external: Long, session: String, status: String) -> Unit,
    onDeleteExamResult: (String) -> Unit
) {
    val context = LocalContext.current
    val profile = (profileState as? UiState.Success)?.data
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Attendance (EzyGo), 1 = Exam Results
    var showAddCourse by remember { mutableStateOf(false) }
    var showAddResult by remember { mutableStateOf(false) }
    var showEzyGoIdDialog by remember { mutableStateOf(false) }
    var selectedSemFilter by remember { mutableStateOf("ALL") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header + Segmented Toggle
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text(
                text = "Academics",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "EzyGo-linked attendance & secure exam results",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.primary,
                        activeContentColor = Color.White,
                        inactiveContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier.testTag("academics_tab_attendance")
                ) {
                    Text("Attendance (EzyGo)")
                }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.primary,
                        activeContentColor = Color.White,
                        inactiveContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier.testTag("academics_tab_results")
                ) {
                    Text("Exam Results")
                }
            }
        }

        if (selectedTab == 0) {
            // --- ATTENDANCE (EZYGO LINKED) ---
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    EzyGoLinkBanner(
                        ezygoId = profile?.ezygoId.orEmpty(),
                        onOpenEzyGo = { ExternalIntents.openEzyGoApp(context) },
                        onSyncNow = onSyncEzyGo,
                        onEditId = { showEzyGoIdDialog = true }
                    )
                }

                item {
                    SectionHeader(
                        title = "Department Courses",
                        subtitle = "Track classes & stay above KTU ${profile?.targetAttendance ?: 75}% rule",
                        actionLabel = "Add Course",
                        onActionClick = { showAddCourse = true },
                        actionTestTag = "add_course_button"
                    )
                }

                when (coursesState) {
                    is UiState.Loading -> item {
                        Box(Modifier.fillMaxWidth().padding(28.dp), Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    is UiState.Error -> item {
                        EmptyStateCard(
                            icon = Icons.Rounded.EventAvailable,
                            title = "Could not load courses",
                            description = coursesState.message
                        )
                    }
                    is UiState.Success -> {
                        if (coursesState.data.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.EventAvailable,
                                    title = "No registered courses yet",
                                    description = "Add your MEC Kochi department courses to track live attendance and link them with the EzyGo app.",
                                    actionLabel = "Register First Course",
                                    onAction = { showAddCourse = true },
                                    actionTestTag = "empty_add_course_button"
                                )
                            }
                        } else {
                            items(coursesState.data, key = { it.id }) { course ->
                                CourseAttendanceCard(
                                    course = course,
                                    onPresent = { onMarkPresent(course) },
                                    onAbsent = { onMarkAbsent(course) },
                                    onDelete = { onDeleteCourse(course.id) }
                                )
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        } else {
            // --- SECURE EXAM RESULTS DASHBOARD ---
            val results = (resultsState as? UiState.Success)?.data.orEmpty()
            val cgpa = MecHubViewModel.calculateCgpa(results)
            val totalCredits = results.sumOf { it.credits }
            val semesterGpas = MecHubViewModel.calculateSemesterGpas(results)

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    // Secure Results Summary Hero
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary,
                                            MaterialTheme.colorScheme.secondary
                                        )
                                    )
                                )
                                .padding(20.dp)
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.VerifiedUser,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "PRIVATE EXAM VAULT",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.9f),
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Surface(
                                        onClick = { ExternalIntents.openUrl(context, "https://app.ktu.edu.in") },
                                        shape = RoundedCornerShape(999.dp),
                                        color = Color.White.copy(alpha = 0.2f),
                                        modifier = Modifier.testTag("open_ktu_portal_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "KTU Portal",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Icon(
                                                Icons.AutoMirrored.Rounded.OpenInNew,
                                                contentDescription = "Open KTU portal",
                                                tint = Color.White,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(14.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    Column {
                                        Text(
                                            text = if (results.isNotEmpty()) String.format(Locale.US, "%.2f", cgpa) else "--",
                                            style = MaterialTheme.typography.displaySmall,
                                            color = Color.White
                                        )
                                        Text(
                                            text = "Cumulative CGPA",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.85f)
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "$totalCredits Credits",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color.White
                                        )
                                        Text(
                                            text = "${results.size} Courses • ${semesterGpas.size} Sems",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.85f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    SectionHeader(
                        title = "Semester Results",
                        subtitle = "Encrypted per-account Firestore records",
                        actionLabel = "Add Result",
                        onActionClick = { showAddResult = true },
                        actionTestTag = "add_result_button"
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("ALL") + MEC_SEMESTERS) { sem ->
                            val sgpaInfo = semesterGpas.firstOrNull { it.semester == sem }
                            val label = if (sgpaInfo != null) {
                                "$sem (${String.format(Locale.US, "%.2f", sgpaInfo.sgpa)})"
                            } else sem
                            FilterChip(
                                selected = selectedSemFilter == sem,
                                onClick = { selectedSemFilter = sem },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = Color.White,
                                    containerColor = MaterialTheme.colorScheme.surface
                                )
                            )
                        }
                    }
                }

                when (resultsState) {
                    is UiState.Loading -> item {
                        Box(Modifier.fillMaxWidth().padding(28.dp), Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    is UiState.Error -> item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Assessment,
                            title = "Could not load exam results",
                            description = resultsState.message
                        )
                    }
                    is UiState.Success -> {
                        val filtered = results.filter { selectedSemFilter == "ALL" || it.semester == selectedSemFilter }
                        if (filtered.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.Assessment,
                                    title = "No exam results recorded",
                                    description = "Log your KTU semester grades here to calculate SGPA/CGPA and track academic progress securely.",
                                    actionLabel = "Add Exam Result",
                                    onAction = { showAddResult = true },
                                    actionTestTag = "empty_add_result_button"
                                )
                            }
                        } else {
                            items(filtered, key = { it.id }) { res ->
                                ExamResultCard(
                                    result = res,
                                    onDelete = { onDeleteExamResult(res.id) }
                                )
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    if (showAddCourse) {
        AddCourseDialog(
            defaultDept = profile?.department ?: "CSE",
            defaultSem = profile?.semester ?: "S5",
            defaultTarget = profile?.targetAttendance ?: 75L,
            onDismiss = { showAddCourse = false },
            onSubmit = { code, name, dept, sem, faculty, att, tot, target, linked ->
                onAddCourse(code, name, dept, sem, faculty, att, tot, target, linked)
                showAddCourse = false
            }
        )
    }

    if (showAddResult) {
        AddExamResultDialog(
            defaultSem = profile?.semester ?: "S5",
            onDismiss = { showAddResult = false },
            onSubmit = { sem, code, name, credits, grade, internal, external, session, status ->
                onAddExamResult(sem, code, name, credits, grade, internal, external, session, status)
                showAddResult = false
            }
        )
    }

    if (showEzyGoIdDialog) {
        var idInput by remember { mutableStateOf(profile?.ezygoId.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showEzyGoIdDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Link EzyGo Account ID") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Save your MEC Kochi EzyGo student ID / username for quick reference when syncing attendance.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = idInput,
                        onValueChange = { idInput = it.take(64) },
                        label = { Text("EzyGo ID (e.g. mdl23cs001)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateEzyGoId(idInput)
                    showEzyGoIdDialog = false
                }) { Text("Save ID") }
            },
            dismissButton = {
                TextButton(onClick = { showEzyGoIdDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun EzyGoLinkBanner(
    ezygoId: String,
    onOpenEzyGo: () -> Unit,
    onSyncNow: () -> Unit,
    onEditId: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Link,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "EzyGo Attendance Bridge",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (ezygoId.isNotBlank()) "ID: $ezygoId" else "Tap Link ID to save your EzyGo ID",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(onClick = onEditId) {
                    Text(if (ezygoId.isNotBlank()) "Edit ID" else "Link ID")
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onOpenEzyGo,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("open_ezygo_app_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open EzyGo")
                }
                OutlinedButton(
                    onClick = onSyncNow,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sync_ezygo_button")
                ) {
                    Icon(Icons.Rounded.Sync, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Mark Synced")
                }
            }
        }
    }
}

@Composable
private fun CourseAttendanceCard(
    course: CourseAttendance,
    onPresent: () -> Unit,
    onAbsent: () -> Unit,
    onDelete: () -> Unit
) {
    val pct = course.percentage
    val (statusColor, statusBg) = when {
        course.totalClasses == 0L -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.primaryContainer
        pct >= course.targetPercent -> StatusSuccess to StatusSuccessContainer
        pct >= course.targetPercent - 10 -> StatusWarning to StatusWarningContainer
        else -> StatusDanger to StatusDangerContainer
    }

    val advisorText = when {
        course.totalClasses == 0L -> "No classes logged yet"
        pct >= course.targetPercent -> {
            val skips = course.safeSkipsAvailable
            if (skips > 0) "Safe • Can skip $skips more ${if (skips == 1) "class" else "classes"}"
            else "On track • Don't miss the next class"
        }
        else -> {
            val needed = course.classesNeededForTarget
            "Attend next $needed ${if (needed == 1) "class" else "classes"} for ${course.targetPercent}%"
        }
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("course_card_${course.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = course.courseCode,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = "${course.department} • ${course.semester}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = course.courseName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (course.facultyName.isNotBlank()) {
                        Text(
                            text = course.facultyName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(12.dp), color = statusBg) {
                        Text(
                            text = if (course.totalClasses > 0) String.format(Locale.US, "%.1f%%", pct) else "--",
                            style = MaterialTheme.typography.titleMedium,
                            color = statusColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Remove course",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { (pct / 100.0).toFloat().coerceIn(0f, 1f) },
                color = statusColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${course.attendedClasses} / ${course.totalClasses} classes",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = advisorText,
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColor,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (course.lastSyncedLabel.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = course.lastSyncedLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onPresent,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StatusSuccessContainer,
                        contentColor = StatusSuccess
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.CheckCircle, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("+ Present")
                }
                Button(
                    onClick = onAbsent,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StatusDangerContainer,
                        contentColor = StatusDanger
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Close, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("+ Absent")
                }
            }
        }
    }
}

@Composable
private fun ExamResultCard(
    result: ExamResult,
    onDelete: () -> Unit
) {
    val gradeColor = when (result.grade) {
        "S", "A+", "A" -> StatusSuccess
        "B+", "B", "C+" -> MaterialTheme.colorScheme.primary
        "C", "D", "P" -> StatusWarning
        else -> StatusDanger
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("result_card_${result.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = gradeColor.copy(alpha = 0.14f),
                modifier = Modifier.size(54.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = result.grade,
                        style = MaterialTheme.typography.titleLarge,
                        color = gradeColor,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${result.gradePoint}",
                        style = MaterialTheme.typography.labelSmall,
                        color = gradeColor
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "${result.semester} • ${result.courseCode}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "• ${result.credits} cr",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = result.courseName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Int: ${result.internalMarks}/50 • Ext: ${result.externalMarks}/100" +
                        if (result.examSession.isNotBlank()) " • ${result.examSession}" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete result",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun AddCourseDialog(
    defaultDept: String,
    defaultSem: String,
    defaultTarget: Long,
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, String, String, Long, Long, Long, Boolean) -> Unit
) {
    var code by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var faculty by remember { mutableStateOf("") }
    var dept by remember { mutableStateOf(defaultDept) }
    var sem by remember { mutableStateOf(defaultSem) }
    var attended by remember { mutableStateOf("0") }
    var total by remember { mutableStateOf("0") }
    var target by remember { mutableStateOf(defaultTarget.toString()) }

    val attVal = attended.toLongOrNull() ?: 0L
    val totVal = total.toLongOrNull() ?: 0L
    val valid = code.trim().length >= 2 && name.trim().length >= 2 && attVal in 0..totVal

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Add Department Course") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.take(20) },
                    label = { Text("Course Code (e.g. CST301)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("course_code_input")
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(100) },
                    label = { Text("Course Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("course_name_input")
                )
                OutlinedTextField(
                    value = faculty,
                    onValueChange = { faculty = it.take(80) },
                    label = { Text("Faculty Name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = attended,
                        onValueChange = { attended = it.filter(Char::isDigit).take(4) },
                        label = { Text("Attended") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = total,
                        onValueChange = { total = it.filter(Char::isDigit).take(4) },
                        label = { Text("Total") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = target,
                        onValueChange = { target = it.filter(Char::isDigit).take(3) },
                        label = { Text("Min %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (attVal > totVal) {
                    Text(
                        text = "Attended cannot exceed total classes.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MEC_DEPARTMENTS) { d ->
                        FilterChip(selected = dept == d, onClick = { dept = d }, label = { Text(d) })
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MEC_SEMESTERS) { s ->
                        FilterChip(selected = sem == s, onClick = { sem = s }, label = { Text(s) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(
                        code, name, dept, sem, faculty,
                        attVal, totVal,
                        (target.toLongOrNull() ?: 75L).coerceIn(50L, 100L),
                        true
                    )
                },
                enabled = valid,
                modifier = Modifier.testTag("submit_course_button")
            ) {
                Icon(Icons.Rounded.Add, null, Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AddExamResultDialog(
    defaultSem: String,
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, Long, String, Long, Long, String, String) -> Unit
) {
    var sem by remember { mutableStateOf(defaultSem) }
    var code by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var credits by remember { mutableStateOf("4") }
    var grade by remember { mutableStateOf("A+") }
    var internal by remember { mutableStateOf("45") }
    var external by remember { mutableStateOf("85") }
    var session by remember { mutableStateOf("May 2026") }

    val valid = code.trim().length >= 2 && name.trim().length >= 2

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Add Exam Result") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MEC_SEMESTERS) { s ->
                        FilterChip(selected = sem == s, onClick = { sem = s }, label = { Text(s) })
                    }
                }
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.take(20) },
                    label = { Text("Course Code (e.g. CST302)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("result_code_input")
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(100) },
                    label = { Text("Course Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("result_name_input")
                )
                Text("KTU Grade", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(KTU_GRADE_POINTS.keys.toList()) { g ->
                        FilterChip(selected = grade == g, onClick = { grade = g }, label = { Text(g) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = credits,
                        onValueChange = { credits = it.filter(Char::isDigit).take(2) },
                        label = { Text("Credits") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = internal,
                        onValueChange = { internal = it.filter(Char::isDigit).take(2) },
                        label = { Text("Int /50") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = external,
                        onValueChange = { external = it.filter(Char::isDigit).take(3) },
                        label = { Text("Ext /100") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = session,
                    onValueChange = { session = it.take(40) },
                    label = { Text("Exam Session (e.g. May 2026)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(
                        sem,
                        code,
                        name,
                        (credits.toLongOrNull() ?: 4L).coerceIn(1L, 10L),
                        grade,
                        (internal.toLongOrNull() ?: 0L).coerceIn(0L, 50L),
                        (external.toLongOrNull() ?: 0L).coerceIn(0L, 100L),
                        session,
                        "published"
                    )
                },
                enabled = valid,
                modifier = Modifier.testTag("submit_result_button")
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
