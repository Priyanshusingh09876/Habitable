package edu.bu.cs501.habitable.ui.issuedetail

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import edu.bu.cs501.habitable.domain.text.TextInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import edu.bu.cs501.habitable.ui.components.rememberKeyboardDismisser
import android.content.ClipData
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import edu.bu.cs501.habitable.data.photos.PhotoStore
import edu.bu.cs501.habitable.domain.model.Photo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import edu.bu.cs501.habitable.R
import edu.bu.cs501.habitable.domain.model.IssueStatus
import edu.bu.cs501.habitable.domain.model.NextAction
import edu.bu.cs501.habitable.domain.model.TimelineEvent
import edu.bu.cs501.habitable.domain.model.TimelineEventType
import edu.bu.cs501.habitable.domain.usecase.IssueClock
import edu.bu.cs501.habitable.domain.usecase.NoticeTemplate
import edu.bu.cs501.habitable.domain.usecase.TimelineExport
import edu.bu.cs501.habitable.ui.components.CategoryBadge
import edu.bu.cs501.habitable.ui.components.ChipTone
import edu.bu.cs501.habitable.ui.components.EmptyState
import edu.bu.cs501.habitable.ui.components.EscalationSteps
import edu.bu.cs501.habitable.ui.components.SectionHeader
import edu.bu.cs501.habitable.ui.components.StatTile
import edu.bu.cs501.habitable.ui.components.StatusChip
import edu.bu.cs501.habitable.ui.components.SurfaceCard
import edu.bu.cs501.habitable.ui.components.palette
import edu.bu.cs501.habitable.ui.components.stepsDone
import edu.bu.cs501.habitable.ui.components.tone
import edu.bu.cs501.habitable.ui.theme.EvidenceFont
import edu.bu.cs501.habitable.ui.theme.HabitableColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IssueDetailScreen(
    viewModel: IssueDetailViewModel,
    onBack: () -> Unit,
    /** True when opened from the "Add photo" button on the No-heat notification: the camera opens once. */
    openCameraOnStart: Boolean = false,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // rememberSaveable so a half-typed note survives rotation.
    var note by rememberSaveable { mutableStateOf("") }
    val dismissKeyboard = rememberKeyboardDismisser()
    val saveNote = {
        if (note.isNotBlank()) {
            viewModel.addNote(note)
            note = ""
            dismissKeyboard()
        }
    }
    var showInspection by rememberSaveable { mutableStateOf(false) }
    var showCertified by rememberSaveable { mutableStateOf(false) }
    var caseNumber by rememberSaveable { mutableStateOf("") }

    // PDF export and photo results arrive as one-shot events from the ViewModel.
    val exporting by viewModel.exporting.collectAsStateWithLifecycle()
    val event by viewModel.event.collectAsStateWithLifecycle()
    // The packet being previewed; a path so it survives rotation.
    var previewPdfPath by rememberSaveable { mutableStateOf<String?>(null) }
    previewPdfPath?.let { path ->
        val file = File(path)
        PdfPreviewDialog(
            file = file,
            onShare = { sharePdf(context, viewModel.uriFor(file)) },
            onDismiss = { previewPdfPath = null },
        )
    }
    LaunchedEffect(event) {
        when (val e = event) {
            is IssueDetailEvent.PdfReady -> {
                // Show every page in the app first; the share sheet only previews page 1.
                previewPdfPath = e.file.absolutePath
                Toast.makeText(context, "Evidence packet ready: ${e.pages} " + if (e.pages == 1) "page" else "pages", Toast.LENGTH_SHORT).show()
                viewModel.eventShown()
            }
            is IssueDetailEvent.Message -> {
                Toast.makeText(context, e.text, Toast.LENGTH_LONG).show()
                viewModel.eventShown()
            }
            null -> Unit
        }
    }

    // Camera: the system camera app writes straight into a private file, so the app needs no
    // camera permission. The path is saved so a rotation while the camera is open does not lose it.
    var pendingPhotoPath by rememberSaveable { mutableStateOf<String?>(null) }
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        pendingPhotoPath?.let { viewModel.photoTaken(File(it), saved) }
        pendingPhotoPath = null
    }
    val takePhoto = {
        val file = viewModel.newCapture()
        pendingPhotoPath = file.path
        try {
            takePicture.launch(viewModel.uriFor(file))
        } catch (e: ActivityNotFoundException) {
            pendingPhotoPath = null
            Toast.makeText(context, "No camera app was found on this device", Toast.LENGTH_LONG).show()
        }
    }
    // From the notification's "Add photo" action: open the camera once, not again after rotation.
    var cameraOpenedFromAlert by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(openCameraOnStart, state) {
        if (openCameraOnStart && !cameraOpenedFromAlert && state is IssueDetailUiState.Loaded) {
            cameraOpenedFromAlert = true
            takePhoto()
        }
    }

    // Full-screen photo viewer (K7).
    var viewingPhotoId by rememberSaveable { mutableStateOf<Long?>(null) }

    // "Did you send it?" (K5): the email app cannot tell us whether Send was pressed, so the step
    // is logged only after the tenant confirms on return.
    var askedIfSent by rememberSaveable { mutableStateOf(false) }
    val emailLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        askedIfSent = true
    }
    if (askedIfSent) {
        AlertDialog(
            onDismissRequest = { askedIfSent = false },
            title = { Text("Did you send it?") },
            text = { Text("Habitable can't see your email app. Log this step only if you pressed Send.") },
            confirmButton = {
                TextButton(onClick = { askedIfSent = false; viewModel.advance() }, modifier = Modifier.testTag("btn_notice_sent")) {
                    Text("Yes, I sent it", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { askedIfSent = false }, modifier = Modifier.testTag("btn_notice_not_sent")) { Text("Not yet") }
            },
        )
    }

    if (showInspection) {
        InspectionDialog(
            onCall = {
                dialCity(context)
                viewModel.advance("Called Boston 311 (617-635-4500)")
                showInspection = false
            },
            onOnline = {
                openWeb(context, BOSTON_311_URL)
                viewModel.advance("Requested online at 311.boston.gov")
                showInspection = false
            },
            onAlreadyDone = {
                viewModel.advance()
                showInspection = false
            },
            onDismiss = { showInspection = false },
        )
    }
    if (showCertified) {
        CertifiedDialog(
            caseNumber = caseNumber,
            onCaseNumberChange = { caseNumber = TextInput.singleLine(it, TextInput.CASE_NUMBER) },
            onSave = {
                viewModel.advance(caseNumber.trim().takeIf { it.isNotEmpty() }?.let { "Case #$it" })
                caseNumber = ""
                showCertified = false
            },
            onDismiss = { showCertified = false },
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        // The NavHost Scaffold already pads for the system bars; don't pad twice.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("Issue", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back)) }
                },
                actions = {
                    val loaded = state as? IssueDetailUiState.Loaded
                    if (loaded != null) {
                        IconButton(
                            onClick = { shareTimeline(context, loaded) },
                            modifier = Modifier.testTag("btn_share_timeline"),
                        ) { Icon(Icons.Filled.Share, contentDescription = "Share timeline") }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                windowInsets = WindowInsets(0, 0, 0, 0),
            )
        }
    ) { padding ->
        when (val s = state) {
            IssueDetailUiState.Loading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = HabitableColors.Heat)
            }
            IssueDetailUiState.NotFound -> EmptyState("This issue no longer exists.", Modifier.padding(padding))
            is IssueDetailUiState.Loaded -> Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Header
                SurfaceCard(accent = s.issue.status.tone().palette().accent) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CategoryBadge(s.issue.category, size = 52.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(s.issue.title, style = MaterialTheme.typography.headlineSmall)
                            Text(
                                "${s.issue.category.label} · " + if (s.issue.openedAutomatically) stringResource(R.string.issue_opened_auto) else "reported by you",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusChip(s.issue.status.label, s.issue.status.tone(), Modifier.testTag("chip_status"), dot = true)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Opened ${timeOf(s.issue.openedAtMillis)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = EvidenceFont),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    // How long the tenant has waited, in calendar days.
                    val clock = IssueClock.summarize(s.issue, s.timeline, System.currentTimeMillis())
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag("issue_clock")) {
                        Icon(Icons.Filled.Schedule, contentDescription = null, tint = HabitableColors.Heat, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(IssueClock.label(clock), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    }
                    if (s.issue.description.isNotBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Text(s.issue.description, style = MaterialTheme.typography.bodyLarge)
                    }
                }

                // Evidence summary (heat issues with sensor data)
                if (s.violations.isNotEmpty()) {
                    val now = System.currentTimeMillis()
                    val hours = s.violations.sumOf { ((it.endedAtMillis ?: now) - it.startedAtMillis).coerceAtLeast(0L) } / 3_600_000.0
                    val lowest = s.violations.minOf { it.minTempF }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatTile(Icons.Filled.Timer, String.format(Locale.US, "%.0f h", hours), "below the legal limit", HabitableColors.Heat, Modifier.weight(1f))
                        StatTile(Icons.Filled.ArrowDownward, String.format(Locale.US, "%.1f°F", lowest), "lowest recorded", HabitableColors.Cold, Modifier.weight(1f))
                        StatTile(Icons.Filled.AcUnit, "${s.violations.size}", if (s.violations.size == 1) "cold period" else "cold periods", HabitableColors.Navy, Modifier.weight(1f))
                    }
                }

                // Escalation path
                SectionHeader("Escalation path")
                SurfaceCard {
                    EscalationStepper(s.issue.status)
                }

                // Next step + action
                if (s.nextAction != NextAction.NONE) {
                    SurfaceCard(containerColor = HabitableColors.Navy) {
                        Text(stringResource(R.string.issue_next_step).uppercase(), style = MaterialTheme.typography.labelMedium, color = HabitableColors.HeatBright)
                        Spacer(Modifier.height(4.dp))
                        Text(actionLabel(s.nextAction).removePrefix("Escalate → "), style = MaterialTheme.typography.titleLarge, color = Color.White)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            actionHelp(s.nextAction, s.apartment?.landlordName),
                            style = MaterialTheme.typography.bodyMedium,
                            color = HabitableColors.MistLight,
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = {
                                when (s.nextAction) {
                                    // Ask how the inspection was requested: call or Boston 311 online.
                                    NextAction.REQUEST_INSPECTION -> showInspection = true
                                    // Ask for the inspector's case number before logging it.
                                    NextAction.MARK_CERTIFIED -> showCertified = true
                                    else -> {
                                        // Notice and reminder steps open the tenant's email app with the letter filled in.
                                        // The step is logged only after "Did you send it?" on return.
                                        viewModel.letterFor(s)?.let { notice ->
                                            try {
                                                emailLauncher.launch(emailIntent(notice))
                                            } catch (e: ActivityNotFoundException) {
                                                emailLauncher.launch(Intent.createChooser(shareNoticeIntent(notice), "Send notice"))
                                            }
                                        }
                                    }
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = HabitableColors.Heat, contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("btn_advance"),
                        ) {
                            Icon(actionIcon(s.nextAction), contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(actionLabel(s.nextAction), fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (s.issue.status != IssueStatus.RESOLVED) {
                    OutlinedButton(
                        onClick = { viewModel.resolve() },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("btn_resolve"),
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = HabitableColors.Good, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.issue_action_resolve))
                    }
                }

                // Timeline
                SectionHeader("${stringResource(R.string.issue_timeline)} · ${s.timeline.size}")
                SurfaceCard {
                    if (s.timeline.isEmpty()) {
                        Text("No events yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    s.timeline.forEachIndexed { i, e -> TimelineRow(e, last = i == s.timeline.lastIndex) }
                }

                // Photos: fingerprinted at capture, shown with the time and the start of the hash.
                SectionHeader("Photos · ${s.photos.size}")
                SurfaceCard {
                    if (s.photos.isEmpty()) {
                        Text(
                            "No photos yet. Each photo gets a fingerprint the moment it is taken, so you can show later that it was not edited.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()).testTag("photo_row"),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            s.photos.forEach { photo ->
                                PhotoThumb(photo, viewModel.photoFile(photo), onOpen = { viewingPhotoId = photo.id })
                            }
                        }
                        s.photos.firstOrNull { it.id == viewingPhotoId }?.let { photo ->
                            PhotoViewer(photo, viewModel.photoFile(photo), timeOf(photo.takenAtMillis), onClose = { viewingPhotoId = null })
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = takePhoto,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("btn_add_photo"),
                    ) {
                        Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Add photo")
                    }
                }

                // One PDF for the landlord, legal aid or an inspector.
                Button(
                    onClick = { viewModel.exportPdf() },
                    enabled = !exporting,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = HabitableColors.Navy, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("btn_export_pdf"),
                ) {
                    if (exporting) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    } else {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(if (exporting) "Creating the PDF…" else "Export PDF evidence packet", fontWeight = FontWeight.Bold)
                }

                // Note
                SectionHeader("Add a note")
                SurfaceCard {
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = TextInput.multiLine(it, TextInput.NOTE) },
                        modifier = Modifier.fillMaxWidth().testTag("field_note"),
                        minLines = 2,
                        maxLines = 6,
                        // Notes are short, so the keyboard's Send key saves the note.
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { saveNote() }),
                        shape = RoundedCornerShape(14.dp),
                        label = { Text("e.g. Landlord replied: looking into it") },
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            TextInput.counterText(note.length, TextInput.NOTE) ?: "${note.length}/${TextInput.NOTE}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                        )
                        FilledTonalButton(onClick = saveNote, enabled = note.isNotBlank(), shape = RoundedCornerShape(12.dp)) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save note")
                        }
                    }
                }

                Text(
                    stringResource(R.string.not_legal_advice),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
                )
            }
        }
    }
}

/** A photo's thumbnail with when it was taken, the start of its fingerprint and whether the server has it. */
@Composable
private fun PhotoThumb(photo: Photo, file: File, onOpen: () -> Unit) {
    // Decoded off the main thread, small enough for a thumbnail.
    val bitmap by produceState<ImageBitmap?>(initialValue = null, photo.id) {
        value = withContext(Dispatchers.IO) { PhotoStore.decodeScaled(file, 360)?.asImageBitmap() }
    }
    Column(Modifier.width(132.dp)) {
        Box(
            Modifier
                .size(width = 132.dp, height = 100.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClickLabel = "Open photo full screen", onClick = onOpen)
                .background(HabitableColors.Card),
            contentAlignment = Alignment.Center,
        ) {
            val loaded = bitmap
            if (loaded != null) {
                Image(
                    bitmap = loaded,
                    contentDescription = "Photo taken ${timeOf(photo.takenAtMillis)}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(Icons.Filled.PhotoCamera, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(timeOf(photo.takenAtMillis), style = MaterialTheme.typography.labelSmall)
        Text(
            "${photo.shortHash}…",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = EvidenceFont),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            if (photo.anchoredAtMillis != null) "Fingerprint on server" else "Not synced yet",
            style = MaterialTheme.typography.labelSmall,
            color = if (photo.anchoredAtMillis != null) HabitableColors.GoodInk else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Hands the PDF packet to the share sheet; the receiving app may read just this one file. */
private fun sharePdf(context: Context, uri: Uri) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri("Habitable evidence packet", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        context.startActivity(Intent.createChooser(send, "Share evidence packet"))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "No app can open a PDF on this device", Toast.LENGTH_LONG).show()
    }
}

/** Shares the issue and its whole timeline as plain text (legal aid, an inspector, a friend). */
private fun shareTimeline(context: Context, s: IssueDetailUiState.Loaded) {
    val text = TimelineExport.build(s.issue, s.apartment, s.timeline, System.currentTimeMillis())
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Habitable record: ${s.issue.title}")
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(send, "Share timeline"))
}

private const val BOSTON_311_URL = "https://311.boston.gov"
/** Boston 311 from a mobile phone (dialling 3-1-1 also works inside Boston). */
private const val BOSTON_311_PHONE = "6176354500"

/** Opens the dialer with the number filled in. ACTION_DIAL needs no permission; the tenant presses Call. */
private fun dialCity(context: Context) {
    try {
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$BOSTON_311_PHONE")))
    } catch (_: ActivityNotFoundException) {
        openWeb(context, BOSTON_311_URL)
    }
}

private fun openWeb(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: ActivityNotFoundException) {
        // No browser: nothing to open. The step is still logged.
    }
}

@Composable
private fun InspectionDialog(
    onCall: () -> Unit,
    onOnline: () -> Unit,
    onAlreadyDone: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Search, contentDescription = null) },
        title = { Text("Request a city inspection") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("In Boston, Inspectional Services handles no-heat complaints through 311. Choose how you want to ask; we log it on your timeline.")
                Button(
                    onClick = onCall,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("btn_call_311"),
                ) {
                    Icon(Icons.Filled.Phone, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Call 311")
                }
                OutlinedButton(
                    onClick = onOnline,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("btn_online_311"),
                ) {
                    Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Report online (311.boston.gov)")
                }
            }
        },
        confirmButton = { TextButton(onClick = onAlreadyDone) { Text("I already asked") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun CertifiedDialog(
    caseNumber: String,
    onCaseNumberChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Gavel, contentDescription = null) },
        title = { Text("Inspector certified the violation") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Add the case or violation number from the inspection report, so your timeline points to the official record.")
                OutlinedTextField(
                    value = caseNumber,
                    onValueChange = onCaseNumberChange,
                    label = { Text("Case number (optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onSave() }),
                    modifier = Modifier.fillMaxWidth().testTag("field_case_number"),
                )
            }
        },
        confirmButton = { TextButton(onClick = onSave, modifier = Modifier.testTag("btn_save_certified")) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** The tenant's email app with the letter pre-filled. */
private fun emailIntent(notice: NoticeTemplate.Notice): Intent = Intent(Intent.ACTION_SENDTO).apply {
    data = Uri.parse("mailto:")
    if (notice.to.isNotBlank()) putExtra(Intent.EXTRA_EMAIL, arrayOf(notice.to))
    putExtra(Intent.EXTRA_SUBJECT, notice.subject)
    putExtra(Intent.EXTRA_TEXT, notice.body)
}

/** Fallback when no email app is installed: the share sheet with the same letter. */
private fun shareNoticeIntent(notice: NoticeTemplate.Notice): Intent = Intent(Intent.ACTION_SEND).apply {
    type = "text/plain"
    putExtra(Intent.EXTRA_SUBJECT, notice.subject)
    putExtra(Intent.EXTRA_TEXT, "To: ${notice.to}\n\n${notice.body}")
}

@Composable
private fun actionLabel(a: NextAction): String = when (a) {
    NextAction.SEND_NOTICE -> stringResource(R.string.issue_action_send_notice)
    NextAction.REQUEST_INSPECTION -> stringResource(R.string.issue_action_request_inspection)
    NextAction.MARK_CERTIFIED -> "Inspector certified the violation"
    NextAction.SEND_REMINDER -> stringResource(R.string.issue_action_reminder)
    NextAction.NONE -> ""
}

private fun actionHelp(a: NextAction, landlord: String?): String = when (a) {
    NextAction.SEND_NOTICE ->
        "Opens your email app with a dated letter to ${landlord?.ifBlank { null } ?: "your landlord"} that cites 105 CMR 410.180 and your sensor record. You review it and press Send."
    NextAction.REQUEST_INSPECTION ->
        "If the problem continues, ask the city to inspect (Boston: call 311 or Inspectional Services). Log it here once you have asked."
    NextAction.MARK_CERTIFIED ->
        "When the inspector cites the violation, record it here so your timeline shows the official finding."
    NextAction.SEND_REMINDER ->
        "Send the landlord a follow-up letter that refers to the certified violation."
    NextAction.NONE -> ""
}

private fun actionIcon(a: NextAction): ImageVector = when (a) {
    NextAction.SEND_NOTICE, NextAction.SEND_REMINDER -> Icons.AutoMirrored.Filled.Send
    NextAction.REQUEST_INSPECTION -> Icons.Filled.Search
    NextAction.MARK_CERTIFIED -> Icons.Filled.Gavel
    NextAction.NONE -> Icons.Filled.CheckCircle
}

/** Four circles joined by a line: Open → Notice → Inspection → Certified. */
@Composable
private fun EscalationStepper(status: IssueStatus) {
    val done = status.stepsDone()
    val resolved = status == IssueStatus.RESOLVED
    val accent = if (resolved) HabitableColors.Good else HabitableColors.Heat
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            EscalationSteps.forEachIndexed { i, _ ->
                val isDone = i < done
                val isCurrent = i == done - 1 && !resolved
                Box(
                    Modifier
                        .size(if (isCurrent) 30.dp else 26.dp)
                        .background(if (isDone) accent else MaterialTheme.colorScheme.surface, CircleShape)
                        .border(2.dp, if (isDone) accent else MaterialTheme.colorScheme.outlineVariant, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isDone && !isCurrent) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    } else {
                        Text(
                            "${i + 1}",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isDone) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (i < EscalationSteps.lastIndex) {
                    Box(
                        Modifier
                            .weight(1f)
                            .height(3.dp)
                            .padding(horizontal = 4.dp)
                            .background(if (i < done - 1) accent else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(2.dp))
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            EscalationSteps.forEachIndexed { i, label ->
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (i == done - 1) FontWeight.Bold else FontWeight.Normal,
                    color = if (i < done) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = when (i) {
                        0 -> TextAlign.Start
                        EscalationSteps.lastIndex -> TextAlign.End
                        else -> TextAlign.Center
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (resolved) {
            Spacer(Modifier.height(10.dp))
            StatusChip("Resolved — record kept", ChipTone.Good, icon = Icons.Filled.Verified)
        }
    }
}

private data class EventStyle(val icon: ImageVector, val color: Color, val label: String)

private fun TimelineEventType.style(): EventStyle = when (this) {
    TimelineEventType.SENSOR_VIOLATION_STARTED -> EventStyle(Icons.Filled.AcUnit, HabitableColors.Heat, "Below the limit")
    TimelineEventType.SENSOR_VIOLATION_ENDED -> EventStyle(Icons.Filled.Thermostat, HabitableColors.Good, "Back within the limit")
    TimelineEventType.PHOTO_ADDED -> EventStyle(Icons.Filled.PhotoCamera, HabitableColors.Cold, "Photo added")
    TimelineEventType.NOTICE_SENT -> EventStyle(Icons.Filled.Email, HabitableColors.Amber, "Notice sent")
    TimelineEventType.INSPECTION_REQUESTED -> EventStyle(Icons.Filled.Search, HabitableColors.Cold, "Inspection requested")
    TimelineEventType.VIOLATION_CERTIFIED -> EventStyle(Icons.Filled.Gavel, HabitableColors.Navy, "Violation certified")
    TimelineEventType.REMINDER_SENT -> EventStyle(Icons.Filled.Email, HabitableColors.Amber, "Reminder sent")
    TimelineEventType.LANDLORD_REPLY -> EventStyle(Icons.Filled.Email, HabitableColors.Good, "Landlord replied")
    TimelineEventType.NOTE -> EventStyle(Icons.Filled.Edit, HabitableColors.Muted, "Note")
    TimelineEventType.RESOLVED -> EventStyle(Icons.Filled.CheckCircle, HabitableColors.Good, "Resolved")
}

@Composable
private fun TimelineRow(e: TimelineEvent, last: Boolean) {
    val st = e.type.style()
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Column(Modifier.width(32.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(28.dp).background(st.color.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(st.icon, contentDescription = null, tint = st.color, modifier = Modifier.size(15.dp))
            }
            if (!last) {
                Box(
                    Modifier
                        .padding(vertical = 2.dp)
                        .width(2.dp)
                        .weight(1f)
                        .background(MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(1.dp))
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).padding(bottom = if (last) 0.dp else 16.dp, top = 3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(st.label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text(
                    timeOf(e.occurredAtMillis),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = EvidenceFont),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (e.note.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(e.note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun timeOf(millis: Long): String =
    DateTimeFormatter.ofPattern("MMM d · h:mm a").withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(millis))

