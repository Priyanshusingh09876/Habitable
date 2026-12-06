package edu.bu.cs501.habitable.ui.more

import androidx.compose.material.icons.filled.TableChart
import android.content.Intent
import androidx.compose.material3.Switch
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import edu.bu.cs501.habitable.domain.text.TextInput
import edu.bu.cs501.habitable.ui.components.fieldSupport
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.heading
import edu.bu.cs501.habitable.data.settings.SensorInterval
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import edu.bu.cs501.habitable.ui.components.rememberKeyboardDismisser
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import edu.bu.cs501.habitable.R
import edu.bu.cs501.habitable.data.sensor.BleSupport
import edu.bu.cs501.habitable.data.sensor.FoundSensor
import edu.bu.cs501.habitable.service.SensorForegroundService
import edu.bu.cs501.habitable.ui.components.ChipTone
import edu.bu.cs501.habitable.ui.components.IconTile
import edu.bu.cs501.habitable.ui.components.HeroHeader
import edu.bu.cs501.habitable.ui.components.HeroPill
import edu.bu.cs501.habitable.ui.components.SectionHeader
import edu.bu.cs501.habitable.ui.components.StatusChip
import edu.bu.cs501.habitable.ui.components.SurfaceCard
import edu.bu.cs501.habitable.ui.theme.HabitableBrushes
import edu.bu.cs501.habitable.ui.theme.HabitableColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun MoreScreen(viewModel: MoreViewModel, onEditApartment: () -> Unit, onStartOver: () -> Unit = {}) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    var email by rememberSaveable { mutableStateOf("") }
    // remember, not rememberSaveable: a password should not be written into saved instance state.
    var password by remember { mutableStateOf("") }
    var bleAddress by rememberSaveable { mutableStateOf("") }
    val dismissKeyboard = rememberKeyboardDismisser()
    val fieldShape = RoundedCornerShape(14.dp)

    // Thermometer picker: ask for the Bluetooth permissions, then scan and show what is nearby.
    var showPicker by rememberSaveable { mutableStateOf(false) }
    var showLogout by rememberSaveable { mutableStateOf(false) }
    var showStartOver by rememberSaveable { mutableStateOf(false) }
    if (showStartOver) {
        AlertDialog(
            onDismissRequest = { showStartOver = false },
            icon = { Icon(Icons.Filled.RestartAlt, contentDescription = null) },
            title = { Text("Start over?") },
            text = {
                Text(
                    "This deletes everything on this phone (apartment, landlord, readings, issues, photos and settings) " +
                        "and opens setup again, like a fresh install. It cannot be undone."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showStartOver = false
                        SensorForegroundService.stop(context)
                        viewModel.startOver(onStartOver)
                    },
                    modifier = Modifier.testTag("btn_start_over_confirm"),
                ) { Text("Delete and start over", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showStartOver = false }) { Text("Cancel") } },
        )
    }
    if (showLogout) {
        AlertDialog(
            onDismissRequest = { showLogout = false },
            icon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null) },
            title = { Text("Log out?") },
            text = {
                Text(
                    "Backup to the server stops until you sign in again. Your readings, issues and photos stay on this phone; " +
                        "anything not yet synced is uploaded after you sign back in."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogout = false
                        viewModel.signOut()
                    },
                    modifier = Modifier.testTag("btn_logout_confirm"),
                ) { Text("Log out", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showLogout = false }) { Text("Cancel") } },
        )
    }
    val openPicker = {
        val problem = BleSupport.problem(context)
        if (problem != null) viewModel.showMessage(problem)
        else {
            showPicker = true
            viewModel.startScan()
        }
    }
    val blePermissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { _ ->
        if (BleSupport.hasPermissions(context)) openPicker()
        else viewModel.showMessage("Habitable needs Nearby devices and precise Location to find the thermometer. Allow them in Settings > Apps > Habitable > Permissions.")
    }
    val findSensor = {
        if (BleSupport.hasPermissions(context)) openPicker() else blePermissions.launch(BleSupport.requiredPermissions())
    }

    if (showPicker) {
        SensorPickerDialog(
            scanning = state.scanning,
            found = state.found,
            onPick = {
                viewModel.chooseSensor(it)
                showPicker = false
                SensorForegroundService.stop(context) // a running service keeps its old sensor; restart it from Sensors
            },
            onRescan = { viewModel.startScan() },
            onDismiss = { viewModel.stopScan(); showPicker = false },
        )
    }

    LaunchedEffect(state.message) { state.message?.let { snackbar.showSnackbar(it); viewModel.clearMessage() } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        // The NavHost Scaffold already pads for the system bars; don't pad twice.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbar) { Snackbar(it, shape = RoundedCornerShape(14.dp), containerColor = HabitableColors.Navy) } },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HeroHeader(
                title = stringResource(R.string.more_title),
                eyebrow = "Settings",
                subtitle = "Apartment, sensor, sync and privacy",
                icon = Icons.Filled.Settings,
                footer = {
                    HeroPill(if (state.settings?.simulatedSensor != false) "Simulated" else "Bluetooth", "sensor")
                    HeroPill(if (state.settings?.authToken != null) "On" else "Off", "sync")
                },
            )

            // Apartment
            SectionHeader(stringResource(R.string.more_apartment))
            SurfaceCard(onClick = onEditApartment, contentPadding = PaddingValues(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(48.dp).background(HabitableBrushes.Night, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Apartment, contentDescription = null, tint = Color.White)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        val a = state.apartment
                        Text(
                            a?.let { listOf(it.address, it.unit).filter { s -> s.isNotBlank() }.joinToString(" · ") } ?: "Not set up",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            a?.let { "${it.city} · ${it.landlordName.ifBlank { "no landlord on file" }}" } ?: "Tap to add your apartment",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text("Edit", style = MaterialTheme.typography.labelLarge, color = HabitableColors.Heat)
                    Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = HabitableColors.Heat)
                }
            }

            // Sensor mode
            SectionHeader(stringResource(R.string.more_sensor_mode))
            SurfaceCard(contentPadding = PaddingValues(vertical = 6.dp)) {
                val simulated = state.settings?.simulatedSensor ?: true
                ModeRow(
                    Icons.Filled.Science, stringResource(R.string.more_sensor_mode_sim), "Replays a cold night · no hardware needed",
                    selected = simulated,
                ) { viewModel.setSimulated(true); SensorForegroundService.stop(context) }
                HorizontalDivider(Modifier.padding(start = 64.dp), color = MaterialTheme.colorScheme.outlineVariant)
                ModeRow(
                    Icons.Filled.Bluetooth, stringResource(R.string.more_sensor_mode_ble), "Govee H5075-style advertisements",
                    selected = !simulated,
                ) { viewModel.setSimulated(false); SensorForegroundService.stop(context) }
                if (!simulated) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val paired = state.settings?.bleAddress
                        if (paired != null) {
                            Text(
                                "Paired: ${state.settings?.bleName ?: "Thermometer"} · $paired",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.testTag("paired_sensor"),
                            )
                        } else {
                            Text(
                                "No thermometer paired yet. Until you pair one, Habitable keeps using the simulated sensor.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Button(
                            onClick = findSensor,
                            shape = fieldShape,
                            colors = ButtonDefaults.buttonColors(containerColor = HabitableColors.Navy),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_find_sensor"),
                        ) {
                            Icon(Icons.Filled.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (paired == null) "Find my thermometer" else "Pair a different thermometer")
                        }
                        val saveAddress = {
                            if (bleAddress.isNotBlank()) {
                                dismissKeyboard()
                                viewModel.setBleAddress(bleAddress)
                                SensorForegroundService.stop(context)
                            }
                        }
                        OutlinedTextField(
                            value = bleAddress,
                            // Addresses are hex with colons: upper-case as you type, no autocorrect.
                            onValueChange = { bleAddress = it.uppercase().filter { c -> c.isLetterOrDigit() || c == ':' }.take(17) },
                            label = { Text("Or type its address (A4:C1:38:…)") },
                            placeholder = { Text(paired ?: "A4:C1:38:12:34:56") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters,
                                autoCorrectEnabled = false,
                                keyboardType = KeyboardType.Ascii,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(onDone = { saveAddress() }),
                            shape = fieldShape,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        TextButton(onClick = saveAddress, enabled = bleAddress.isNotBlank()) {
                            Text("Save address", fontWeight = FontWeight.Bold)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            "Save a reading every",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.semantics { heading() },
                        )
                        val current = state.settings?.readingInterval ?: SensorInterval.DEFAULT
                        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SensorInterval.entries.forEach { option ->
                                FilterChip(
                                    selected = option == current,
                                    onClick = {
                                        if (option != current) {
                                            viewModel.setReadingInterval(option)
                                            // The running scan keeps its old interval; stop it so the next Start uses the new one.
                                            SensorForegroundService.stop(context)
                                        }
                                    },
                                    label = { Text(option.label) },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                        .semantics { role = Role.RadioButton; stateDescription = option.detail },
                                )
                            }
                        }
                        Text(
                            "${current.detail}. Less often means the phone wakes less and the battery lasts longer; " +
                                "a heat record only needs a few readings an hour. Changing this stops monitoring: tap Start again on Sensors.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        val demoTiming = state.settings?.demoTiming == true
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                                value = demoTiming,
                                role = Role.Switch,
                                onValueChange = { on ->
                                    viewModel.setDemoTiming(on)
                                    SensorForegroundService.stop(context) // the running scan keeps its old rule
                                },
                            ).testTag("switch_demo_timing"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Demo timing", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "Open the heat issue after 2 minutes below the limit instead of 2 hours. For testing and demos only; " +
                                        "the Sensors screen says when it is on. Changing it stops monitoring.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Switch(checked = demoTiming, onCheckedChange = null)
                        }
                    }
                }
            }

            // Sync
            SectionHeader(stringResource(R.string.more_sync))
            SurfaceCard {
                val s = state.settings
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(
                        if (s?.authToken != null) Icons.Filled.CloudDone else Icons.Filled.Sync,
                        HabitableColors.ColdInk, HabitableColors.ColdSoft, size = 40.dp,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (s?.authToken != null) "Signed in as ${s.userEmail}" else "Not signed in", style = MaterialTheme.typography.titleSmall)
                        Text(
                            s?.lastSyncMillis?.let { stringResource(R.string.more_last_sync, timeOf(it)) } ?: stringResource(R.string.more_never_synced),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (s?.authToken != null) StatusChip("Online", ChipTone.Good, dot = true)
                }
                Spacer(Modifier.height(12.dp))
                if (s?.authToken == null) {
                    OutlinedTextField(
                        value = email, onValueChange = { email = TextInput.noSpaces(it, TextInput.EMAIL) }, label = { Text("Email") }, singleLine = true, shape = fieldShape,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, autoCorrectEnabled = false, imeAction = ImeAction.Next),
                        supportingText = fieldSupport(null, email.length, TextInput.EMAIL),
                        modifier = Modifier.fillMaxWidth().testTag("field_signin_email"),
                    )
                    Spacer(Modifier.height(8.dp))
                    val canSignIn = !state.busy && email.contains('@') && password.length >= 8
                    val signIn = {
                        if (canSignIn) {
                            dismissKeyboard()
                            viewModel.signIn(email, password)
                        }
                    }
                    OutlinedTextField(
                        // Spaces are allowed in passwords; pasted line breaks are not.
                        value = password,
                        onValueChange = { password = TextInput.safeTake(it.filterNot { c -> c == '\n' || c == '\r' }, TextInput.PASSWORD) },
                        label = { Text("Password") }, singleLine = true, shape = fieldShape,
                        supportingText = fieldSupport(null, password.length, TextInput.PASSWORD),
                        visualTransformation = PasswordVisualTransformation(),
                        // Password keyboard (no suggestions, nothing remembered); Done signs in.
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { signIn() }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = signIn,
                        enabled = canSignIn,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = HabitableColors.Navy),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) { Text("Sign in or create account", fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
                    Spacer(Modifier.height(6.dp))
                    Text("Password must be at least 8 characters. Only readings and photo hashes are uploaded.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { viewModel.syncNow() },
                            enabled = !state.busy,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = HabitableColors.Navy),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        ) {
                            Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.more_sync_now), fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = { showLogout = true },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("btn_logout"),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp))
                            Text("Log out", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Privacy & about
            SectionHeader(stringResource(R.string.more_privacy))
            SurfaceCard {
                InfoRow(Icons.Filled.Security, HabitableColors.GoodInk, HabitableColors.GoodSoft, stringResource(R.string.more_privacy_body))
            }
            SectionHeader(stringResource(R.string.more_about))
            SurfaceCard {
                InfoRow(Icons.Filled.Info, HabitableColors.Navy, HabitableColors.Card, stringResource(R.string.more_about_body))
            }

            OutlinedButton(
                onClick = {
                    viewModel.exportCsv { uri ->
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/csv"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(Intent.EXTRA_SUBJECT, "Habitable temperature readings")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(send, "Share readings"))
                    }
                },
                enabled = !state.busy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp).heightIn(min = 52.dp).testTag("btn_export_csv"),
            ) {
                Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
                Text("Export all readings (CSV)")
            }
            OutlinedButton(
                onClick = { viewModel.clearDemoData() },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = HabitableColors.HeatInk),
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp).heightIn(min = 52.dp),
            ) {
                Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.more_clear_demo))
            }
            OutlinedButton(
                onClick = { showStartOver = true },
                enabled = !state.busy,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp).heightIn(min = 52.dp).testTag("btn_start_over"),
            ) {
                Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
                Text("Start over (show setup again)", textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** Lists the thermometers heard nearby with their live reading, so the user can recognise theirs. */
@Composable
private fun SensorPickerDialog(
    scanning: Boolean,
    found: List<FoundSensor>,
    onPick: (FoundSensor) -> Unit,
    onRescan: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Bluetooth, contentDescription = null) },
        title = { Text("Find my thermometer") },
        text = {
            Column(
                Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Keep the thermometer within a few metres. Tap yours: the temperature should match its screen.")
                if (scanning) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Looking for thermometers…", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (found.isEmpty() && !scanning) {
                    Text(
                        "No Govee H5075 found. Check that its screen is on (pull the battery tab), move closer, and scan again.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = HabitableColors.HeatInk,
                    )
                }
                found.forEach { sensor ->
                    SurfaceCard(onClick = { onPick(sensor) }, contentPadding = PaddingValues(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag("found_sensor")) {
                            Column(Modifier.weight(1f)) {
                                Text(sensor.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    sensor.address + (sensor.batteryPct?.let { " · battery $it%" } ?: ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(String.format(Locale.US, "%.1f°F", sensor.tempF), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(String.format(Locale.US, "%.0f%% humidity", sensor.humidityPct), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onRescan, enabled = !scanning) { Text("Scan again") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun ModeRow(icon: ImageVector, label: String, detail: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onSelect)
            .semantics { role = Role.RadioButton }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(
            icon,
            if (selected) Color.White else HabitableColors.Navy,
            if (selected) HabitableColors.Navy else HabitableColors.Card,
            size = 38.dp,
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.titleSmall)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        RadioButton(selected = selected, onClick = null, colors = RadioButtonDefaults.colors(selectedColor = HabitableColors.Heat))
    }
}

@Composable
private fun InfoRow(icon: ImageVector, tint: Color, bg: Color, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(Modifier.size(36.dp).background(bg, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}

private fun timeOf(millis: Long): String =
    DateTimeFormatter.ofPattern("MMM d, h:mm a").withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(millis))
