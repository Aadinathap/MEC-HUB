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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MEC_DEPARTMENT_SCOPES
import com.example.data.MEC_SEMESTERS
import com.example.data.StudentProfile
import com.example.data.StudyResource
import com.example.data.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.formatRelativeTimestamp
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoContainer
import com.example.util.ExternalIntents

@Composable
fun ResourcesScreen(
    profileState: UiState<StudentProfile>,
    resourcesState: UiState<List<StudyResource>>,
    currentUserId: String,
    isAdmin: Boolean,
    onAddResource: (type: String, title: String, desc: String, code: String, dept: String, sem: String, url: String, meta: String) -> Unit,
    onUpvote: (String) -> Unit,
    onDelete: (String) -> Unit
) {
    val context = LocalContext.current
    val profile = (profileState as? UiState.Success)?.data

    var typeFilter by remember { mutableStateOf("all") } // all | note | recording
    var deptFilter by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }
    var showShareDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SectionHeader(
                title = "Notes & Recorded Classes",
                subtitle = "Peer & faculty study hub for MEC Kochi",
                actionLabel = "Share",
                onActionClick = { showShareDialog = true },
                actionTestTag = "share_resource_button"
            )

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search course code, title, or topic…") },
                leadingIcon = {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(999.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("resources_search_input")
            )

            val types = listOf("all" to "All", "note" to "Notes", "recording" to "Recordings")
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                types.forEachIndexed { idx, (key, label) ->
                    SegmentedButton(
                        selected = typeFilter == key,
                        onClick = { typeFilter = key },
                        shape = SegmentedButtonDefaults.itemShape(idx, types.size),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = MaterialTheme.colorScheme.primary,
                            activeContentColor = Color.White,
                            inactiveContainerColor = MaterialTheme.colorScheme.surface
                        ),
                        modifier = Modifier.testTag("resource_type_$key")
                    ) {
                        Text(label)
                    }
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(MEC_DEPARTMENT_SCOPES) { dept ->
                    FilterChip(
                        selected = deptFilter == dept,
                        onClick = { deptFilter = dept },
                        label = { Text(dept) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (resourcesState) {
                is UiState.Loading -> item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> item {
                    EmptyStateCard(
                        icon = Icons.Rounded.MenuBook,
                        title = "Couldn't load resources",
                        description = resourcesState.message
                    )
                }
                is UiState.Success -> {
                    val q = searchQuery.trim().lowercase()
                    val filtered = resourcesState.data.filter { item ->
                        (typeFilter == "all" || item.resourceType == typeFilter) &&
                            (deptFilter == "ALL" || item.department == deptFilter || item.department == "ALL") &&
                            (q.isEmpty() || item.title.lowercase().contains(q) ||
                                item.courseCode.lowercase().contains(q) ||
                                item.description.lowercase().contains(q))
                    }
                    if (filtered.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.MenuBook,
                                title = "No study materials found",
                                description = "Share Google Drive lecture notes, PDFs, or YouTube recorded classes with MEC Kochi classmates.",
                                actionLabel = "Share Notes or Video",
                                onAction = { showShareDialog = true },
                                actionTestTag = "empty_share_resource_button"
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { resource ->
                            StudyResourceCard(
                                resource = resource,
                                canDelete = resource.authorId == currentUserId || isAdmin,
                                onOpen = { ExternalIntents.openUrl(context, resource.url) },
                                onUpvote = { onUpvote(resource.id) },
                                onDelete = { onDelete(resource.id) }
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showShareDialog) {
        ShareResourceDialog(
            defaultDept = profile?.department ?: "CSE",
            defaultSem = profile?.semester ?: "S5",
            onDismiss = { showShareDialog = false },
            onSubmit = { type, title, desc, code, dept, sem, url, meta ->
                onAddResource(type, title, desc, code, dept, sem, url, meta)
                showShareDialog = false
            }
        )
    }
}

@Composable
private fun StudyResourceCard(
    resource: StudyResource,
    canDelete: Boolean,
    onOpen: () -> Unit,
    onUpvote: () -> Unit,
    onDelete: () -> Unit
) {
    val isRecording = resource.resourceType == "recording"
    val badgeTint = if (isRecording) StatusInfo else MaterialTheme.colorScheme.primary
    val badgeBg = if (isRecording) StatusInfoContainer else MaterialTheme.colorScheme.primaryContainer

    Surface(
        onClick = onOpen,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("resource_card_${resource.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(shape = RoundedCornerShape(999.dp), color = badgeBg) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isRecording) Icons.Rounded.PlayCircle else Icons.Rounded.Description,
                                contentDescription = null,
                                tint = badgeTint,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (isRecording) "RECORDING" else "NOTES",
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeTint,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = "${resource.courseCode} • ${resource.department} ${resource.semester}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                if (canDelete) {
                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete resource",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = resource.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (resource.description.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = resource.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "By ${resource.authorName}" +
                            if (resource.durationOrPages.isNotBlank()) " • ${resource.durationOrPages}" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formatRelativeTimestamp(resource.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        onClick = onUpvote,
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier.testTag("upvote_resource_${resource.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.ThumbUp,
                                contentDescription = "Upvote resource",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "${resource.upvotes}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Surface(
                        onClick = onOpen,
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primary
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isRecording) "Watch" else "Open",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = "Open link",
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShareResourceDialog(
    defaultDept: String,
    defaultSem: String,
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, String, String, String, String, String) -> Unit
) {
    var resourceType by remember { mutableStateOf("note") }
    var title by remember { mutableStateOf("") }
    var courseCode by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("https://") }
    var meta by remember { mutableStateOf("") }
    var dept by remember { mutableStateOf(defaultDept) }
    var sem by remember { mutableStateOf(defaultSem) }

    val cleanUrl = url.trim()
    val valid = title.trim().length >= 2 &&
        courseCode.trim().length >= 2 &&
        (cleanUrl.startsWith("https://") || cleanUrl.startsWith("http://")) &&
        cleanUrl.length >= 10

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Share Study Material") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = resourceType == "note",
                        onClick = { resourceType = "note" },
                        shape = SegmentedButtonDefaults.itemShape(0, 2)
                    ) { Text("Notes / PDF") }
                    SegmentedButton(
                        selected = resourceType == "recording",
                        onClick = { resourceType = "recording" },
                        shape = SegmentedButtonDefaults.itemShape(1, 2)
                    ) { Text("Recorded Class") }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("resource_title_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = courseCode,
                        onValueChange = { courseCode = it.take(20) },
                        label = { Text("Code (e.g. CST302)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("resource_code_input")
                    )
                    OutlinedTextField(
                        value = meta,
                        onValueChange = { meta = it.take(32) },
                        label = { Text(if (resourceType == "recording") "Length (45m)" else "Pages (24 pgs)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it.take(1000) },
                    label = { Text("Drive / YouTube / PDF URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("resource_url_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(500) },
                    label = { Text("Topics covered (optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MEC_DEPARTMENT_SCOPES) { d ->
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
                onClick = { onSubmit(resourceType, title, description, courseCode, dept, sem, url, meta) },
                enabled = valid,
                modifier = Modifier.testTag("submit_resource_button")
            ) {
                Icon(Icons.Rounded.Add, null, Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Share")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
