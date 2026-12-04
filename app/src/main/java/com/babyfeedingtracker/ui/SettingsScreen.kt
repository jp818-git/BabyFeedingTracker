package com.babyfeedingtracker.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.babyfeedingtracker.Fmt
import com.babyfeedingtracker.alarm.Notifier
import com.babyfeedingtracker.data.SOUND_SILENT

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, vm: SettingsViewModel = viewModel()) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showTimePicker by remember { mutableStateOf(false) }
    var showIntervalPicker by remember { mutableStateOf(false) }
    var pendingRebuild by remember { mutableStateOf<(() -> Unit)?>(null) }

    val soundPicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val picked: Uri? = if (Build.VERSION.SDK_INT >= 33) {
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            // The system picker plays a preview while the user browses; null means "Silent".
            vm.setSound(picked?.toString() ?: SOUND_SILENT)
        }
    }

    // System photo picker: no storage permission needed.
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.setBackgroundImage(uri)
    }

    Scaffold(
        containerColor = scaffoldColor(),
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                colors = appBarColors(),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        val s = settings
        if (s != null) {
            val itemColors = ListItemDefaults.colors(containerColor = Color.Transparent)
            val disabledColors = ListItemDefaults.colors(
                containerColor = Color.Transparent,
                headlineColor = MaterialTheme.colorScheme.outline,
                supportingColor = MaterialTheme.colorScheme.outline
            )
            val panel = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            val background = rememberBackgroundBitmap(s.backgroundStamp)

            Column(
                Modifier
                    .padding(padding)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // ---- Schedule ----
                AppCard(containerColor = panel) {
                    ListItem(
                        headlineContent = { Text("Start time of the day") },
                        supportingContent = { Text(Fmt.minutesOfDay(s.startMinutes)) },
                        colors = itemColors,
                        modifier = Modifier.clickable { showTimePicker = true }
                    )
                    ListItem(
                        headlineContent = { Text("Feeding interval") },
                        supportingContent = { Text("Every ${Fmt.interval(s.intervalMinutes)}") },
                        colors = itemColors,
                        modifier = Modifier.clickable { showIntervalPicker = true }
                    )
                    HorizontalDivider()
                    ListItem(
                        headlineContent = { Text("Schedule from last feed") },
                        supportingContent = {
                            Text("Next feed = last completed feed + interval. Off keeps fixed times.")
                        },
                        trailingContent = {
                            Switch(checked = s.adaptive, onCheckedChange = { vm.setAdaptive(it) })
                        },
                        colors = itemColors,
                        modifier = Modifier.clickable { vm.setAdaptive(!s.adaptive) }
                    )
                }

                // ---- Alerts ----
                AppCard(containerColor = panel) {
                    ListItem(
                        headlineContent = { Text("Alert") },
                        supportingContent = { Text("Ring a sound at each feeding time and reminder") },
                        trailingContent = {
                            Switch(checked = s.alertEnabled, onCheckedChange = { vm.setAlertEnabled(it) })
                        },
                        colors = itemColors,
                        modifier = Modifier.clickable { vm.setAlertEnabled(!s.alertEnabled) }
                    )
                    ListItem(
                        headlineContent = { Text("Alert sound") },
                        supportingContent = { Text(soundTitle(context, s.soundUri)) },
                        colors = if (s.alertEnabled) itemColors else disabledColors,
                        modifier = Modifier.clickable(enabled = s.alertEnabled) {
                            val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
                                putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Alert sound")
                                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
                                putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Notifier.resolveSound(s.soundUri))
                            }
                            soundPicker.launch(intent)
                        }
                    )
                }

                // ---- Appearance ----
                AppCard(containerColor = panel) {
                    ListItem(
                        headlineContent = { Text("Glass theme") },
                        supportingContent = { Text("Frosted, translucent look") },
                        trailingContent = {
                            Switch(checked = s.glassTheme, onCheckedChange = { vm.setGlassTheme(it) })
                        },
                        colors = itemColors,
                        modifier = Modifier.clickable { vm.setGlassTheme(!s.glassTheme) }
                    )
                    HorizontalDivider()
                    ListItem(
                        headlineContent = { Text("Background image") },
                        supportingContent = {
                            Text(
                                if (background != null) "Shown behind the next-feeding card. Tap to change."
                                else "Choose a photo to show behind the next-feeding card."
                            )
                        },
                        trailingContent = {
                            if (background != null) {
                                Image(
                                    bitmap = background,
                                    contentDescription = "Current background image",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp))
                                )
                            }
                        },
                        colors = itemColors,
                        modifier = Modifier.clickable {
                            imagePicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    )
                    if (s.backgroundStamp != 0L) {
                        ListItem(
                            headlineContent = { Text("Remove background image") },
                            colors = itemColors,
                            modifier = Modifier.clickable { vm.clearBackgroundImage() }
                        )
                    }
                }
            }

            if (showTimePicker) {
                TimePickerDialog(
                    initialMinutes = s.startMinutes,
                    onDismiss = { showTimePicker = false },
                    onConfirm = { minutes ->
                        showTimePicker = false
                        if (minutes != s.startMinutes) pendingRebuild = { vm.setStartMinutes(minutes) }
                    }
                )
            }
            if (showIntervalPicker) {
                IntervalDialog(
                    selected = s.intervalMinutes,
                    onDismiss = { showIntervalPicker = false },
                    onSelect = { minutes ->
                        showIntervalPicker = false
                        if (minutes != s.intervalMinutes) pendingRebuild = { vm.setIntervalMinutes(minutes) }
                    }
                )
            }
        }
    }

    pendingRebuild?.let { apply ->
        AlertDialog(
            onDismissRequest = { pendingRebuild = null },
            title = { Text("Rebuild today's schedule?") },
            text = { Text("Today's schedule will be rebuilt. Completed feeds are kept.") },
            confirmButton = { TextButton(onClick = { apply(); pendingRebuild = null }) { Text("Rebuild") } },
            dismissButton = { TextButton(onClick = { pendingRebuild = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun soundTitle(context: Context, soundUri: String?): String = remember(soundUri) {
    when (soundUri) {
        null -> "System default"
        SOUND_SILENT -> "Silent"
        else -> runCatching {
            RingtoneManager.getRingtone(context, Uri.parse(soundUri))?.getTitle(context)
        }.getOrNull() ?: "Custom sound"
    }
}
