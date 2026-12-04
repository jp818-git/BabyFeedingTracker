package com.babyfeedingtracker.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.babyfeedingtracker.Fmt

@Composable
fun OnboardingScreen(onFinished: () -> Unit, vm: SettingsViewModel = viewModel()) {
    var startMinutes by remember { mutableIntStateOf(6 * 60) }
    var intervalMinutes by remember { mutableIntStateOf(120) }
    var showTime by remember { mutableStateOf(false) }
    var showInterval by remember { mutableStateOf(false) }
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    Scaffold(containerColor = scaffoldColor()) { padding ->
        Column(
            Modifier.padding(padding).padding(24.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Welcome", style = MaterialTheme.typography.headlineLarge)
            Text(
                "Set when your baby's day starts and how often to feed. " +
                    "You can change both later in Settings.",
                style = MaterialTheme.typography.bodyLarge
            )
            OutlinedButton(onClick = { showTime = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Day starts at ${Fmt.minutesOfDay(startMinutes)}")
            }
            OutlinedButton(onClick = { showInterval = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Feed every ${Fmt.interval(intervalMinutes)}")
            }
            if (Build.VERSION.SDK_INT >= 33) {
                OutlinedButton(
                    onClick = { notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Allow notifications for feeding alerts") }
            }
            Button(
                onClick = {
                    vm.finishOnboarding(startMinutes, intervalMinutes)
                    onFinished()
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Get started") }
        }
    }

    if (showTime) {
        TimePickerDialog(
            initialMinutes = startMinutes,
            onDismiss = { showTime = false },
            onConfirm = { startMinutes = it; showTime = false }
        )
    }
    if (showInterval) {
        IntervalDialog(
            selected = intervalMinutes,
            onDismiss = { showInterval = false },
            onSelect = { intervalMinutes = it; showInterval = false }
        )
    }
}
