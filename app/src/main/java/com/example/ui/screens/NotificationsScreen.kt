package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.NotificationType
import com.example.ui.theme.CoralUrgent
import com.example.ui.theme.CoralUrgentContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LavenderInk
import com.example.ui.theme.LavenderTint
import com.example.ui.theme.PeachInk
import com.example.ui.theme.PeachTint
import com.example.ui.theme.SkyMistInk
import com.example.ui.theme.SkyMistTint
import com.example.ui.viewmodel.HouseholdViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun NotificationsScreen(
    viewModel: HouseholdViewModel,
    onOpenTask: (String) -> Unit
) {
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val overdueFollowUps by viewModel.overdueFollowUpItems.collectAsStateWithLifecycle()
    val staleInactivityItems by viewModel.staleInactivityItems.collectAsStateWithLifecycle()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Notifications, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Notifications & Alerts", style = MaterialTheme.typography.headlineMedium)
            }

            Spacer(Modifier.height(14.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Live >72h Waiting On Follow-up Prompts
                items(overdueFollowUps, key = { "followup_${it.id}" }) { item ->
                    Card(
                        onClick = { onOpenTask(item.id) },
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = CoralUrgentContainer)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(CoralUrgent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = CoralUrgent)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Follow-up prompt (>72h waiting)",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = CoralUrgent
                                )
                                Text(
                                    text = "\"${item.title}\" has been waiting for an external reply. Tap to draft a polite follow-up.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }

                // Live Inactivity Check-in Prompts (untouched > household.inactivityReminderHours)
                items(staleInactivityItems, key = { "stale_${it.id}" }) { item ->
                    Card(
                        onClick = { onOpenTask(item.id) },
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = PeachTint)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(PeachInk.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = PeachInk)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Needs activity check-in",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = PeachInk
                                )
                                Text(
                                    text = "\"${item.title}\" hasn't been updated recently. Tap to update status or reassign.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }

                if (notifications.isEmpty() && overdueFollowUps.isEmpty() && staleInactivityItems.isEmpty()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Notifications,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text("No alerts yet", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Cutoff reminders, task reassignments, completions, and AI suggestions appear here.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(notifications, key = { it.id }) { n ->
                        val (bg, fg, icon) = when (n.typeEnum) {
                            NotificationType.CUTOFF -> Triple(CoralUrgentContainer, CoralUrgent, Icons.Rounded.Schedule)
                            NotificationType.REASSIGNED -> Triple(SkyMistTint, SkyMistInk, Icons.Rounded.PersonAdd)
                            NotificationType.COMPLETED -> Triple(EmeraldContainer, EmeraldSuccess, Icons.Rounded.CheckCircle)
                            NotificationType.AI_SUGGESTION -> Triple(LavenderTint, LavenderInk, Icons.Rounded.AutoAwesome)
                            NotificationType.FOLLOW_UP -> Triple(PeachTint, PeachInk, Icons.Rounded.NotificationsActive)
                            NotificationType.INACTIVITY -> Triple(PeachTint, PeachInk, Icons.Rounded.Schedule)
                        }
                        val timeText = n.createdAt?.toDate()?.let {
                            SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(it)
                        } ?: "Just now"

                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (n.read) {
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !n.relatedItemId.isNullOrBlank()) {
                                    n.relatedItemId?.let(onOpenTask)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(bg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = n.title,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = if (n.read) FontWeight.Medium else FontWeight.Bold
                                            ),
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = timeText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = n.body,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (notifications.any { !it.read }) {
                OutlinedButton(
                    onClick = { viewModel.markAllNotificationsRead() },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Mark all as read")
                }
            }
        }
    }
}
