package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.Beneficiary
import com.example.model.HouseholdCategory
import com.example.model.HouseholdItem
import com.example.model.MemberRole
import com.example.model.ModuleType
import com.example.model.TaskPriority
import com.example.model.TaskStatus
import com.example.model.UiState
import com.example.ui.components.FormSectionCard
import com.example.ui.components.MarkdownStepsView
import com.example.ui.components.MemberAvatarBadge
import com.example.ui.components.ModalOptionCard
import com.example.ui.components.OurHomeFormModal
import com.example.ui.components.OurHomeFormTextField
import com.example.ui.components.PriorityPill
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberGoldSoft
import com.example.ui.theme.CoralUrgent
import com.example.ui.theme.CoralUrgentContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.ForestTeal
import com.example.ui.theme.LavenderInk
import com.example.ui.theme.LavenderTint
import com.example.ui.theme.PeachInk
import com.example.ui.theme.SageInk
import com.example.ui.theme.SageTint
import com.example.ui.viewmodel.HouseholdViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)

@Composable
fun TaskDetailScreen(
    viewModel: HouseholdViewModel,
    itemId: String,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val items by viewModel.items.collectAsStateWithLifecycle()
    val members by viewModel.members.collectAsStateWithLifecycle()
    val beneficiaries by viewModel.beneficiaries.collectAsStateWithLifecycle()
    val role by viewModel.currentMemberRole.collectAsStateWithLifecycle()
    val aiDraftState by viewModel.aiMessageDraft.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val item = items.firstOrNull { it.id == itemId }
    val canWrite = role != MemberRole.READ_ONLY

    DisposableEffect(itemId) {
        onDispose { viewModel.clearMessageDraft() }
    }

    var showStatusMenu by remember { mutableStateOf(false) }
    var showReassignDialog by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    fun copyToClipboard(label: String, text: String) {
        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cb.setPrimaryClip(ClipData.newPlainText(label, text))
        viewModel.showMessage("$label copied to clipboard")
    }

    fun openUrl(rawUrl: String) {
        val normalized = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) {
            rawUrl
        } else {
            "https://$rawUrl"
        }
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(normalized)))
        }.onFailure {
            viewModel.showMessage("Could not open link: $normalized")
        }
    }

    fun dialPhone(phone: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
        }.onFailure {
            viewModel.showMessage("Unable to open dialer")
        }
    }

    fun sendMessage(phone: String?, email: String?, subject: String, body: String = "") {
        val intent = if (!phone.isNullOrBlank()) {
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$phone")).apply {
                putExtra("sms_body", body)
            }
        } else if (!email.isNullOrBlank()) {
            Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$email")).apply {
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
            }
        } else {
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
            }
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Send Message"))
        }.onFailure {
            viewModel.showMessage("No messaging app available")
        }
    }

    if (item == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Task not found or deleted", style = MaterialTheme.typography.titleMedium)
                Button(onClick = onNavigateBack) { Text("Back to Home") }
            }
        }
        return
    }

    val isWaitingOverdue = item.statusEnum == TaskStatus.WAITING_ON_REPLY &&
        (item.waitingSinceMillis ?: Long.MAX_VALUE) <= System.currentTimeMillis() - (72L * 3_600_000L)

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top App Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text("Task Details", style = MaterialTheme.typography.titleLarge)
                Row {
                    if (canWrite) {
                        IconButton(onClick = { showEditDialog = true }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit task")
                        }
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete task")
                        }
                    }
                }
            }

            // Priority & Title Header
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PriorityPill(item.priorityEnum)
                    StatusPill(item.statusEnum)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = item.categoryEnum.label,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                )
            }

            // Assignee + Beneficiary + Date row
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = canWrite) { showReassignDialog = true },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            MemberAvatarBadge(
                                name = item.assigneeName ?: item.beneficiaryName,
                                photoUrl = members.firstOrNull { it.userId == item.assigneeUid }?.photoUrl,
                                size = 34.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "For ${item.beneficiaryName} • ${item.providerName ?: item.categoryEnum.label}",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Assigned to: ${item.assigneeName ?: "Unassigned (Tap to assign)"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (canWrite) {
                            Icon(
                                Icons.Rounded.PersonOutline,
                                contentDescription = "Reassign",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    val dueLabel = item.dueDateMillis?.let {
                        SimpleDateFormat("EEE, d MMM yyyy • h:mm a", Locale.getDefault()).format(Date(it))
                    } ?: item.cutoffRule
                    if (!dueLabel.isNullOrBlank() || !item.recurrenceCadence.isNullOrBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Event,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            val parts = buildList {
                                if (!dueLabel.isNullOrBlank()) add(dueLabel)
                                if (!item.recurrenceCadence.isNullOrBlank()) {
                                    add(item.recurrenceCadence.lowercase().replaceFirstChar { it.uppercase() })
                                }
                            }.joinToString(" • ")
                            Text(
                                text = "$parts (${item.reminderLeadHours}h reminder)",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }

                    if (!item.contactName.isNullOrBlank()) {
                        Text(
                            text = "Contact: ${item.contactName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Values & Growth Habit Stepper
            if (item.moduleTypeEnum == ModuleType.VALUE) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = SageTint)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Goal Progress",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = SageInk
                            )
                            Text(
                                text = "${item.goalProgressCurrent} / ${item.goalProgressTarget}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = ForestTeal
                            )
                        }
                        LinearProgressIndicator(
                            progress = {
                                (item.goalProgressCurrent.toFloat() / item.goalProgressTarget.coerceAtLeast(1L).toFloat())
                                    .coerceIn(0f, 1f)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50)),
                            color = EmeraldSuccess,
                            trackColor = EmeraldContainer
                        )
                        if (canWrite) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { viewModel.incrementValueProgress(item, -1L) },
                                    enabled = item.goalProgressCurrent > 0L,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("-1")
                                }
                                Button(
                                    onClick = { viewModel.incrementValueProgress(item, 1L) },
                                    enabled = item.goalProgressCurrent < item.goalProgressTarget,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1.5f)
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Check in", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Log Check-In")
                                }
                            }
                        }
                    }
                }
            }

            // Completed Recurring Routine Renewal
            if (item.moduleTypeEnum == ModuleType.ROUTINE && item.statusEnum == TaskStatus.COMPLETED && canWrite) {
                Surface(
                    color = EmeraldContainer,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.EventRepeat, contentDescription = null, tint = EmeraldSuccess)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Cycle completed",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = EmeraldSuccess
                            )
                            Text(
                                text = "Roll forward to the next ${item.recurrenceCadence?.lowercase() ?: "scheduled"} cutoff.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Button(
                            onClick = { viewModel.advanceRoutineCycle(item) },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Next Cycle")
                        }
                    }
                }
            }

            // Intelligent Follow-Up Banner if >72h in Waiting On Reply
            if (isWaitingOverdue) {
                Surface(
                    color = CoralUrgentContainer,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = CoralUrgent)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Waiting >72 hours on reply",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = CoralUrgent
                            )
                        }
                        Text(
                            text = "Generate a polite follow-up script to send right away.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Button(
                            onClick = { viewModel.draftMessageForItem(item, isFollowUp = true) },
                            colors = ButtonDefaults.buttonColors(containerColor = CoralUrgent),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Draft Follow-Up Script")
                        }
                    }
                }
            }

            // 1-Tap Action Launchers
            if (!item.portalUrl.isNullOrBlank()) {
                Button(
                    onClick = { openUrl(item.portalUrl) },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ForestTeal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("open_portal_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Open Portal", style = MaterialTheme.typography.titleMedium)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!item.contactPhone.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = { dialPhone(item.contactPhone) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("call_contact_button")
                    ) {
                        Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Call")
                    }
                }
                OutlinedButton(
                    onClick = {
                        sendMessage(
                            phone = item.contactPhone,
                            email = item.contactEmail,
                            subject = item.title
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("message_contact_button")
                ) {
                    Icon(Icons.Rounded.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Message")
                }
            }

            // Execution Context (Vault Key, Reference Code, Step-by-Step Instructions)
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Execution Context",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        if (canWrite) {
                            TextButton(
                                onClick = { viewModel.autoEnrichItem(item) },
                                enabled = !isBusy
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isBusy) "Enriching..." else "AI Enrich")
                            }
                        }
                    }

                    if (!item.vaultTag.isNullOrBlank()) {
                        Surface(
                            onClick = { copyToClipboard("Vault key", item.vaultTag) },
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("copy_vault_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = ForestTeal)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Login / Vault Key", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(item.vaultTag, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                                }
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy vault key", modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    if (!item.referenceCode.isNullOrBlank()) {
                        Surface(
                            onClick = { copyToClipboard("Reference code", item.referenceCode) },
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("copy_reference_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Tag, contentDescription = null, tint = ForestTeal)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Reference Code", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(item.referenceCode, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                                }
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy reference code", modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Instructions",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        if (!item.instructionsMarkdown.isNullOrBlank()) {
                            MarkdownStepsView(markdown = item.instructionsMarkdown)
                        } else {
                            Text(
                                text = "No step-by-step instructions yet. Tap 'AI Enrich' above or edit to add handoff notes.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // One-Tap AI Message Drafter
            Surface(
                onClick = { viewModel.draftMessageForItem(item, isFollowUp = false) },
                color = LavenderTint,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_draft_message_button")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = LavenderInk)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Draft Message with AI",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = LavenderInk
                        )
                        Text(
                            text = "Write a polite text or email to ${item.providerName ?: item.contactName ?: "the provider"} in one tap.",
                            style = MaterialTheme.typography.bodySmall,
                            color = LavenderInk.copy(alpha = 0.8f)
                        )
                    }
                }
            }

            // Status Selector Pill Button
            Box(modifier = Modifier.fillMaxWidth()) {
                val (bg, fg) = when (item.statusEnum) {
                    TaskStatus.COMPLETED -> EmeraldContainer to EmeraldSuccess
                    TaskStatus.WAITING_ON_REPLY -> AmberGoldSoft to PeachInk
                    else -> SageTint to ForestTeal
                }
                Surface(
                    onClick = { if (canWrite) showStatusMenu = true },
                    color = bg,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("status_selector_button")
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = fg)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = item.statusEnum.label,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = fg
                        )
                    }
                }

                DropdownMenu(
                    expanded = showStatusMenu,
                    onDismissRequest = { showStatusMenu = false }
                ) {
                    TaskStatus.entries.forEach { st ->
                        DropdownMenuItem(
                            text = { Text(st.label) },
                            onClick = {
                                viewModel.updateItemStatus(item, st)
                                showStatusMenu = false
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    // AI Message Draft Modal
    aiDraftState?.let { state ->
        val drafted = (state as? UiState.Success)?.data
        OurHomeFormModal(
            title = "AI Drafted Message",
            subtitle = "Ready to copy or send to ${item.contactName ?: item.providerName ?: "provider"}",
            icon = Icons.Rounded.AutoAwesome,
            iconBg = LavenderTint,
            iconTint = LavenderInk,
            onDismiss = { viewModel.clearMessageDraft() },
            footer = {
                OutlinedButton(
                    onClick = { viewModel.clearMessageDraft() },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Close")
                }
                if (drafted != null) {
                    OutlinedButton(
                        onClick = {
                            copyToClipboard("Drafted message", drafted)
                            viewModel.clearMessageDraft()
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Copy")
                    }
                    Button(
                        onClick = {
                            sendMessage(item.contactPhone, item.contactEmail, item.title, drafted)
                            viewModel.clearMessageDraft()
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Send")
                    }
                }
            }
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.padding(16.dp)) {
                    when (state) {
                        UiState.Loading -> Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                            Text("Drafting polite message...", style = MaterialTheme.typography.bodyMedium)
                        }
                        is UiState.Error -> Text(state.message, color = MaterialTheme.colorScheme.error)
                        is UiState.Success -> Text(state.data, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }

    if (showReassignDialog) {
        OurHomeFormModal(
            title = "Reassign Task",
            subtitle = "Choose who takes ownership of \"${item.title}\"",
            icon = Icons.Rounded.PersonOutline,
            onDismiss = { showReassignDialog = false },
            footer = {
                OutlinedButton(
                    onClick = { showReassignDialog = false },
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
                title = "Unassigned",
                subtitle = "Leave open for anyone in the household to pick up",
                icon = Icons.Rounded.PersonOutline,
                selected = item.assigneeUid.isNullOrBlank(),
                onClick = {
                    viewModel.reassignItem(item, null)
                    showReassignDialog = false
                }
            )
            members.forEach { m ->
                ModalOptionCard(
                    title = m.displayName,
                    subtitle = m.roleEnum.label,
                    selected = item.assigneeUid == m.userId,
                    trailing = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MemberAvatarBadge(name = m.displayName, photoUrl = m.photoUrl, size = 32.dp)
                            if (item.assigneeUid == m.userId) {
                                Icon(
                                    Icons.Rounded.CheckCircle,
                                    contentDescription = "Assigned",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    },
                    onClick = {
                        viewModel.reassignItem(item, m)
                        showReassignDialog = false
                    }
                )
            }
        }
    }

    if (showEditDialog) {
        EditTaskDialog(
            initial = item,
            beneficiaries = beneficiaries,
            onDismiss = { showEditDialog = false },
            onSave = { updated ->
                viewModel.updateItemDetails(updated) { showEditDialog = false }
            }
        )
    }

    if (showDeleteConfirm) {
        OurHomeFormModal(
            title = "Delete Task?",
            subtitle = "This action cannot be undone",
            icon = Icons.Rounded.DeleteOutline,
            iconBg = CoralUrgentContainer,
            iconTint = CoralUrgent,
            onDismiss = { showDeleteConfirm = false },
            footer = {
                OutlinedButton(
                    onClick = { showDeleteConfirm = false },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteItem(item.id) { onNavigateBack() }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralUrgent),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Delete")
                }
            }
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Remove \"${item.title}\" permanently from your household?",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditTaskDialog(
    initial: HouseholdItem,
    beneficiaries: List<Beneficiary>,
    onDismiss: () -> Unit,
    onSave: (HouseholdItem) -> Unit
) {
    var title by remember { mutableStateOf(initial.title) }
    var moduleType by remember { mutableStateOf(initial.moduleTypeEnum) }
    var priority by remember { mutableStateOf(initial.priorityEnum) }
    var category by remember { mutableStateOf(initial.categoryEnum) }
    var beneficiaryName by remember { mutableStateOf(initial.beneficiaryName) }
    var dueDateMillis by remember { mutableStateOf(initial.dueDateMillis) }
    var leadHours by remember { mutableLongStateOf(initial.reminderLeadHours) }
    var recurrenceCadence by remember { mutableStateOf(initial.recurrenceCadence) }
    var goalTarget by remember { mutableLongStateOf(initial.goalProgressTarget.coerceAtLeast(1L)) }
    var cutoffRule by remember { mutableStateOf(initial.cutoffRule.orEmpty()) }
    var portalUrl by remember { mutableStateOf(initial.portalUrl.orEmpty()) }
    var contactName by remember { mutableStateOf(initial.contactName.orEmpty()) }
    var contactPhone by remember { mutableStateOf(initial.contactPhone.orEmpty()) }
    var contactEmail by remember { mutableStateOf(initial.contactEmail.orEmpty()) }
    var vaultTag by remember { mutableStateOf(initial.vaultTag.orEmpty()) }
    var referenceCode by remember { mutableStateOf(initial.referenceCode.orEmpty()) }
    var instructions by remember { mutableStateOf(initial.instructionsMarkdown.orEmpty()) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var pendingUtcDateMillis by remember { mutableStateOf<Long?>(null) }

    OurHomeFormModal(
        title = "Edit Execution Details",
        subtitle = "Update schedule, links, contacts, and handoff steps",
        icon = Icons.Rounded.Edit,
        iconBg = SageTint,
        iconTint = SageInk,
        onDismiss = onDismiss,
        footer = {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Text("Cancel")
            }
            Button(
                onClick = {
                    val matchedBen = beneficiaries.firstOrNull { it.name.equals(beneficiaryName, ignoreCase = true) }
                    onSave(
                        initial.copy(
                            moduleType = moduleType.name,
                            title = title.trim(),
                            priority = priority.name,
                            category = category.name,
                            beneficiaryId = matchedBen?.id ?: initial.beneficiaryId,
                            beneficiaryName = matchedBen?.name ?: beneficiaryName.ifBlank { "Whole Family" },
                            dueDateMillis = dueDateMillis,
                            reminderLeadHours = leadHours,
                            recurrenceCadence = if (moduleType == ModuleType.ROUTINE) (recurrenceCadence ?: "WEEKLY") else null,
                            goalProgressTarget = if (moduleType == ModuleType.VALUE) goalTarget else 1L,
                            cutoffRule = cutoffRule.trim().ifBlank { null },
                            portalUrl = portalUrl.trim().ifBlank { null },
                            contactName = contactName.trim().ifBlank { null },
                            contactPhone = contactPhone.trim().ifBlank { null },
                            contactEmail = contactEmail.trim().ifBlank { null },
                            vaultTag = vaultTag.trim().ifBlank { null },
                            referenceCode = referenceCode.trim().ifBlank { null },
                            instructionsMarkdown = instructions.trim().ifBlank { null }
                        )
                    )
                },
                enabled = title.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1.3f)
                    .height(48.dp)
            ) {
                Text("Save Changes")
            }
        }
    ) {
        FormSectionCard(title = "Task Basics", icon = Icons.Rounded.Tune) {
            OurHomeFormTextField(
                value = title,
                onValueChange = { title = it },
                label = "Title",
                placeholder = "What needs doing?"
            )
            Text("Module", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ModuleType.entries.forEach { m ->
                    FilterChip(
                        selected = moduleType == m,
                        onClick = {
                            moduleType = m
                            if (m == ModuleType.ROUTINE && recurrenceCadence.isNullOrBlank()) {
                                recurrenceCadence = "WEEKLY"
                            }
                        },
                        label = { Text(m.label) }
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
            if (beneficiaries.isNotEmpty()) {
                Text("Beneficiary", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    beneficiaries.forEach { b ->
                        FilterChip(
                            selected = beneficiaryName.equals(b.name, ignoreCase = true),
                            onClick = { beneficiaryName = b.name },
                            label = { Text(b.name) }
                        )
                    }
                }
            }
        }

        FormSectionCard(title = "Schedule & Reminders", icon = Icons.Rounded.Event) {
            if (moduleType == ModuleType.ROUTINE) {
                Text("Recurrence Cadence", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("DAILY", "WEEKLY", "MONTHLY", "QUARTERLY", "YEARLY").forEach { cad ->
                        FilterChip(
                            selected = recurrenceCadence == cad,
                            onClick = { recurrenceCadence = cad },
                            label = { Text(cad.lowercase().replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
            }
            if (moduleType == ModuleType.VALUE) {
                Text("Goal Target", style = MaterialTheme.typography.labelLarge)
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
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Rounded.Event,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    val dueTxt = dueDateMillis?.let {
                        SimpleDateFormat("EEE, d MMM • h:mm a", Locale.getDefault()).format(Date(it))
                    } ?: "No due date set"
                    Text(dueTxt, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = { showDatePicker = true }) { Text("Set Date") }
                    if (dueDateMillis != null) {
                        TextButton(onClick = { dueDateMillis = null }) { Text("Clear") }
                    }
                }
            }
            Text("Reminder Lead Time", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(1L, 2L, 6L, 24L).forEach { hrs ->
                    FilterChip(
                        selected = leadHours == hrs,
                        onClick = { leadHours = hrs },
                        label = { Text("${hrs}h prior") }
                    )
                }
            }
            OurHomeFormTextField(
                value = cutoffRule,
                onValueChange = { cutoffRule = it },
                label = "Cutoff / Recurrence Rule",
                placeholder = "e.g. Every Sunday 8:00 PM",
                leadingIcon = Icons.Rounded.EventRepeat
            )
        }

        FormSectionCard(title = "Execution & Contact Context", icon = Icons.Rounded.Link) {
            OurHomeFormTextField(
                value = portalUrl,
                onValueChange = { portalUrl = it },
                label = "Portal URL",
                placeholder = "https://...",
                leadingIcon = Icons.Rounded.Link
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OurHomeFormTextField(
                    value = vaultTag,
                    onValueChange = { vaultTag = it },
                    label = "Vault / Login Tag",
                    leadingIcon = Icons.Rounded.Lock,
                    modifier = Modifier.weight(1f)
                )
                OurHomeFormTextField(
                    value = referenceCode,
                    onValueChange = { referenceCode = it },
                    label = "Reference Code",
                    leadingIcon = Icons.Rounded.Tag,
                    modifier = Modifier.weight(1f)
                )
            }
            OurHomeFormTextField(
                value = contactName,
                onValueChange = { contactName = it },
                label = "Contact Person",
                leadingIcon = Icons.Rounded.PersonOutline
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OurHomeFormTextField(
                    value = contactPhone,
                    onValueChange = { contactPhone = it },
                    label = "Contact Phone",
                    leadingIcon = Icons.Rounded.Call,
                    modifier = Modifier.weight(1f)
                )
                OurHomeFormTextField(
                    value = contactEmail,
                    onValueChange = { contactEmail = it },
                    label = "Contact Email",
                    leadingIcon = Icons.Rounded.Email,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        FormSectionCard(title = "Step-by-Step Instructions", icon = Icons.Rounded.Description) {
            OurHomeFormTextField(
                value = instructions,
                onValueChange = { instructions = it },
                label = "Execution Steps (Markdown)",
                placeholder = "1. Log into portal\n2. Select slot\n3. Save confirmation",
                singleLine = false,
                minLines = 3,
                maxLines = 6
            )
        }
    }

    if (showDatePicker) {
        val dpState = rememberDatePickerState(initialSelectedDateMillis = dueDateMillis ?: System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingUtcDateMillis = dpState.selectedDateMillis ?: System.currentTimeMillis()
                        showDatePicker = false
                        showTimePicker = true
                    }
                ) { Text("Next: Time") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = dpState)
        }
    }

    if (showTimePicker) {
        val existingCal = Calendar.getInstance().apply { timeInMillis = dueDateMillis ?: System.currentTimeMillis() }
        val tpState = rememberTimePickerState(
            initialHour = existingCal.get(Calendar.HOUR_OF_DAY),
            initialMinute = existingCal.get(Calendar.MINUTE)
        )
        OurHomeFormModal(
            title = "Select Cutoff Time",
            subtitle = "Choose deadline time of day",
            icon = Icons.Rounded.Event,
            onDismiss = { showTimePicker = false },
            footer = {
                OutlinedButton(
                    onClick = { showTimePicker = false },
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
                            timeInMillis = pendingUtcDateMillis ?: System.currentTimeMillis()
                        }
                        val localCal = Calendar.getInstance().apply {
                            set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
                            set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
                            set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
                            set(Calendar.HOUR_OF_DAY, tpState.hour)
                            set(Calendar.MINUTE, tpState.minute)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        dueDateMillis = localCal.timeInMillis
                        showTimePicker = false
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
                TimePicker(state = tpState)
            }
        }
    }
}
