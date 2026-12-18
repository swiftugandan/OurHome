package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.HouseholdCategory
import com.example.model.MemberRole
import com.example.model.ProviderTemplate
import com.example.ui.components.FormSectionCard
import com.example.ui.components.OurHomeFormModal
import com.example.ui.components.OurHomeFormTextField
import com.example.ui.components.categoryIcon
import com.example.ui.components.categoryTintPair
import com.example.ui.theme.SkyMistInk
import com.example.ui.theme.SkyMistTint
import com.example.ui.viewmodel.HouseholdViewModel

@Composable
fun ProvidersScreen(
    viewModel: HouseholdViewModel,
    onNavigateBack: () -> Unit,
    onUseProviderForTask: (String) -> Unit
) {
    val providers by viewModel.providers.collectAsStateWithLifecycle()
    val role by viewModel.currentMemberRole.collectAsStateWithLifecycle()
    val canWrite = role != MemberRole.READ_ONLY

    var searchQuery by remember { mutableStateOf("") }
    var editingProvider by remember { mutableStateOf<ProviderTemplate?>(null) }

    val filtered = remember(providers, searchQuery) {
        if (searchQuery.isBlank()) providers
        else providers.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.portalUrl.orEmpty().contains(searchQuery, ignoreCase = true) ||
                it.contactEmail.orEmpty().contains(searchQuery, ignoreCase = true)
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
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text("Provider Templates", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.size(48.dp))
            }

            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search providers...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(14.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { provider ->
                    val (bgTint, inkTint) = categoryTintPair(provider.categoryEnum)
                    Card(
                        onClick = { if (canWrite) editingProvider = provider },
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(bgTint),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = categoryIcon(provider.categoryEnum),
                                    contentDescription = null,
                                    tint = inkTint
                                )
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = provider.name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                                val detailLines = listOfNotNull(
                                    provider.portalUrl?.let { "Portal: $it" },
                                    provider.contactPhone?.let { "Contact: $it" }
                                        ?: provider.contactEmail?.let { "Contact: $it" },
                                    provider.referenceCode?.let { "Ref: $it" }
                                )
                                detailLines.take(2).forEach { line ->
                                    Text(
                                        text = line,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (canWrite) {
                                TextButton(onClick = { onUseProviderForTask(provider.id) }) {
                                    Text("Use")
                                }
                            } else {
                                Icon(
                                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            if (canWrite) {
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { editingProvider = ProviderTemplate() },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("add_custom_provider_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Add Custom Provider")
                }
            }
        }
    }

    editingProvider?.let { initial ->
        ProviderEditorDialog(
            initial = initial,
            onDismiss = { editingProvider = null },
            onSave = { saved ->
                viewModel.saveProvider(saved) { editingProvider = null }
            },
            onDelete = if (initial.id.isNotBlank()) {
                {
                    viewModel.deleteProvider(initial.id)
                    editingProvider = null
                }
            } else null
        )
    }
}

@Composable
private fun ProviderEditorDialog(
    initial: ProviderTemplate,
    onDismiss: () -> Unit,
    onSave: (ProviderTemplate) -> Unit,
    onDelete: (() -> Unit)?
) {
    var name by remember { mutableStateOf(initial.name) }
    var category by remember { mutableStateOf(initial.categoryEnum) }
    var portalUrl by remember { mutableStateOf(initial.portalUrl.orEmpty()) }
    var contactName by remember { mutableStateOf(initial.contactName.orEmpty()) }
    var contactPhone by remember { mutableStateOf(initial.contactPhone.orEmpty()) }
    var contactEmail by remember { mutableStateOf(initial.contactEmail.orEmpty()) }
    var vaultTag by remember { mutableStateOf(initial.vaultTag.orEmpty()) }
    var referenceCode by remember { mutableStateOf(initial.referenceCode.orEmpty()) }
    var instructions by remember { mutableStateOf(initial.defaultInstructions.orEmpty()) }

    OurHomeFormModal(
        title = if (initial.id.isBlank()) "New Provider" else "Edit Provider",
        subtitle = "Save reusable portals, contacts, and reference IDs",
        icon = Icons.Rounded.Business,
        iconBg = SkyMistTint,
        iconTint = SkyMistInk,
        headerActions = if (onDelete != null) {
            {
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete provider",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        } else null,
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
                    onSave(
                        initial.copy(
                            name = name.trim(),
                            category = category.name,
                            portalUrl = portalUrl.trim().ifBlank { null },
                            contactName = contactName.trim().ifBlank { null },
                            contactPhone = contactPhone.trim().ifBlank { null },
                            contactEmail = contactEmail.trim().ifBlank { null },
                            vaultTag = vaultTag.trim().ifBlank { null },
                            referenceCode = referenceCode.trim().ifBlank { null },
                            defaultInstructions = instructions.trim().ifBlank { null }
                        )
                    )
                },
                enabled = name.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1.3f)
                    .height(48.dp)
            ) {
                Text("Save Provider")
            }
        }
    ) {
        FormSectionCard(title = "Provider Identity", icon = Icons.Rounded.Business) {
            OurHomeFormTextField(
                value = name,
                onValueChange = { name = it },
                label = "Provider Name",
                placeholder = "e.g. Oakwood Primary School"
            )
            Text("Category", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HouseholdCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.label) }
                    )
                }
            }
        }

        FormSectionCard(title = "Portal & Credentials", icon = Icons.Rounded.Link) {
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
                    placeholder = "1Password > School",
                    leadingIcon = Icons.Rounded.Lock,
                    modifier = Modifier.weight(1f)
                )
                OurHomeFormTextField(
                    value = referenceCode,
                    onValueChange = { referenceCode = it },
                    label = "Reference Code",
                    placeholder = "Account / ID",
                    leadingIcon = Icons.Rounded.Tag,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        FormSectionCard(title = "Contact Details", icon = Icons.Rounded.Person) {
            OurHomeFormTextField(
                value = contactName,
                onValueChange = { contactName = it },
                label = "Contact Person",
                placeholder = "e.g. Coach Sarah or Reception",
                leadingIcon = Icons.Rounded.Person
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OurHomeFormTextField(
                    value = contactPhone,
                    onValueChange = { contactPhone = it },
                    label = "Phone",
                    leadingIcon = Icons.Rounded.Call,
                    modifier = Modifier.weight(1f)
                )
                OurHomeFormTextField(
                    value = contactEmail,
                    onValueChange = { contactEmail = it },
                    label = "Email",
                    leadingIcon = Icons.Rounded.Email,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        FormSectionCard(title = "Default Step-by-Step Notes", icon = Icons.Rounded.Description) {
            OurHomeFormTextField(
                value = instructions,
                onValueChange = { instructions = it },
                label = "Execution Instructions",
                placeholder = "1. Log into portal\n2. Select slot or term fee",
                singleLine = false,
                minLines = 3,
                maxLines = 5
            )
        }
    }
}
