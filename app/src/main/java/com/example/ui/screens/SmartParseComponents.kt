package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Beneficiary
import com.example.model.HouseholdCategory
import com.example.model.HouseholdMember
import com.example.model.ModuleType
import com.example.model.ParsedTaskDraft
import com.example.model.TaskPriority
import com.example.ui.components.FormSectionCard
import com.example.ui.components.OurHomeFormModal
import com.example.ui.components.OurHomeFormTextField
import com.example.ui.theme.CoralUrgent
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.SageInk
import com.example.ui.theme.SageTint
import com.example.ui.viewmodel.AiTaskParseState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MultiParsedTasksCard(
    state: AiTaskParseState.MultiParsed,
    isBusy: Boolean,
    onToggleSelect: (String) -> Unit,
    onToggleSelectAll: () -> Unit,
    onEditDraft: (ParsedTaskDraft) -> Unit,
    onRemoveDraft: (String) -> Unit,
    onDismissAll: () -> Unit,
    onSaveSelected: () -> Unit
) {
    val selectedCount = state.selectedDrafts.size
    val allSelected = selectedCount == state.drafts.size

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = SageTint),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("multi_parse_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = SageInk,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = state.source.badgeText,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = SageInk
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                TextButton(
                    onClick = onToggleSelectAll,
                    modifier = Modifier.testTag("select_all_drafts_button")
                ) {
                    Text(if (allSelected) "Clear All" else "Select All")
                }
                IconButton(
                    onClick = onDismissAll,
                    modifier = Modifier.testTag("dismiss_multi_parse_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss extracted tasks",
                        tint = SageInk
                    )
                }
            }

            Text(
                text = "Found ${state.drafts.size} tasks • $selectedCount selected",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = SageInk
            )

            state.drafts.forEachIndexed { index, draft ->
                val isSelected = draft.id in state.selectedIds
                MultiParsedDraftRow(
                    draft = draft,
                    index = index,
                    selected = isSelected,
                    onToggleSelect = { onToggleSelect(draft.id) },
                    onEdit = { onEditDraft(draft) },
                    onRemove = { onRemoveDraft(draft.id) }
                )
            }

            Button(
                onClick = onSaveSelected,
                enabled = selectedCount > 0 && !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_selected_drafts_button")
            ) {
                Text(
                    when (selectedCount) {
                        0 -> "Select at least 1 task"
                        1 -> "Add 1 Selected Task to OurHome"
                        else -> "Add $selectedCount Selected Tasks to OurHome"
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MultiParsedDraftRow(
    draft: ParsedTaskDraft,
    index: Int,
    selected: Boolean,
    onToggleSelect: () -> Unit,
    onEdit: () -> Unit,
    onRemove: () -> Unit
) {
    Surface(
        color = if (selected) {
            MaterialTheme.colorScheme.surface
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)
        },
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onToggleSelect)
            .testTag("parsed_draft_card_$index")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.Top
        ) {
            Checkbox(
                checked = selected,
                onCheckedChange = { onToggleSelect() },
                modifier = Modifier.testTag("draft_checkbox_$index")
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(top = 6.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = draft.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DraftTagPill(
                        text = draft.moduleType.label,
                        container = MaterialTheme.colorScheme.primaryContainer,
                        content = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    DraftTagPill(
                        text = draft.priority.label,
                        container = if (draft.priority == TaskPriority.URGENT || draft.priority == TaskPriority.HIGH) {
                            CoralUrgent.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        content = if (draft.priority == TaskPriority.URGENT || draft.priority == TaskPriority.HIGH) {
                            CoralUrgent
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    DraftTagPill(
                        text = draft.beneficiaryName,
                        container = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        content = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }

                val scheduleText = when {
                    !draft.cutoffRule.isNullOrBlank() -> draft.cutoffRule
                    draft.dueDateMillis != null -> SimpleDateFormat(
                        "EEE, d MMM • h:mm a",
                        Locale.getDefault()
                    ).format(Date(draft.dueDateMillis))
                    !draft.dueDateIsoOrLabel.isNullOrBlank() -> draft.dueDateIsoOrLabel
                    else -> null
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!draft.assigneeName.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = draft.assigneeName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (!scheduleText.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarToday,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = scheduleText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                val contextHints = listOfNotNull(
                    draft.portalUrl?.let { "Portal" },
                    (draft.contactName ?: draft.contactEmail ?: draft.contactPhone)?.let { "Contact" },
                    draft.referenceCode?.let { "Ref: $it" },
                    draft.vaultTag?.let { "Vault" }
                )
                if (contextHints.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = EmeraldSuccess
                        )
                        Text(
                            text = contextHints.joinToString(" • "),
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldSuccess,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("edit_draft_button_$index")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit task ${draft.title}",
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.testTag("remove_draft_button_$index")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Remove task ${draft.title}",
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun DraftTagPill(
    text: String,
    container: androidx.compose.ui.graphics.Color,
    content: androidx.compose.ui.graphics.Color
) {
    Surface(
        color = container,
        shape = RoundedCornerShape(999.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = content,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditParsedDraftDialog(
    draft: ParsedTaskDraft,
    members: List<HouseholdMember>,
    beneficiaries: List<Beneficiary>,
    onDismiss: () -> Unit,
    onSave: (ParsedTaskDraft) -> Unit
) {
    var title by remember(draft.id) { mutableStateOf(draft.title) }
    var moduleType by remember(draft.id) { mutableStateOf(draft.moduleType) }
    var priority by remember(draft.id) { mutableStateOf(draft.priority) }
    var category by remember(draft.id) { mutableStateOf(draft.category) }
    var assigneeName by remember(draft.id) { mutableStateOf(draft.assigneeName) }
    var beneficiaryName by remember(draft.id) { mutableStateOf(draft.beneficiaryName) }
    var cutoffRule by remember(draft.id) { mutableStateOf(draft.cutoffRule.orEmpty()) }
    var portalUrl by remember(draft.id) { mutableStateOf(draft.portalUrl.orEmpty()) }
    var contactName by remember(draft.id) { mutableStateOf(draft.contactName.orEmpty()) }
    var contactEmail by remember(draft.id) { mutableStateOf(draft.contactEmail.orEmpty()) }
    var referenceCode by remember(draft.id) { mutableStateOf(draft.referenceCode.orEmpty()) }
    var instructions by remember(draft.id) { mutableStateOf(draft.instructionsMarkdown.orEmpty()) }

    OurHomeFormModal(
        title = "Edit Extracted Task",
        subtitle = "Adjust details before saving to your household",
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
                    val trimmedTitle = title.trim()
                    if (trimmedTitle.isNotEmpty()) {
                        onSave(
                            draft.copy(
                                title = trimmedTitle,
                                moduleType = moduleType,
                                priority = priority,
                                category = category,
                                assigneeName = assigneeName?.takeIf { it.isNotBlank() },
                                beneficiaryName = beneficiaryName.ifBlank { "Whole Family" },
                                cutoffRule = cutoffRule.trim().ifBlank { null },
                                recurrenceCadence = if (moduleType == ModuleType.ROUTINE) {
                                    draft.recurrenceCadence ?: "WEEKLY"
                                } else null,
                                portalUrl = portalUrl.trim().ifBlank { null },
                                contactName = contactName.trim().ifBlank { null },
                                contactEmail = contactEmail.trim().ifBlank { null },
                                referenceCode = referenceCode.trim().ifBlank { null },
                                instructionsMarkdown = instructions.trim().ifBlank { null }
                            )
                        )
                    }
                },
                enabled = title.trim().isNotEmpty(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1.3f)
                    .height(48.dp)
            ) {
                Text("Update Task")
            }
        }
    ) {
        FormSectionCard(title = "Task Basics", icon = Icons.Rounded.AutoAwesome) {
            OurHomeFormTextField(
                value = title,
                onValueChange = { title = it },
                label = "Task Title",
                placeholder = "What needs doing?"
            )
            Text("Module", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ModuleType.entries.forEach { mod ->
                    FilterChip(
                        selected = moduleType == mod,
                        onClick = { moduleType = mod },
                        label = { Text(mod.label) }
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
        }

        FormSectionCard(title = "People & Category", icon = Icons.Rounded.Tune) {
            Text("Assignee", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = assigneeName.isNullOrBlank(),
                    onClick = { assigneeName = null },
                    label = { Text("Unassigned") }
                )
                members.forEach { m ->
                    val selected = assigneeName.equals(m.displayName, ignoreCase = true)
                    FilterChip(
                        selected = selected,
                        onClick = { assigneeName = m.displayName },
                        label = { Text(m.displayName) }
                    )
                }
            }

            if (beneficiaries.isNotEmpty()) {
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
        }

        FormSectionCard(title = "Schedule & Execution Context", icon = Icons.Rounded.Link) {
            OurHomeFormTextField(
                value = cutoffRule,
                onValueChange = { cutoffRule = it },
                label = "Cutoff / Recurrence Rule",
                placeholder = "e.g. Every Sunday 8:00 PM",
                leadingIcon = Icons.Rounded.CalendarToday
            )
            OurHomeFormTextField(
                value = portalUrl,
                onValueChange = { portalUrl = it },
                label = "Portal URL",
                placeholder = "https://...",
                leadingIcon = Icons.Rounded.Link
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OurHomeFormTextField(
                    value = contactName,
                    onValueChange = { contactName = it },
                    label = "Contact Name",
                    leadingIcon = Icons.Rounded.Person,
                    modifier = Modifier.weight(1f)
                )
                OurHomeFormTextField(
                    value = referenceCode,
                    onValueChange = { referenceCode = it },
                    label = "Ref Code",
                    leadingIcon = Icons.Rounded.Tag,
                    modifier = Modifier.weight(1f)
                )
            }
            OurHomeFormTextField(
                value = contactEmail,
                onValueChange = { contactEmail = it },
                label = "Contact Email",
                leadingIcon = Icons.Rounded.Email
            )
        }

        FormSectionCard(title = "Step-by-Step Instructions", icon = Icons.Rounded.Description) {
            OurHomeFormTextField(
                value = instructions,
                onValueChange = { instructions = it },
                label = "Notes & Execution Steps",
                placeholder = "1. Log into portal\n2. Confirm booking",
                singleLine = false,
                minLines = 3,
                maxLines = 5
            )
        }
    }
}
