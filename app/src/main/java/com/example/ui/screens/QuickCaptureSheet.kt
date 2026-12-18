package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.ImageDecoder
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.Beneficiary
import com.example.model.HouseholdCategory
import com.example.model.HouseholdItem
import com.example.model.HouseholdMember
import com.example.model.ModuleType
import com.example.model.ParsedTaskDraft
import com.example.model.ProviderTemplate
import com.example.model.TaskPriority
import com.example.model.TaskStatus
import com.example.ui.components.ModalOptionCard
import com.example.ui.components.OurHomeFormModal
import com.example.ui.theme.CoralUrgent
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LavenderInk
import com.example.ui.theme.LavenderTint
import com.example.ui.theme.PeachInk
import com.example.ui.theme.PeachTint
import com.example.ui.theme.SageInk
import com.example.ui.theme.SageTint
import com.example.ui.theme.SkyMistInk
import com.example.ui.theme.SkyMistTint
import com.example.ui.viewmodel.AiTaskParseState
import com.example.ui.viewmodel.HouseholdViewModel
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun QuickCaptureScreen(
    viewModel: HouseholdViewModel,
    initialModule: ModuleType,
    preselectedProviderId: String? = null,
    onNavigateBack: () -> Unit,
    onOpenProviders: () -> Unit
) {
    val context = LocalContext.current
    val members by viewModel.members.collectAsStateWithLifecycle()
    val beneficiaries by viewModel.beneficiaries.collectAsStateWithLifecycle()
    val providers by viewModel.providers.collectAsStateWithLifecycle()
    val aiParseState by viewModel.aiParseState.collectAsStateWithLifecycle()
    val incomingShare by viewModel.incomingShare.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    // Core 2-field progressive disclosure state ("What" & "Who")
    var naturalLine by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var selectedAssigneeUid by remember { mutableStateOf<String?>(null) }
    var selectedAssigneeName by remember { mutableStateOf<String?>(null) }

    // Collapsible Execution Context Drawer
    var drawerExpanded by remember { mutableStateOf(preselectedProviderId != null) }
    var moduleType by remember { mutableStateOf(initialModule) }
    var priority by remember { mutableStateOf(TaskPriority.MEDIUM) }
    var category by remember { mutableStateOf(HouseholdCategory.GENERAL) }
    var beneficiaryName by remember { mutableStateOf("Whole Family") }
    var selectedProvider by remember { mutableStateOf<ProviderTemplate?>(null) }
    var cutoffRule by remember { mutableStateOf("") }
    var leadHours by remember { mutableLongStateOf(prefs.defaultLeadHours) }
    var portalUrl by remember { mutableStateOf("") }
    var contactName by remember { mutableStateOf("") }
    var contactPhone by remember { mutableStateOf("") }
    var contactEmail by remember { mutableStateOf("") }
    var vaultTag by remember { mutableStateOf("") }
    var referenceCode by remember { mutableStateOf("") }
    var instructionsMarkdown by remember { mutableStateOf("") }
    var parsedDueMillis by remember { mutableStateOf<Long?>(null) }
    var recurrenceCadence by remember { mutableStateOf<String?>(if (initialModule == ModuleType.ROUTINE) "WEEKLY" else null) }
    var goalTarget by remember { mutableLongStateOf(7L) }

    var showScanSourceDialog by remember { mutableStateOf(false) }
    var showProviderPickerDialog by remember { mutableStateOf(false) }
    var showDatePickerDialog by remember { mutableStateOf(false) }
    var showTimePickerDialog by remember { mutableStateOf(false) }
    var pendingPickedDateUtcMillis by remember { mutableStateOf<Long?>(null) }
    var editingMultiDraft by remember { mutableStateOf<ParsedTaskDraft?>(null) }
    var lastMirroredNaturalLine by remember { mutableStateOf("") }

    // Voice Recording state
    var isRecording by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var recordingStartedAtMs by remember { mutableLongStateOf(0L) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var voiceFile by remember { mutableStateOf<File?>(null) }
    var voiceError by remember { mutableStateOf<String?>(null) }

    // Camera capture URI
    var cameraUri by remember { mutableStateOf<Uri?>(null) }

    fun applyProvider(p: ProviderTemplate) {
        val previousDefaultTitle = selectedProvider?.let { "${it.name} task" }
        selectedProvider = p
        category = p.categoryEnum
        portalUrl = p.portalUrl.orEmpty()
        contactName = p.contactName.orEmpty()
        contactPhone = p.contactPhone.orEmpty()
        contactEmail = p.contactEmail.orEmpty()
        vaultTag = p.vaultTag.orEmpty()
        referenceCode = p.referenceCode.orEmpty()
        instructionsMarkdown = p.defaultInstructions.orEmpty()
        if (title.isBlank() || (previousDefaultTitle != null && title == previousDefaultTitle)) {
            title = "${p.name} task"
        }
        drawerExpanded = true
    }

    LaunchedEffect(preselectedProviderId, providers) {
        if (preselectedProviderId != null) {
            providers.firstOrNull { it.id == preselectedProviderId }?.let { applyProvider(it) }
        }
    }

    fun applyDraftToForm(d: ParsedTaskDraft) {
        title = d.title
        moduleType = d.moduleType
        priority = d.priority
        category = d.category
        beneficiaryName = d.beneficiaryName
        cutoffRule = d.cutoffRule.orEmpty()
        leadHours = d.reminderLeadHours
        parsedDueMillis = d.dueDateMillis
        recurrenceCadence = d.recurrenceCadence ?: if (d.moduleType == ModuleType.ROUTINE) "WEEKLY" else null
        portalUrl = d.portalUrl.orEmpty()
        contactName = d.contactName.orEmpty()
        contactPhone = d.contactPhone.orEmpty()
        contactEmail = d.contactEmail ?: incomingShare?.emailHints?.firstOrNull().orEmpty()
        vaultTag = d.vaultTag.orEmpty()
        referenceCode = d.referenceCode.orEmpty()
        instructionsMarkdown = d.instructionsMarkdown.orEmpty()

        val matchedMember = d.assigneeName?.let { name ->
            members.firstOrNull {
                it.displayName.equals(name, ignoreCase = true) ||
                    it.displayName.contains(name, ignoreCase = true)
            }
        }
        selectedAssigneeUid = matchedMember?.userId
        selectedAssigneeName = matchedMember?.displayName ?: d.assigneeName
        selectedProvider = d.providerName?.let { pName ->
            providers.firstOrNull { it.name.equals(pName, ignoreCase = true) }
        }
        drawerExpanded = true
    }

    LaunchedEffect(aiParseState) {
        when (val state = aiParseState) {
            is AiTaskParseState.SingleParsed -> applyDraftToForm(state.draft)
            is AiTaskParseState.MultiParsed -> {
                if (title == lastMirroredNaturalLine) {
                    title = ""
                }
            }
            else -> {}
        }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordingSeconds = 0
            while (isRecording) {
                delay(1000L)
                recordingSeconds += 1
            }
        }
    }

    LaunchedEffect(incomingShare?.id) {
        val share = incomingShare ?: return@LaunchedEffect
        val preview = share.previewSummary.take(1500)
        if (preview.isNotBlank()) {
            naturalLine = preview
        }
        if (title.isBlank() && !share.subject.isNullOrBlank()) {
            title = share.subject
        }
        if (contactEmail.isBlank() && share.emailHints.isNotEmpty()) {
            contactEmail = share.emailHints.first()
        }
        viewModel.parseIncomingShare(share)
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                recorder?.stop()
            }
            runCatching {
                recorder?.release()
            }
            recorder = null
            viewModel.resetAiParseState()
            viewModel.clearIncomingShare()
        }
    }

    fun startRecordingAudio() {
        voiceError = null
        val dir = File(context.cacheDir, "voice").apply { mkdirs() }
        val file = File(dir, "note_${System.currentTimeMillis()}.m4a")
        voiceFile = file
        try {
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setOutputFile(file.absolutePath)
            mr.prepare()
            mr.start()
            recorder = mr
            recordingStartedAtMs = System.currentTimeMillis()
            isRecording = true
        } catch (e: Exception) {
            voiceError = e.localizedMessage ?: "Microphone unavailable on this device."
            isRecording = false
        }
    }

    fun stopAndParseAudio() {
        val elapsedMs = System.currentTimeMillis() - recordingStartedAtMs
        try {
            runCatching { recorder?.stop() }
            runCatching { recorder?.release() }
            recorder = null
            isRecording = false
            if (elapsedMs < 400L) {
                voiceFile?.delete()
                voiceError = "Recording too short. Speak for at least 1 second before stopping."
                return
            }
            val bytes = voiceFile?.readBytes()
            if (bytes != null && bytes.isNotEmpty()) {
                viewModel.parseVoiceAudio(bytes, "audio/mp4")
            } else {
                voiceError = "No audio captured."
            }
        } catch (e: Exception) {
            voiceError = e.localizedMessage ?: "Failed to stop recording."
            isRecording = false
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startRecordingAudio()
        else voiceError = "Microphone permission is required for voice-to-task capture."
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris ->
        if (uris.isNotEmpty()) {
            runCatching {
                uris.mapNotNull { uri ->
                    runCatching {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
                        } else {
                            @Suppress("DEPRECATION")
                            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                        }
                    }.getOrNull()
                }
            }.onSuccess { bitmaps ->
                if (bitmaps.isNotEmpty()) {
                    viewModel.parseDocumentBitmaps(bitmaps)
                } else {
                    voiceError = "Could not decode the selected images."
                }
            }.onFailure {
                voiceError = it.localizedMessage ?: "Failed to read selected images"
            }
        }
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                if (bytes != null && bytes.isNotEmpty()) {
                    viewModel.parseDocumentPdf(bytes)
                }
            }.onFailure {
                voiceError = it.localizedMessage ?: "Failed to read PDF"
            }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = cameraUri
        if (success && uri != null) {
            runCatching {
                val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                viewModel.parseDocumentBitmaps(listOf(bmp))
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val dir = File(context.cacheDir, "captures").apply { mkdirs() }
            val file = File(dir, "doc_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            cameraUri = uri
            takePictureLauncher.launch(uri)
        } else {
            voiceError = "Camera permission denied. You can still pick a photo or PDF."
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = "Quick Capture",
                    style = MaterialTheme.typography.titleLarge
                )
                IconButton(
                    onClick = {
                        if (naturalLine.isNotBlank()) viewModel.parseNaturalLanguage(naturalLine)
                    },
                    enabled = naturalLine.isNotBlank()
                ) {
                    Icon(
                        Icons.Rounded.AutoAwesome,
                        contentDescription = "AI Parse",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "What do you need\nto remember?",
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Type, paste a list, speak, or scan — Smart Parse handles one or many.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }

            incomingShare?.let { share ->
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = SkyMistTint),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shared_email_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (share.pdfBytes != null || share.imageBitmap != null) {
                                Icons.Rounded.AttachFile
                            } else {
                                Icons.Rounded.Email
                            },
                            contentDescription = share.sourceLabel,
                            tint = SkyMistInk,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = share.sourceLabel,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = SkyMistInk
                            )
                            val detailLine = listOfNotNull(
                                share.subject?.takeIf { it.isNotBlank() },
                                share.attachmentName?.takeIf { it.isNotBlank() }?.let { "Attachment: $it" },
                                share.emailHints.firstOrNull()
                            ).joinToString(" • ").ifBlank { share.bodyText?.take(80).orEmpty() }
                            if (detailLine.isNotBlank()) {
                                Text(
                                    text = detailLine,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SkyMistInk.copy(alpha = 0.85f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(
                            onClick = { viewModel.clearIncomingShare() },
                            modifier = Modifier.testTag("dismiss_shared_intent_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss shared email banner",
                                tint = SkyMistInk
                            )
                        }
                    }
                }
            }

            // 1. Natural Language Single-Line AI Input
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = naturalLine,
                        onValueChange = { updated ->
                            naturalLine = updated
                            if (!drawerExpanded && !updated.contains('\n') && (title.isBlank() || title == lastMirroredNaturalLine)) {
                                title = updated
                                lastMirroredNaturalLine = updated
                            }
                        },
                        placeholder = { Text("e.g. Book Daniel's cello lesson Tuesday assigned to Sarah — or paste multiple tasks") },
                        singleLine = false,
                        minLines = 2,
                        maxLines = 6,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("natural_language_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                if (naturalLine.isNotBlank()) {
                                    viewModel.parseNaturalLanguage(naturalLine)
                                }
                            },
                            enabled = naturalLine.isNotBlank() && aiParseState !is AiTaskParseState.Loading,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("ai_parse_button")
                        ) {
                            if (aiParseState is AiTaskParseState.Loading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Parsing...")
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Smart Parse")
                            }
                        }

                        if (title.isNotBlank() || naturalLine.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    val finalTitle = title.ifBlank { naturalLine }.trim()
                                    val ben = beneficiaries.firstOrNull {
                                        it.name.equals(beneficiaryName, ignoreCase = true)
                                    }
                                    val item = HouseholdItem(
                                        moduleType = moduleType.name,
                                        title = finalTitle,
                                        status = TaskStatus.NOT_STARTED.name,
                                        priority = priority.name,
                                        category = category.name,
                                        assigneeUid = selectedAssigneeUid,
                                        assigneeName = selectedAssigneeName,
                                        beneficiaryId = ben?.id,
                                        beneficiaryName = beneficiaryName.ifBlank { "Whole Family" },
                                        providerId = selectedProvider?.id,
                                        providerName = selectedProvider?.name,
                                        dueDateMillis = parsedDueMillis,
                                        cutoffRule = cutoffRule.takeIf { it.isNotBlank() },
                                        reminderLeadHours = leadHours,
                                        recurrenceCadence = if (moduleType == ModuleType.ROUTINE) (recurrenceCadence ?: "WEEKLY") else null,
                                        goalProgressCurrent = 0L,
                                        goalProgressTarget = if (moduleType == ModuleType.VALUE) goalTarget else 1L,
                                        portalUrl = portalUrl.takeIf { it.isNotBlank() },
                                        contactName = contactName.takeIf { it.isNotBlank() },
                                        contactPhone = contactPhone.takeIf { it.isNotBlank() },
                                        contactEmail = contactEmail.takeIf { it.isNotBlank() },
                                        vaultTag = vaultTag.takeIf { it.isNotBlank() },
                                        referenceCode = referenceCode.takeIf { it.isNotBlank() },
                                        instructionsMarkdown = instructionsMarkdown.takeIf { it.isNotBlank() }
                                    )
                                    viewModel.createItem(item) { onNavigateBack() }
                                },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("quick_save_button")
                            ) {
                                Text("Add")
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = "or",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
            }

            // 4 Quick Capture Pastel Action Tiles (Voice, Scan Document, Use Template, Pick Provider)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CaptureActionTile(
                    title = if (isRecording) String.format(Locale.US, "Stop (%02d:%02d)", recordingSeconds / 60, recordingSeconds % 60) else "Voice Note",
                    icon = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                    bgColor = if (isRecording) CoralUrgent.copy(alpha = 0.18f) else LavenderTint,
                    inkColor = if (isRecording) CoralUrgent else LavenderInk,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("voice_capture_tile"),
                    onClick = {
                        if (isRecording) {
                            stopAndParseAudio()
                        } else {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) startRecordingAudio()
                            else audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                )
                CaptureActionTile(
                    title = "Scan Document",
                    icon = Icons.Rounded.CameraAlt,
                    bgColor = SageTint,
                    inkColor = SageInk,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("scan_document_tile"),
                    onClick = { showScanSourceDialog = true }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CaptureActionTile(
                    title = "Use Template",
                    icon = Icons.Rounded.Description,
                    bgColor = PeachTint,
                    inkColor = PeachInk,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("use_template_tile"),
                    onClick = { showProviderPickerDialog = true }
                )
                CaptureActionTile(
                    title = "Pick a Provider",
                    icon = Icons.Rounded.Business,
                    bgColor = SkyMistTint,
                    inkColor = SkyMistInk,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pick_provider_tile"),
                    onClick = onOpenProviders
                )
            }

            if (voiceError != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = voiceError!!,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            when (val parse = aiParseState) {
                is AiTaskParseState.Loading -> {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_parse_loading_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = parse.label,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
                is AiTaskParseState.SingleParsed -> {
                    Surface(
                        color = EmeraldContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Extracted 1 task (${parse.source.displayLabel}) — review & tap Save to OurHome.",
                                color = EmeraldSuccess,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                }
                is AiTaskParseState.Error -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = parse.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                is AiTaskParseState.MultiParsed -> {
                    MultiParsedTasksCard(
                        state = parse,
                        isBusy = isBusy,
                        onToggleSelect = { id -> viewModel.toggleDraftSelection(id) },
                        onToggleSelectAll = { viewModel.toggleSelectAllDrafts() },
                        onEditDraft = { draft -> editingMultiDraft = draft },
                        onRemoveDraft = { id -> viewModel.removeMultiParsedDraft(id) },
                        onDismissAll = { viewModel.resetAiParseState() },
                        onSaveSelected = {
                            viewModel.createItemsFromDrafts(
                                drafts = parse.selectedDrafts,
                                source = parse.source
                            ) {
                                onNavigateBack()
                            }
                        }
                    )
                }
                AiTaskParseState.Idle -> {}
            }

            // 2. Progressive Disclosure: 2 Core Fields (What & Who) + Collapsible Execution Context
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Task Essentials",
                        style = MaterialTheme.typography.titleMedium
                    )
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("What needs doing?") },
                        placeholder = { Text("e.g. Book cello lesson") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("capture_what_input")
                    )

                    Text("Who is responsible?", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedAssigneeUid == null,
                            onClick = {
                                selectedAssigneeUid = null
                                selectedAssigneeName = null
                            },
                            label = { Text("Unassigned") }
                        )
                        members.forEach { m ->
                            FilterChip(
                                selected = selectedAssigneeUid == m.userId,
                                onClick = {
                                    selectedAssigneeUid = m.userId
                                    selectedAssigneeName = m.displayName
                                },
                                label = { Text(m.displayName) }
                            )
                        }
                    }

                    // Collapsible Execution Details Drawer
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { drawerExpanded = !drawerExpanded }
                            .testTag("execution_drawer_toggle")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Execution Context & Details (Optional)",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Icon(
                                imageVector = if (drawerExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = "Toggle details"
                            )
                        }
                    }

                    AnimatedVisibility(visible = drawerExpanded) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Module", style = MaterialTheme.typography.labelLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ModuleType.entries.forEach { mod ->
                                    FilterChip(
                                        selected = moduleType == mod,
                                        onClick = {
                                            moduleType = mod
                                            if (mod == ModuleType.ROUTINE && recurrenceCadence == null) {
                                                recurrenceCadence = "WEEKLY"
                                            }
                                        },
                                        label = { Text(mod.label) }
                                    )
                                }
                            }

                            if (moduleType == ModuleType.ROUTINE) {
                                Text("Recurrence Cadence", style = MaterialTheme.typography.labelLarge)
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf("DAILY", "WEEKLY", "MONTHLY", "QUARTERLY", "YEARLY").forEach { cadence ->
                                        FilterChip(
                                            selected = recurrenceCadence == cadence,
                                            onClick = { recurrenceCadence = cadence },
                                            label = { Text(cadence.lowercase().replaceFirstChar { it.uppercase() }) }
                                        )
                                    }
                                }
                            }

                            if (moduleType == ModuleType.VALUE) {
                                Text("Goal Check-In Target", style = MaterialTheme.typography.labelLarge)
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(3L, 5L, 7L, 14L, 30L).forEach { target ->
                                        FilterChip(
                                            selected = goalTarget == target,
                                            onClick = { goalTarget = target },
                                            label = { Text("$target check-ins") }
                                        )
                                    }
                                }
                            }

                            Text("Due / Cutoff Date & Reminder", style = MaterialTheme.typography.labelLarge)
                            val dueSummary = parsedDueMillis?.let {
                                SimpleDateFormat("EEE, d MMM yyyy • h:mm a", Locale.getDefault()).format(Date(it))
                            } ?: "No specific date/time set"
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                Text(dueSummary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                if (parsedDueMillis != null) {
                                    TextButton(onClick = { parsedDueMillis = null }) { Text("Clear") }
                                }
                            }
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        val c = Calendar.getInstance().apply {
                                            set(Calendar.HOUR_OF_DAY, 18)
                                            set(Calendar.MINUTE, 0)
                                            set(Calendar.SECOND, 0)
                                        }
                                        parsedDueMillis = c.timeInMillis
                                    },
                                    label = { Text("Today 6 PM") }
                                )
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        val c = Calendar.getInstance().apply {
                                            add(Calendar.DAY_OF_YEAR, 1)
                                            set(Calendar.HOUR_OF_DAY, 9)
                                            set(Calendar.MINUTE, 0)
                                            set(Calendar.SECOND, 0)
                                        }
                                        parsedDueMillis = c.timeInMillis
                                    },
                                    label = { Text("Tomorrow 9 AM") }
                                )
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        val c = Calendar.getInstance().apply {
                                            val diff = (Calendar.SUNDAY - get(Calendar.DAY_OF_WEEK) + 7) % 7
                                            add(Calendar.DAY_OF_YEAR, if (diff == 0) 7 else diff)
                                            set(Calendar.HOUR_OF_DAY, 20)
                                            set(Calendar.MINUTE, 0)
                                            set(Calendar.SECOND, 0)
                                        }
                                        parsedDueMillis = c.timeInMillis
                                        if (cutoffRule.isBlank()) cutoffRule = "Every Sunday 8:00 PM"
                                    },
                                    label = { Text("Sunday 8 PM") }
                                )
                                FilterChip(
                                    selected = false,
                                    onClick = { showDatePickerDialog = true },
                                    label = { Text("Pick Date & Time") }
                                )
                            }

                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(1L, 2L, 6L, 24L).forEach { hrs ->
                                    FilterChip(
                                        selected = leadHours == hrs,
                                        onClick = { leadHours = hrs },
                                        label = { Text("Remind ${hrs}h prior") }
                                    )
                                }
                            }

                            Text("Beneficiary", style = MaterialTheme.typography.labelLarge)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                beneficiaries.forEach { ben ->
                                    FilterChip(
                                        selected = beneficiaryName.equals(ben.name, ignoreCase = true),
                                        onClick = { beneficiaryName = ben.name },
                                        label = { Text(ben.name) }
                                    )
                                }
                            }

                            Text("Priority", style = MaterialTheme.typography.labelLarge)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TaskPriority.entries.forEach { p ->
                                    FilterChip(
                                        selected = priority == p,
                                        onClick = { priority = p },
                                        label = { Text(p.label) }
                                    )
                                }
                            }

                            Text("Category", style = MaterialTheme.typography.labelLarge)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HouseholdCategory.entries.forEach { c ->
                                    FilterChip(
                                        selected = category == c,
                                        onClick = { category = c },
                                        label = { Text(c.label) }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = cutoffRule,
                                onValueChange = { cutoffRule = it },
                                label = { Text("Cutoff / Recurrence Rule") },
                                placeholder = { Text("e.g. Every Sunday 8:00 PM") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = portalUrl,
                                onValueChange = { portalUrl = it },
                                label = { Text("Portal URL") },
                                placeholder = { Text("https://...") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = contactName,
                                onValueChange = { contactName = it },
                                label = { Text("Contact / Provider Person Name") },
                                placeholder = { Text("e.g. Coach Sarah") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = vaultTag,
                                    onValueChange = { vaultTag = it },
                                    label = { Text("Vault / Login Tag") },
                                    placeholder = { Text("1Password > School") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = referenceCode,
                                    onValueChange = { referenceCode = it },
                                    label = { Text("Reference Code") },
                                    placeholder = { Text("MT-4827") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = contactPhone,
                                    onValueChange = { contactPhone = it },
                                    label = { Text("Contact Phone") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = contactEmail,
                                    onValueChange = { contactEmail = it },
                                    label = { Text("Contact Email") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            OutlinedTextField(
                                value = instructionsMarkdown,
                                onValueChange = { instructionsMarkdown = it },
                                label = { Text("Step-by-Step Instructions (Markdown)") },
                                placeholder = { Text("1. Log into portal\n2. Select slot\n3. Save confirmation") },
                                minLines = 3,
                                maxLines = 6,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val finalTitle = title.ifBlank { naturalLine }.trim()
                            if (finalTitle.isNotBlank()) {
                                val ben = beneficiaries.firstOrNull {
                                    it.name.equals(beneficiaryName, ignoreCase = true)
                                }
                                val item = HouseholdItem(
                                    moduleType = moduleType.name,
                                    title = finalTitle,
                                    status = TaskStatus.NOT_STARTED.name,
                                    priority = priority.name,
                                    category = category.name,
                                    assigneeUid = selectedAssigneeUid,
                                    assigneeName = selectedAssigneeName,
                                    beneficiaryId = ben?.id,
                                    beneficiaryName = beneficiaryName.ifBlank { "Whole Family" },
                                    providerId = selectedProvider?.id,
                                    providerName = selectedProvider?.name,
                                    dueDateMillis = parsedDueMillis,
                                    cutoffRule = cutoffRule.takeIf { it.isNotBlank() },
                                    reminderLeadHours = leadHours,
                                    recurrenceCadence = if (moduleType == ModuleType.ROUTINE) (recurrenceCadence ?: "WEEKLY") else null,
                                    goalProgressCurrent = 0L,
                                    goalProgressTarget = if (moduleType == ModuleType.VALUE) goalTarget else 1L,
                                    portalUrl = portalUrl.takeIf { it.isNotBlank() },
                                    contactName = contactName.takeIf { it.isNotBlank() },
                                    contactPhone = contactPhone.takeIf { it.isNotBlank() },
                                    contactEmail = contactEmail.takeIf { it.isNotBlank() },
                                    vaultTag = vaultTag.takeIf { it.isNotBlank() },
                                    referenceCode = referenceCode.takeIf { it.isNotBlank() },
                                    instructionsMarkdown = instructionsMarkdown.takeIf { it.isNotBlank() }
                                )
                                viewModel.createItem(item) { onNavigateBack() }
                            }
                        },
                        enabled = (title.isNotBlank() || naturalLine.isNotBlank()) && !isBusy,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("save_task_button")
                    ) {
                        Text("Save to OurHome")
                    }
                }
            }

            Image(
                painter = painterResource(id = R.drawable.img_quick_capture_hills_1797580650675),
                contentDescription = "Illustrated household hills",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp)
                    .clip(RoundedCornerShape(20.dp))
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showScanSourceDialog) {
        OurHomeFormModal(
            title = "Scan Document or Flyer",
            subtitle = "AI extracts single or multiple tasks, deadlines, and links",
            icon = Icons.Rounded.CameraAlt,
            iconBg = SageTint,
            iconTint = SageInk,
            onDismiss = { showScanSourceDialog = false },
            footer = {
                OutlinedButton(
                    onClick = { showScanSourceDialog = false },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Cancel")
                }
            }
        ) {
            ModalOptionCard(
                title = "Choose Photos / Screenshots",
                subtitle = "Select up to 5 flyers, schedules, or screenshots",
                icon = Icons.Rounded.PhotoLibrary,
                iconBg = SageTint,
                iconTint = SageInk,
                onClick = {
                    showScanSourceDialog = false
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
            )
            ModalOptionCard(
                title = "Take Camera Photo",
                subtitle = "Snap a paper letter, calendar, or permission slip",
                icon = Icons.Rounded.CameraAlt,
                iconBg = SkyMistTint,
                iconTint = SkyMistInk,
                onClick = {
                    showScanSourceDialog = false
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.CAMERA
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        val dir = File(context.cacheDir, "captures").apply { mkdirs() }
                        val file = File(dir, "doc_${System.currentTimeMillis()}.jpg")
                        val uri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            file
                        )
                        cameraUri = uri
                        takePictureLauncher.launch(uri)
                    } else {
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                }
            )
            ModalOptionCard(
                title = "Upload PDF Letter",
                subtitle = "Extract tasks and cutoffs from school or club PDFs",
                icon = Icons.Rounded.PictureAsPdf,
                iconBg = PeachTint,
                iconTint = PeachInk,
                onClick = {
                    showScanSourceDialog = false
                    pdfPickerLauncher.launch(arrayOf("application/pdf"))
                }
            )
        }
    }

    if (showProviderPickerDialog) {
        OurHomeFormModal(
            title = "Apply Provider Template",
            subtitle = "Auto-fill portal URLs, contacts, vault tags, and notes",
            icon = Icons.Rounded.Business,
            iconBg = PeachTint,
            iconTint = PeachInk,
            onDismiss = { showProviderPickerDialog = false },
            footer = {
                OutlinedButton(
                    onClick = { showProviderPickerDialog = false },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Close")
                }
            }
        ) {
            if (providers.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Business,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(30.dp)
                        )
                        Text(
                            text = "No saved provider templates yet",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Save a School, Club, or Teacher profile to pre-fill tasks in one tap.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            } else {
                providers.forEach { p ->
                    ModalOptionCard(
                        title = p.name,
                        subtitle = listOfNotNull(p.portalUrl, p.referenceCode)
                            .joinToString(" • ")
                            .ifBlank { p.categoryEnum.label },
                        icon = Icons.Rounded.Business,
                        iconBg = SkyMistTint,
                        iconTint = SkyMistInk,
                        selected = selectedProvider?.id == p.id,
                        onClick = {
                            applyProvider(p)
                            showProviderPickerDialog = false
                        }
                    )
                }
            }
        }
    }

    if (showDatePickerDialog) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = parsedDueMillis ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePickerDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingPickedDateUtcMillis = datePickerState.selectedDateMillis ?: System.currentTimeMillis()
                        showDatePickerDialog = false
                        showTimePickerDialog = true
                    }
                ) { Text("Next: Time") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePickerDialog = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePickerDialog) {
        val existingCal = Calendar.getInstance().apply {
            timeInMillis = parsedDueMillis ?: System.currentTimeMillis()
        }
        val timePickerState = rememberTimePickerState(
            initialHour = existingCal.get(Calendar.HOUR_OF_DAY),
            initialMinute = existingCal.get(Calendar.MINUTE)
        )
        OurHomeFormModal(
            title = "Select Cutoff / Due Time",
            subtitle = "Reminders fire ahead of this deadline",
            icon = Icons.Rounded.CalendarToday,
            onDismiss = { showTimePickerDialog = false },
            footer = {
                OutlinedButton(
                    onClick = { showTimePickerDialog = false },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                            timeInMillis = pendingPickedDateUtcMillis ?: System.currentTimeMillis()
                        }
                        val localCal = Calendar.getInstance().apply {
                            set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
                            set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
                            set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
                            set(Calendar.HOUR_OF_DAY, timePickerState.hour)
                            set(Calendar.MINUTE, timePickerState.minute)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        parsedDueMillis = localCal.timeInMillis
                        showTimePickerDialog = false
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.2f)
                        .height(48.dp)
                ) {
                    Text("Set Time")
                }
            }
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                TimePicker(state = timePickerState)
            }
        }
    }

    editingMultiDraft?.let { targetDraft ->
        EditParsedDraftDialog(
            draft = targetDraft,
            members = members,
            beneficiaries = beneficiaries,
            onDismiss = { editingMultiDraft = null },
            onSave = { updated ->
                viewModel.updateMultiParsedDraft(updated)
                editingMultiDraft = null
            }
        )
    }
}

@Composable
private fun CaptureActionTile(
    title: String,
    icon: ImageVector,
    bgColor: Color,
    inkColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = bgColor,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier.height(92.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = inkColor,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = inkColor
            )
        }
    }
}
