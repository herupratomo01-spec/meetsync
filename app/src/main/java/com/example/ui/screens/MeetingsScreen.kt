package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Meeting
import com.example.data.model.Team
import com.example.data.model.TeamMember
import com.example.utils.AppLanguage
import com.example.utils.LanguageStrings
import com.example.viewmodel.MeetSyncViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeetingsScreen(
    viewModel: MeetSyncViewModel,
    activeTeam: Team,
    currentUserId: String,
    meetings: List<Meeting>,
    members: List<TeamMember>,
    language: AppLanguage
) {
    val context = LocalContext.current
    var showAddDialog by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf("Semua") }

    val categories = listOf("Semua", "Sprint", "Strategy", "Client", "Sync", "Retrospective")

    val filteredMeetings = if (selectedCategory == "Semua") {
        meetings
    } else {
        meetings.filter { it.category.equals(selectedCategory, ignoreCase = true) }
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
                    text = LanguageStrings.get("meetings_header", language),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${filteredMeetings.size} Rapat",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Category Filter Pills
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(categories) { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { selectedCategory = category },
                        label = { Text(category) },
                        modifier = Modifier.testTag("chip_category_$category")
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (filteredMeetings.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Belum ada agenda rapat untuk kategori '$selectedCategory'.",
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
                    items(filteredMeetings, key = { "meeting_${it.id}" }) { meeting ->
                        MeetingItemCard(
                            meeting = meeting,
                            language = language,
                            canDelete = meeting.createdByUid == currentUserId || activeTeam.ownerId == currentUserId,
                            onSyncCalendar = { viewModel.syncMeetingToGoogleCalendar(context, meeting) },
                            onDelete = { viewModel.deleteMeeting(meeting) }
                        )
                    }
                }
            }
        }

        // Floating Action Button
        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("fab_add_meeting")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = "Tambah Rapat")
                Text("Rapat Baru", fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showAddDialog) {
        AddMeetingModalDialog(
            defaultAttendees = members.joinToString(", ") { it.displayName },
            onDismiss = { showAddDialog = false },
            onConfirm = { newMeeting ->
                viewModel.addMeeting(newMeeting)
                showAddDialog = false
            }
        )
    }
}

@Composable
fun AddMeetingModalDialog(
    defaultAttendees: String = "",
    onDismiss: () -> Unit,
    onConfirm: (Meeting) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var startTime by remember { mutableStateOf("10:00") }
    var endTime by remember { mutableStateOf("11:00") }
    var location by remember { mutableStateOf("Google Meet") }
    var category by remember { mutableStateOf("Sprint") }
    var priority by remember { mutableStateOf("HIGH") }
    var attendees by remember { mutableStateOf(defaultAttendees) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Tambah Agenda Rapat Baru", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Judul Rapat") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_meeting_title"),
                    singleLine = true
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Deskripsi Rapat") },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startTime,
                        onValueChange = { startTime = it },
                        label = { Text("Mulai") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = endTime,
                        onValueChange = { endTime = it },
                        label = { Text("Selesai") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }

                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Lokasi / Meet Link") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = attendees,
                    onValueChange = { attendees = it },
                    label = { Text("Peserta Rapat (Komma Separated)") },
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
                            Meeting(
                                title = title,
                                description = description,
                                dateMillis = System.currentTimeMillis(),
                                startTime = startTime,
                                endTime = endTime,
                                location = location,
                                category = category,
                                priority = priority,
                                attendeeNames = attendees
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("btn_save_meeting")
            ) {
                Text("Simpan Agenda")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
