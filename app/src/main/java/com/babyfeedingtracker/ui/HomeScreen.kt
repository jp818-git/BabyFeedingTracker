package com.babyfeedingtracker.ui

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.babyfeedingtracker.Fmt
import com.babyfeedingtracker.data.CustomEntry
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(onOpenSettings: () -> Unit, vm: HomeViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    var confirmSlot by remember { mutableStateOf<SlotUi?>(null) }
    var showAddEntry by remember { mutableStateOf(false) }
    var editEntry by remember { mutableStateOf<CustomEntry?>(null) }

    val onToggle: (SlotUi) -> Unit = { item ->
        if (item.status == SlotStatus.UPCOMING) confirmSlot = item   // ask before ticking a future feed
        else vm.setDone(item.slot, done = item.status != SlotStatus.DONE)
    }

    Scaffold(
        containerColor = scaffoldColor(),
        topBar = {
            TopAppBar(
                title = { Text("Feeding Tracker") },
                colors = appBarColors(),
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = "Settings")
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddEntry = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Add entry") }
            )
        }
    ) { padding ->
        val ui = state
        if (ui == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            BoxWithConstraints(Modifier.padding(padding).fillMaxSize()) {
                if (maxWidth >= 840.dp) {
                    // Tablet: next feeding on the left, schedule on the right
                    Row(Modifier.fillMaxSize()) {
                        Column(
                            Modifier.weight(1f).padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            PermissionBanners(ui.alertEnabled)
                            NextFeedingCard(ui) { vm.setDone(it.slot, true) }
                        }
                        ScheduleSection(ui, Modifier.weight(1f).fillMaxHeight(), onToggle) { editEntry = it }
                    }
                } else {
                    Column(Modifier.fillMaxSize()) {
                        Column(
                            Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            PermissionBanners(ui.alertEnabled)
                            NextFeedingCard(ui) { vm.setDone(it.slot, true) }
                        }
                        ScheduleSection(ui, Modifier.weight(1f).fillMaxWidth(), onToggle) { editEntry = it }
                    }
                }
            }
        }
    }

    confirmSlot?.let { item ->
        AlertDialog(
            onDismissRequest = { confirmSlot = null },
            title = { Text("Mark upcoming feed as done?") },
            text = { Text("This feed is scheduled for ${Fmt.time(item.slot.scheduledTime)}.") },
            confirmButton = {
                TextButton(onClick = { vm.setDone(item.slot, true); confirmSlot = null }) { Text("Mark done") }
            },
            dismissButton = { TextButton(onClick = { confirmSlot = null }) { Text("Cancel") } }
        )
    }

    if (showAddEntry) {
        val now = remember { LocalTime.now() }
        EntryDialog(
            title = "Add entry",
            initialMinutes = now.hour * 60 + now.minute,
            initialNote = "",
            initialReminder = false,
            onDismiss = { showAddEntry = false },
            onSave = { minutes, note, reminder ->
                vm.addEntry(minutes, note, reminder)
                showAddEntry = false
            }
        )
    }

    editEntry?.let { entry ->
        val time = remember(entry.id) { Instant.ofEpochMilli(entry.time).atZone(ZoneId.systemDefault()) }
        EntryDialog(
            title = "Edit entry",
            initialMinutes = time.hour * 60 + time.minute,
            initialNote = entry.note,
            initialReminder = entry.reminder,
            onDismiss = { editEntry = null },
            onSave = { minutes, note, reminder ->
                vm.updateEntry(entry, minutes, note, reminder)
                editEntry = null
            },
            onDelete = {
                vm.deleteEntry(entry)
                editEntry = null
            }
        )
    }
}

@Composable
private fun NextFeedingCard(ui: HomeUiState, onMarkDone: (SlotUi) -> Unit) {
    val image = rememberBackgroundBitmap(ui.backgroundStamp)
    val onImage = image != null
    val textColor = if (onImage) Color.White else Color.Unspecified
    val next = ui.next

    AppCard(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth()) {
            if (image != null) {
                // User's photo as the card background, darkened so the text stays readable
                Image(
                    bitmap = image,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.35f), Color.Black.copy(alpha = 0.68f))
                            )
                        )
                )
            }
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (next != null) {
                    val due = next.status == SlotStatus.DUE
                    val labelColor = when {
                        onImage && due -> Color(0xFFFFB4AB)
                        onImage -> Color(0xFFBBD6FF)
                        due -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.primary
                    }
                    Text(
                        if (due) "Feeding due now" else "Next feeding",
                        style = MaterialTheme.typography.titleMedium,
                        color = labelColor
                    )
                    Text(
                        Fmt.time(next.slot.scheduledTime),
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                    Text(
                        if (due) Fmt.overdue(ui.now - next.slot.scheduledTime)
                        else Fmt.countdown(next.slot.scheduledTime - ui.now),
                        style = MaterialTheme.typography.bodyLarge,
                        color = textColor
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { onMarkDone(next) }) { Text("Mark done") }
                } else {
                    Text(
                        if (ui.allDone) "All feeds done for today" else "No more feeds today",
                        style = MaterialTheme.typography.titleLarge,
                        color = textColor
                    )
                    Text(
                        "Next day starts at ${Fmt.time(ui.nextDayStart)}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = textColor
                    )
                }
            }
        }
    }
}

@Composable
private fun ScheduleSection(
    ui: HomeUiState,
    modifier: Modifier,
    onToggle: (SlotUi) -> Unit,
    onEditEntry: (CustomEntry) -> Unit
) {
    val listState = rememberLazyListState()
    val target = ui.rows.indexOfFirst { it is ScheduleRow.Slot && it.ui.slot.id == ui.next?.slot?.id }
        .coerceAtLeast(0)
    LaunchedEffect(ui.dayKey) { listState.scrollToItem(target) }

    Column(modifier) {
        Text(
            "Today's feedings",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
        LazyColumn(
            state = listState,
            // extra bottom space so the "Add entry" button never covers the last row
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(ui.rows, key = { it.key }) { row ->
                when (row) {
                    is ScheduleRow.Slot -> SlotCard(row.ui, onToggle)
                    is ScheduleRow.Entry -> EntryCard(row.entry) { onEditEntry(row.entry) }
                }
            }
        }
    }
}

@Composable
private fun SlotCard(item: SlotUi, onToggle: (SlotUi) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val container = when (item.status) {
        SlotStatus.DONE -> scheme.secondaryContainer
        SlotStatus.DUE -> scheme.primaryContainer
        SlotStatus.MISSED -> scheme.errorContainer
        SlotStatus.UPCOMING -> scheme.surfaceVariant
    }
    val statusText = when (item.status) {
        SlotStatus.DONE -> "Done at ${Fmt.time(item.slot.completedAt ?: item.slot.scheduledTime)}"
        SlotStatus.DUE -> "Due now"
        SlotStatus.MISSED -> "Missed"
        SlotStatus.UPCOMING -> if (item.adjusted) "Upcoming (adjusted)" else "Upcoming"
    }
    val done = item.status == SlotStatus.DONE

    AppCard(containerColor = container) {
        Row(
            Modifier
                .fillMaxWidth()
                .toggleable(value = done, role = Role.Checkbox, onValueChange = { onToggle(item) })
                .padding(start = 16.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(Fmt.time(item.slot.scheduledTime), style = MaterialTheme.typography.titleMedium)
                Text(statusText, style = MaterialTheme.typography.bodySmall)
            }
            Checkbox(checked = done, onCheckedChange = null)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EntryCard(entry: CustomEntry, onClick: () -> Unit) {
    AppCard(
        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
        onClick = onClick
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(Fmt.time(entry.time), style = MaterialTheme.typography.titleMedium)
                if (entry.reminder) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        Icons.Filled.Notifications,
                        contentDescription = "Daily reminder",
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                entry.note.ifBlank { "Custom entry" },
                style = MaterialTheme.typography.bodySmall,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PermissionBanners(alertEnabled: Boolean) {
    if (!alertEnabled) return
    val context = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        refresh++
        onPauseOrDispose {}
    }

    val notificationsGranted = remember(refresh) {
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }
    val exactAlarmOk = remember(refresh) {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
    }
    val maybeSilent = remember(refresh) {
        val audio = context.getSystemService(AudioManager::class.java)
        val nm = context.getSystemService(NotificationManager::class.java)
        val filter = nm.currentInterruptionFilter
        audio.getStreamVolume(AudioManager.STREAM_NOTIFICATION) == 0 ||
            (filter != NotificationManager.INTERRUPTION_FILTER_ALL &&
                filter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN)
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refresh++ }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!notificationsGranted) {
            Banner("Allow notifications so feeding alerts can ring.", "Allow") {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (!exactAlarmOk) {
            Banner("Allow exact alarms so alerts ring on time.", "Open settings") {
                context.startActivity(
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
                )
            }
        }
        if (maybeSilent) {
            Banner("Alert may be silent: notification volume is off or Do Not Disturb is on.", null) {}
        }
    }
}

@Composable
private fun Banner(text: String, action: String?, onAction: () -> Unit) {
    AppCard(containerColor = MaterialTheme.colorScheme.errorContainer) {
        Row(
            Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            if (action != null) TextButton(onClick = onAction) { Text(action) }
        }
    }
}
