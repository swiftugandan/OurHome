package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.Household
import com.example.model.HouseholdCategory
import com.example.model.HouseholdItem
import com.example.model.MemberRole
import com.example.model.ModuleType
import com.example.model.TaskPriority
import com.example.model.TaskStatus
import com.example.model.UiState
import com.example.ui.components.MemberAvatarBadge
import com.example.ui.components.PriorityPill
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberGoldSoft
import com.example.ui.theme.CoralUrgent
import com.example.ui.theme.CoralUrgentContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.ForestTeal
import com.example.ui.theme.PeachInk
import com.example.ui.theme.SageInk
import com.example.ui.theme.SageTint
import com.example.ui.viewmodel.AssigneeFilter
import com.example.ui.viewmodel.HouseholdViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    viewModel: HouseholdViewModel,
    household: Household,
    onOpenTask: (String) -> Unit,
    onOpenQuickCapture: (ModuleType) -> Unit,
    onOpenInsights: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val itemsState by viewModel.itemsState.collectAsStateWithLifecycle()
    val filteredItems by viewModel.filteredItems.collectAsStateWithLifecycle()
    val allItems by viewModel.items.collectAsStateWithLifecycle()
    val members by viewModel.members.collectAsStateWithLifecycle()
    val beneficiaries by viewModel.beneficiaries.collectAsStateWithLifecycle()
    val overdueFollowUps by viewModel.overdueFollowUpItems.collectAsStateWithLifecycle()
    val role by viewModel.currentMemberRole.collectAsStateWithLifecycle()
    val canWrite = role != MemberRole.READ_ONLY

    var showAssigneeMenu by remember { mutableStateOf(false) }
    var showBeneficiaryMenu by remember { mutableStateOf(false) }
    var showCategoryMenu by remember { mutableStateOf(false) }
    var showPriorityMenu by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }

    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good morning!"
            in 12..16 -> "Good afternoon!"
            else -> "Good evening!"
        }
    }

    val activeTodoCount = allItems.count { it.moduleTypeEnum == ModuleType.TODO && it.statusEnum != TaskStatus.COMPLETED }
    val activeRoutineCount = allItems.count { it.moduleTypeEnum == ModuleType.ROUTINE && it.statusEnum != TaskStatus.COMPLETED }
    val valueCount = allItems.count { it.moduleTypeEnum == ModuleType.VALUE }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Household Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.width((members.take(3).size * 20 + 18).coerceAtLeast(36).dp)) {
                            members.take(3).forEachIndexed { idx, m ->
                                MemberAvatarBadge(
                                    name = m.displayName,
                                    photoUrl = m.photoUrl,
                                    size = 34.dp,
                                    modifier = Modifier.offset(x = (idx * 20).dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "OurHome",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = household.name,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row {
                        IconButton(onClick = {
                            if (showSearchBar && filters.searchQuery.isNotBlank()) {
                                viewModel.setSearchQuery("")
                            }
                            showSearchBar = !showSearchBar
                        }) {
                            Icon(
                                imageVector = if (showSearchBar) Icons.Rounded.Close else Icons.Rounded.Search,
                                contentDescription = if (showSearchBar) "Close search" else "Search tasks"
                            )
                        }
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Rounded.Settings, contentDescription = "Settings")
                        }
                    }
                }
            }

            if (showSearchBar || filters.searchQuery.isNotBlank()) {
                item {
                    OutlinedTextField(
                        value = filters.searchQuery,
                        onValueChange = { viewModel.setSearchQuery(it) },
                        placeholder = { Text("Search tasks, providers, reference codes...") },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (filters.searchQuery.isNotBlank()) {
                                IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_search_input")
                    )
                }
            }

            // Greeting
            item {
                Column {
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.headlineLarge
                    )
                    Text(
                        text = if (activeTodoCount + activeRoutineCount == 0) {
                            "All caught up — ready when you are."
                        } else {
                            "$activeTodoCount to-dos and $activeRoutineCount routines active"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 3 Primary Module Tiles (To-Dos, Routines, Values)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ModuleTile(
                        title = "To-Dos",
                        count = activeTodoCount,
                        icon = Icons.Rounded.Check,
                        selected = filters.moduleType == ModuleType.TODO,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("module_tab_todos"),
                        onClick = { viewModel.selectModule(ModuleType.TODO) }
                    )
                    ModuleTile(
                        title = "Routines",
                        count = activeRoutineCount,
                        icon = Icons.Rounded.EventRepeat,
                        selected = filters.moduleType == ModuleType.ROUTINE,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("module_tab_routines"),
                        onClick = { viewModel.selectModule(ModuleType.ROUTINE) }
                    )
                    ModuleTile(
                        title = "Values",
                        count = valueCount,
                        icon = Icons.Rounded.Star,
                        selected = filters.moduleType == ModuleType.VALUE,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("module_tab_values"),
                        onClick = { viewModel.selectModule(ModuleType.VALUE) }
                    )
                }
            }

            // Interactive Filter Bar
            item {
                val hasActiveFilters = filters.assignee != AssigneeFilter.All ||
                    filters.beneficiaryName != null ||
                    filters.category != null ||
                    filters.priority != null ||
                    !filters.showCompleted ||
                    filters.searchQuery.isNotBlank()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Assignee filter
                    Box {
                        val label = when (val a = filters.assignee) {
                            AssigneeFilter.All -> "Assignee: All"
                            AssigneeFilter.MyTasks -> "My Tasks"
                            AssigneeFilter.Unassigned -> "Unassigned"
                            is AssigneeFilter.Member -> a.name
                        }
                        FilterChip(
                            selected = filters.assignee != AssigneeFilter.All,
                            onClick = { showAssigneeMenu = true },
                            label = { Text(label) },
                            leadingIcon = {
                                Icon(Icons.Rounded.FilterList, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        )
                        DropdownMenu(expanded = showAssigneeMenu, onDismissRequest = { showAssigneeMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("All Members") },
                                onClick = {
                                    viewModel.setAssigneeFilter(AssigneeFilter.All)
                                    showAssigneeMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("My Tasks") },
                                onClick = {
                                    viewModel.setAssigneeFilter(AssigneeFilter.MyTasks)
                                    showAssigneeMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Unassigned") },
                                onClick = {
                                    viewModel.setAssigneeFilter(AssigneeFilter.Unassigned)
                                    showAssigneeMenu = false
                                }
                            )
                            members.forEach { m ->
                                DropdownMenuItem(
                                    text = { Text(m.displayName) },
                                    onClick = {
                                        viewModel.setAssigneeFilter(AssigneeFilter.Member(m.userId, m.displayName))
                                        showAssigneeMenu = false
                                    }
                                )
                            }
                        }
                    }

                    // Beneficiary filter
                    Box {
                        FilterChip(
                            selected = filters.beneficiaryName != null,
                            onClick = { showBeneficiaryMenu = true },
                            label = { Text(filters.beneficiaryName ?: "Beneficiary") }
                        )
                        DropdownMenu(expanded = showBeneficiaryMenu, onDismissRequest = { showBeneficiaryMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("All Beneficiaries") },
                                onClick = {
                                    viewModel.setBeneficiaryFilter(null)
                                    showBeneficiaryMenu = false
                                }
                            )
                            beneficiaries.forEach { b ->
                                DropdownMenuItem(
                                    text = { Text(b.name) },
                                    onClick = {
                                        viewModel.setBeneficiaryFilter(b.name)
                                        showBeneficiaryMenu = false
                                    }
                                )
                            }
                        }
                    }

                    // Category filter
                    Box {
                        FilterChip(
                            selected = filters.category != null,
                            onClick = { showCategoryMenu = true },
                            label = { Text(filters.category?.label ?: "Category") }
                        )
                        DropdownMenu(expanded = showCategoryMenu, onDismissRequest = { showCategoryMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("All Categories") },
                                onClick = {
                                    viewModel.setCategoryFilter(null)
                                    showCategoryMenu = false
                                }
                            )
                            HouseholdCategory.entries.forEach { c ->
                                DropdownMenuItem(
                                    text = { Text(c.label) },
                                    onClick = {
                                        viewModel.setCategoryFilter(c)
                                        showCategoryMenu = false
                                    }
                                )
                            }
                        }
                    }

                    // Priority filter
                    Box {
                        FilterChip(
                            selected = filters.priority != null,
                            onClick = { showPriorityMenu = true },
                            label = { Text(filters.priority?.label ?: "Priority") }
                        )
                        DropdownMenu(expanded = showPriorityMenu, onDismissRequest = { showPriorityMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("All Priorities") },
                                onClick = {
                                    viewModel.setPriorityFilter(null)
                                    showPriorityMenu = false
                                }
                            )
                            TaskPriority.entries.forEach { p ->
                                DropdownMenuItem(
                                    text = { Text(p.label) },
                                    onClick = {
                                        viewModel.setPriorityFilter(p)
                                        showPriorityMenu = false
                                    }
                                )
                            }
                        }
                    }

                    FilterChip(
                        selected = !filters.showCompleted,
                        onClick = { viewModel.toggleShowCompleted() },
                        label = { Text(if (filters.showCompleted) "Hide Done" else "Hiding Done") }
                    )

                    if (hasActiveFilters) {
                        TextButton(onClick = { viewModel.clearAllFilters() }) {
                            Text("Reset")
                        }
                    }
                }
            }

            // Overdue Follow-Up Prompt Banner (>72h in WAITING_ON_REPLY)
            if (overdueFollowUps.isNotEmpty()) {
                item {
                    val first = overdueFollowUps.first()
                    Surface(
                        color = CoralUrgentContainer,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenTask(first.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = CoralUrgent
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${overdueFollowUps.size} task waiting >72h for reply",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = CoralUrgent
                                )
                                Text(
                                    text = "Tap \"${first.title}\" to send an AI follow-up script.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
                        }
                    }
                }
            }

            // Values & Growth Banner when VALUE tab is selected
            if (filters.moduleType == ModuleType.VALUE) {
                item {
                    ValuesHeroCard(
                        values = filteredItems,
                        onAddGoal = { onOpenQuickCapture(ModuleType.VALUE) }
                    )
                }
            }

            // Items List or Loading / Empty
            when (val state = itemsState) {
                UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = state.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    item {
                        Text(
                            text = when (filters.moduleType) {
                                ModuleType.TODO -> "Upcoming To-Dos"
                                ModuleType.ROUTINE -> "Admin Routines & Cutoffs"
                                ModuleType.VALUE -> "Family Goals & Principles"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    if (filteredItems.isEmpty()) {
                        item {
                            EmptyModuleCard(
                                moduleType = filters.moduleType,
                                canWrite = canWrite,
                                onAddClick = { onOpenQuickCapture(filters.moduleType) }
                            )
                        }
                    } else {
                        items(filteredItems, key = { it.id }) { item ->
                            HouseholdItemRowCard(
                                item = item,
                                canWrite = canWrite,
                                memberPhotoUrl = members.firstOrNull { it.userId == item.assigneeUid }?.photoUrl,
                                onClick = { onOpenTask(item.id) },
                                onToggleComplete = {
                                    val next = if (item.statusEnum == TaskStatus.COMPLETED) {
                                        TaskStatus.NOT_STARTED
                                    } else {
                                        TaskStatus.COMPLETED
                                    }
                                    viewModel.updateItemStatus(item, next)
                                },
                                onIncrementValue = { viewModel.incrementValueProgress(item, 1L) }
                            )
                        }
                    }
                }
            }

            // Pro Tip / Insights Callout Card
            item {
                Card(
                    onClick = onOpenInsights,
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(AmberGoldSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lightbulb,
                                contentDescription = null,
                                tint = PeachInk
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pro Tip • AI Workload Co-Pilot",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Balance tasks across the family for a calmer week.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Open Insights"
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun ModuleTile(
    title: String,
    count: Int,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bg = if (selected) ForestTeal else MaterialTheme.colorScheme.surface
    val fg = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
    val sub = if (selected) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        onClick = onClick,
        color = bg,
        shape = RoundedCornerShape(20.dp),
        tonalElevation = if (selected) 0.dp else 1.dp,
        shadowElevation = if (selected) 4.dp else 0.dp,
        modifier = modifier.height(94.dp)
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
                tint = if (selected) AmberGold else fg,
                modifier = Modifier.size(26.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = fg
            )
            Text(
                text = "$count active",
                style = MaterialTheme.typography.labelSmall,
                color = sub
            )
        }
    }
}

@Composable
private fun ValuesHeroCard(
    values: List<HouseholdItem>,
    onAddGoal: () -> Unit
) {
    val completedCount = values.count { it.statusEnum == TaskStatus.COMPLETED }
    val totalCount = values.size.coerceAtLeast(1)
    val progress = completedCount.toFloat() / totalCount.toFloat()

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = SageTint)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_values_tree_1797580636147),
                    contentDescription = "Small steps. Big difference.",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Text(
                    text = "Small steps.\nBig difference.",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = SageInk,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp)
                )
            }
            Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Family Goals",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = SageInk
                        )
                        Text(
                            text = "$completedCount / ${values.size} completed",
                            style = MaterialTheme.typography.bodySmall,
                            color = ForestTeal
                        )
                    }
                    Button(
                        onClick = onAddGoal,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Goal")
                    }
                }
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50)),
                    color = EmeraldSuccess,
                    trackColor = Color.White.copy(alpha = 0.65f)
                )
            }
        }
    }
}

@Composable
private fun HouseholdItemRowCard(
    item: HouseholdItem,
    canWrite: Boolean,
    memberPhotoUrl: String?,
    onClick: () -> Unit,
    onToggleComplete: () -> Unit,
    onIncrementValue: () -> Unit
) {
    val isDone = item.statusEnum == TaskStatus.COMPLETED
    val accentColor = when {
        isDone -> EmeraldSuccess
        item.priorityEnum == TaskPriority.URGENT -> CoralUrgent
        item.moduleTypeEnum == ModuleType.ROUTINE -> AmberGold
        item.moduleTypeEnum == ModuleType.VALUE -> EmeraldSuccess
        else -> ForestTeal
    }

    val dateStr = remember(item.dueDateMillis, item.cutoffRule) {
        item.dueDateMillis?.let {
            SimpleDateFormat("EEE, d MMM • h:mm a", Locale.getDefault()).format(Date(it))
        } ?: item.cutoffRule
    }

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("task_item_card_${item.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 14.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left color accent bar
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(48.dp)
                    .clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                    .background(accentColor)
            )

            IconButton(
                onClick = {
                    if (canWrite) {
                        if (item.moduleTypeEnum == ModuleType.VALUE) onIncrementValue()
                        else onToggleComplete()
                    }
                },
                enabled = canWrite
            ) {
                Icon(
                    imageVector = if (isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (isDone) "Completed" else "Mark complete",
                    tint = if (isDone) EmeraldSuccess else accentColor
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = buildString {
                            append(item.beneficiaryName)
                            if (!dateStr.isNullOrBlank()) append(" • $dateStr")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                if (item.moduleTypeEnum == ModuleType.VALUE) {
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LinearProgressIndicator(
                            progress = {
                                (item.goalProgressCurrent.toFloat() / item.goalProgressTarget.coerceAtLeast(1L).toFloat())
                                    .coerceIn(0f, 1f)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(50)),
                            color = EmeraldSuccess,
                            trackColor = EmeraldContainer
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${item.goalProgressCurrent}/${item.goalProgressTarget}",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldSuccess
                        )
                    }
                }
            }

            Spacer(Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!item.assigneeName.isNullOrBlank()) {
                    MemberAvatarBadge(
                        name = item.assigneeName,
                        photoUrl = memberPhotoUrl,
                        size = 32.dp
                    )
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "Open",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                if (item.priorityEnum == TaskPriority.URGENT || item.priorityEnum == TaskPriority.HIGH) {
                    PriorityPill(item.priorityEnum)
                }
            }
        }
    }
}

@Composable
private fun EmptyModuleCard(
    moduleType: ModuleType,
    canWrite: Boolean,
    onAddClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(SageTint),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = SageInk,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = when (moduleType) {
                    ModuleType.TODO -> "No matching To-Dos yet"
                    ModuleType.ROUTINE -> "No Admin Routines yet"
                    ModuleType.VALUE -> "No Values & Goals yet"
                },
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = when (moduleType) {
                    ModuleType.TODO -> "Tap Quick Capture to type a sentence, record a voice note, or scan a school flyer."
                    ModuleType.ROUTINE -> "Track weekly lunch bookings, term fees, and monthly renewals with cutoff reminders."
                    ModuleType.VALUE -> "Set shared family habits like daily reading or screen-free evenings."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            if (canWrite) {
                Button(onClick = onAddClick, shape = RoundedCornerShape(14.dp)) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Quick Capture")
                }
            }
        }
    }
}
