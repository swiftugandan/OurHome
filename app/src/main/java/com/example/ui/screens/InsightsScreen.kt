package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.HouseholdCategory
import com.example.model.ModuleType
import com.example.model.TaskPriority
import com.example.model.TaskStatus
import com.example.model.UiState
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralUrgent
import com.example.ui.theme.CoralUrgentContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.ForestTeal
import com.example.ui.theme.LavenderInk
import com.example.ui.theme.LavenderTint
import com.example.ui.theme.PeachInk
import com.example.ui.theme.SageTint
import com.example.ui.theme.SkyMistInk
import com.example.ui.viewmodel.HouseholdViewModel
import kotlin.math.roundToInt

@Composable
fun InsightsScreen(
    viewModel: HouseholdViewModel,
    onOpenTask: (String) -> Unit
) {
    val items by viewModel.items.collectAsStateWithLifecycle()
    val members by viewModel.members.collectAsStateWithLifecycle()
    val workloadState by viewModel.workloadState.collectAsStateWithLifecycle()
    var rangeIndex by remember { mutableIntStateOf(0) } // 0=This Week, 1=This Month, 2=All

    val now = System.currentTimeMillis()
    val rangeCutoffMs = when (rangeIndex) {
        0 -> now - 7L * 86_400_000L
        1 -> now - 30L * 86_400_000L
        else -> now - 365L * 86_400_000L
    }

    val scopedItems = remember(items, rangeCutoffMs) {
        if (rangeCutoffMs == 0L) items
        else items.filter {
            val ts = it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: now
            ts >= rangeCutoffMs || it.statusEnum != TaskStatus.COMPLETED
        }
    }

    val activeTasks = scopedItems.filter {
        it.statusEnum != TaskStatus.COMPLETED && it.moduleTypeEnum != ModuleType.VALUE
    }

    val memberLoads = remember(activeTasks, members) {
        val counts = members.map { m ->
            m.displayName to activeTasks.count { it.assigneeUid == m.userId }
        }
        val unassigned = activeTasks.count { it.assigneeUid.isNullOrBlank() }
        if (unassigned > 0) counts + ("Open" to unassigned) else counts
    }

    val balanceVerdict = remember(memberLoads) {
        val nonOpen = memberLoads.filter { it.first != "Open" }.map { it.second }
        if (nonOpen.size <= 1) "Invite more members to compare load"
        else {
            val spread = (nonOpen.maxOrNull() ?: 0) - (nonOpen.minOrNull() ?: 0)
            when {
                spread <= 1 -> "Well balanced!"
                spread <= 3 -> "Slight imbalance"
                else -> "Needs rebalancing"
            }
        }
    }

    val upcomingDeadlines = remember(activeTasks) {
        activeTasks
            .filter { it.dueDateMillis != null || it.priorityEnum == TaskPriority.URGENT }
            .sortedBy { it.dueDateMillis ?: Long.MAX_VALUE }
    }

    val categoryCounts = remember(scopedItems) {
        val total = scopedItems.size.coerceAtLeast(1)
        HouseholdCategory.entries
            .map { cat ->
                val cnt = scopedItems.count { it.categoryEnum == cat }
                cat to (cnt to ((cnt * 100f) / total).roundToInt())
            }
            .filter { it.second.first > 0 }
            .sortedByDescending { it.second.first }
            .take(4)
    }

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
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.BarChart, contentDescription = null, tint = ForestTeal)
                    Spacer(Modifier.width(8.dp))
                    Text("Insights", style = MaterialTheme.typography.headlineMedium)
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("This Week", "This Month", "This Year").forEachIndexed { idx, label ->
                        FilterChip(
                            selected = rangeIndex == idx,
                            onClick = { rangeIndex = idx },
                            label = { Text(label) }
                        )
                    }
                }
            }

            // Workload Balance Card + Mini Bar Chart
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Workload Balance", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                Text(
                                    text = balanceVerdict,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            MemberLoadBarChart(
                                loads = memberLoads,
                                modifier = Modifier
                                    .width(120.dp)
                                    .height(54.dp)
                            )
                        }

                        if (memberLoads.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                memberLoads.forEach { (name, count) ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = count.toString(),
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                            )
                                            Text(
                                                text = name.substringBefore(" "),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = { viewModel.analyzeWorkload() },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_rebalance_button")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Run AI Workload Rebalancer")
                        }

                        when (val ws = workloadState) {
                            UiState.Loading -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                    Text("Analyzing household workload...", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            is UiState.Error -> {
                                Text(ws.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }
                            is UiState.Success -> {
                                val (summary, suggestions) = ws.data
                                Surface(
                                    color = LavenderTint,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(summary, style = MaterialTheme.typography.bodyMedium, color = LavenderInk)
                                        suggestions.forEach { s ->
                                            Surface(
                                                color = MaterialTheme.colorScheme.surface,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(10.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(s.itemTitle, style = MaterialTheme.typography.titleSmall)
                                                        Text(
                                                            text = "Move to ${s.suggestedAssigneeName}: ${s.reason}",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    TextButton(onClick = { viewModel.applyWorkloadSuggestion(s) }) {
                                                        Text("Apply")
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            null -> {}
                        }
                    }
                }
            }

            // Upcoming Deadlines Card
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Upcoming Deadlines", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            Surface(color = CoralUrgentContainer, shape = RoundedCornerShape(50)) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = CoralUrgent, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "${upcomingDeadlines.size} due",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CoralUrgent
                                    )
                                }
                            }
                        }

                        if (upcomingDeadlines.isEmpty()) {
                            Text(
                                text = "No urgent or dated deadlines right now.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            upcomingDeadlines.take(4).forEach { item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onOpenTask(item.id) }
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.title, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = "${item.beneficiaryName} • ${item.assigneeName ?: "Unassigned"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
                                }
                            }
                        }
                    }
                }
            }

            // Top Categories Donut Chart Card
            item {
                val sliceColors = listOf(SkyMistInk, PeachInk, ForestTeal, AmberGold)
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Top Categories", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        if (categoryCounts.isEmpty()) {
                            Text(
                                text = "Create tasks or routines to see your family's admin breakdown.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                CategoryDonutChart(
                                    fractions = categoryCounts.mapIndexed { idx, (_, counts) ->
                                        sliceColors[idx % sliceColors.size] to counts.first.toFloat()
                                    },
                                    modifier = Modifier.size(110.dp)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    categoryCounts.forEachIndexed { idx, (cat, pair) ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(sliceColors[idx % sliceColors.size])
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = cat.label,
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = "${pair.second}%",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun MemberLoadBarChart(
    loads: List<Pair<String, Int>>,
    modifier: Modifier = Modifier
) {
    val barColors = listOf(SageTint, ForestTeal, AmberGold, LavenderTint)
    Canvas(modifier = modifier) {
        val list = if (loads.isEmpty()) listOf("A" to 1) else loads
        val maxVal = (list.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
        val count = list.size.coerceAtLeast(1)
        val gap = 8f
        val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(8f)

        list.forEachIndexed { index, (_, value) ->
            val ratio = (value.toFloat() / maxVal.toFloat()).coerceIn(0.15f, 1f)
            val barHeight = size.height * ratio
            drawRoundRect(
                color = barColors[index % barColors.size],
                topLeft = Offset(index * (barWidth + gap), size.height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(10f, 10f)
            )
        }
    }
}

@Composable
private fun CategoryDonutChart(
    fractions: List<Pair<Color, Float>>,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val total = fractions.sumOf { it.second.toDouble() }.toFloat().coerceAtLeast(1f)
        val strokeWidth = size.minDimension * 0.24f
        val diameter = size.minDimension - strokeWidth
        val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
        var startAngle = -90f

        fractions.forEach { (color, value) ->
            val sweep = (value / total) * 360f
            drawArc(
                color = color,
                startAngle = startAngle,
                sweepAngle = (sweep - 4f).coerceAtLeast(4f),
                useCenter = false,
                topLeft = topLeft,
                size = Size(diameter, diameter),
                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
            )
            startAngle += sweep
        }
    }
}
