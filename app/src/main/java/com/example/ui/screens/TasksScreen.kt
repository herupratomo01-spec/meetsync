package com.example.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Task
import com.example.data.model.Team
import com.example.data.model.TeamMember
import com.example.utils.AppLanguage
import com.example.utils.LanguageStrings
import com.example.viewmodel.MeetSyncViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksScreen(
    viewModel: MeetSyncViewModel,
    activeTeam: Team,
    currentUserId: String,
    currentUserName: String,
    tasks: List<Task>,
    members: List<TeamMember>,
    language: AppLanguage
) {
    var showAddTaskDialog by remember { mutableStateOf(false) }
    var filterStatus by remember { mutableStateOf("ALL") }

    val filteredTasks = when (filterStatus) {
        "TODO" -> tasks.filter { it.status == "TODO" }
        "IN_PROGRESS" -> tasks.filter { it.status == "IN_PROGRESS" }
        "UNDER_REVIEW" -> tasks.filter { it.status == "UNDER_REVIEW" }
        "COMPLETED" -> tasks.filter { it.status == "COMPLETED" }
        else -> tasks
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = LanguageStrings.get("tasks_header", language),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${tasks.size} Tugas Tim",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Status Filter Tabs
            ScrollableTabRow(
                selectedTabIndex = when (filterStatus) {
                    "TODO" -> 1
                    "IN_PROGRESS" -> 2
                    "UNDER_REVIEW" -> 3
                    "COMPLETED" -> 4
                    else -> 0
                },
                edgePadding = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Tab(
                    selected = filterStatus == "ALL",
                    onClick = { filterStatus = "ALL" },
                    text = { Text("Semua (${tasks.size})") }
                )
                Tab(
                    selected = filterStatus == "TODO",
                    onClick = { filterStatus = "TODO" },
                    text = { Text("Akan Dikerjakan") }
                )
                Tab(
                    selected = filterStatus == "IN_PROGRESS",
                    onClick = { filterStatus = "IN_PROGRESS" },
                    text = { Text("Progres") }
                )
                Tab(
                    selected = filterStatus == "UNDER_REVIEW",
                    onClick = { filterStatus = "UNDER_REVIEW" },
                    text = { Text("Peninjauan") }
                )
                Tab(
                    selected = filterStatus == "COMPLETED",
                    onClick = { filterStatus = "COMPLETED" },
                    text = { Text("Selesai") }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (filteredTasks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Tidak ada tugas dengan status ini.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 80.dp)
                ) {
                    items(filteredTasks, key = { "task_${it.id}" }) { task ->
                        TaskProgressCard(
                            task = task,
                            language = language,
                            canDelete = task.createdByUid == currentUserId || activeTeam.ownerId == currentUserId,
                            onUpdateStatus = { newStatus, newProgress ->
                                viewModel.updateTaskStatus(task, newStatus, newProgress)
                            },
                            onDelete = { viewModel.deleteTask(task) }
                        )
                    }
                }
            }
        }

        // Floating Action Button to Add Task
        FloatingActionButton(
            onClick = { showAddTaskDialog = true },
            containerColor = MaterialTheme.colorScheme.secondary,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("fab_add_task")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(imageVector = Icons.Default.AddTask, contentDescription = "Bagi Tugas")
                Text("Bagi Tugas", fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showAddTaskDialog) {
        AddTaskModalDialog(
            members = members,
            defaultAssigneeName = currentUserName,
            onDismiss = { showAddTaskDialog = false },
            onConfirm = { newTask ->
                viewModel.addTask(newTask)
                showAddTaskDialog = false
            }
        )
    }
}

@Composable
fun TaskProgressCard(
    task: Task,
    language: AppLanguage,
    canDelete: Boolean = true,
    onUpdateStatus: (String, Int) -> Unit,
    onDelete: () -> Unit
) {
    val statusColor = when (task.status) {
        "COMPLETED" -> Color(0xFF10B981)
        "IN_PROGRESS" -> Color(0xFF3B82F6)
        "UNDER_REVIEW" -> Color(0xFFF59E0B)
        else -> Color(0xFF64748B)
    }

    val statusLabel = when (task.status) {
        "COMPLETED" -> LanguageStrings.get("status_completed", language)
        "IN_PROGRESS" -> LanguageStrings.get("status_in_progress", language)
        "UNDER_REVIEW" -> LanguageStrings.get("status_under_review", language)
        else -> LanguageStrings.get("status_todo", language)
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .testTag("task_card_${task.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = task.assigneeName.split(" ").mapNotNull { it.firstOrNull() }.take(2).joinToString(""),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }
                    Column {
                        Text(
                            text = task.assigneeName,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = task.assigneeRole,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    color = statusColor.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = task.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            if (task.description.isNotEmpty()) {
                Text(
                    text = task.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Transparent Progress Bar
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Progres Pekerjaan",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${task.progressPercentage}%",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = statusColor
                    )
                }

                LinearProgressIndicator(
                    progress = { task.progressPercentage / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = statusColor,
                    trackColor = statusColor.copy(alpha = 0.2f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Quick Progress Steppers
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = {
                            val p = (task.progressPercentage - 25).coerceAtLeast(0)
                            val s = if (p == 0) "TODO" else "IN_PROGRESS"
                            onUpdateStatus(s, p)
                        }
                    ) {
                        Icon(imageVector = Icons.Default.Remove, contentDescription = "Kurang Progres", modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = {
                            val p = (task.progressPercentage + 25).coerceAtMost(100)
                            val s = if (p == 100) "COMPLETED" else "IN_PROGRESS"
                            onUpdateStatus(s, p)
                        }
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = "Tambah Progres", modifier = Modifier.size(18.dp))
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (task.status != "COMPLETED") {
                        TextButton(
                            onClick = { onUpdateStatus("COMPLETED", 100) },
                            modifier = Modifier.testTag("btn_complete_task_${task.id}")
                        ) {
                            Text("Selesaikan", fontSize = 12.sp)
                        }
                    }

                    if (canDelete) {
                        IconButton(onClick = onDelete) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Hapus Tugas",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AddTaskModalDialog(
    members: List<TeamMember>,
    defaultAssigneeName: String = "",
    onDismiss: () -> Unit,
    onConfirm: (Task) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var assigneeName by remember {
        mutableStateOf(members.firstOrNull()?.displayName ?: defaultAssigneeName.ifBlank { "Anggota Tim" })
    }
    var assigneeRole by remember { mutableStateOf(members.firstOrNull()?.role ?: "Anggota Tim") }
    var priority by remember { mutableStateOf("HIGH") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Bagi Tugas Baru Ke Tim", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Judul Pekerjaan") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_task_title"),
                    singleLine = true
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Deskripsi / Target Pekerjaan") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = assigneeName,
                    onValueChange = { assigneeName = it },
                    label = { Text("Penanggung Jawab") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = assigneeRole,
                    onValueChange = { assigneeRole = it },
                    label = { Text("Peran / Jabatan") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onConfirm(
                            Task(
                                title = title,
                                description = description,
                                assigneeName = assigneeName,
                                assigneeRole = assigneeRole,
                                status = "TODO",
                                progressPercentage = 0,
                                dueDateMillis = System.currentTimeMillis() + 86400000L,
                                priority = priority,
                                sharedWithTeam = true
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("btn_save_task")
            ) {
                Text("Bagikan Tugas")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
