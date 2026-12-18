package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.HouseholdCategory
import com.example.model.TaskPriority
import com.example.model.TaskStatus
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberGoldSoft
import com.example.ui.theme.CoralUrgent
import com.example.ui.theme.CoralUrgentContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.ForestTeal
import com.example.ui.theme.LavenderInk
import com.example.ui.theme.LavenderTint
import com.example.ui.theme.PeachInk
import com.example.ui.theme.PeachTint
import com.example.ui.theme.SageInk
import com.example.ui.theme.SageTint
import com.example.ui.theme.SkyMistInk
import com.example.ui.theme.SkyMistTint

enum class MainNavTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    ALERTS("Alerts", Icons.Rounded.Notifications),
    INSIGHTS("Insights", Icons.Rounded.BarChart),
    SETTINGS("Settings", Icons.Rounded.Settings)
}

@Composable
fun MemberAvatarBadge(
    name: String?,
    photoUrl: String?,
    size: Dp = 32.dp,
    modifier: Modifier = Modifier
) {
    val label = name?.trim()?.takeIf { it.isNotEmpty() } ?: "?"
    val initials = label.split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
        .ifEmpty { "?" }

    val palette = listOf(SageTint, PeachTint, LavenderTint, SkyMistTint, AmberGoldSoft)
    val inkPalette = listOf(SageInk, PeachInk, LavenderInk, SkyMistInk, ForestTeal)
    val idx = (label.hashCode() and 0x7FFFFFFF) % palette.size

    if (!photoUrl.isNullOrBlank()) {
        AsyncImage(
            model = photoUrl,
            contentDescription = "$label avatar",
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(palette[idx])
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(palette[idx]),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initials,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = inkPalette[idx]
            )
        }
    }
}

fun categoryIcon(category: HouseholdCategory): ImageVector = when (category) {
    HouseholdCategory.SCHOOL_CLUBS -> Icons.Rounded.School
    HouseholdCategory.MUSIC_CREATIVE -> Icons.Rounded.MusicNote
    HouseholdCategory.HOLIDAYS_EVENTS -> Icons.Rounded.Celebration
    HouseholdCategory.FINANCE_LEGAL -> Icons.Rounded.Description
    HouseholdCategory.CHILD_DEVELOPMENT -> Icons.Rounded.ChildCare
    HouseholdCategory.HEALTH_MEDICAL -> Icons.Rounded.MedicalServices
    HouseholdCategory.HOME_MAINTENANCE -> Icons.Rounded.Build
    HouseholdCategory.GENERAL -> Icons.Rounded.Star
}

fun categoryTintPair(category: HouseholdCategory): Pair<Color, Color> = when (category) {
    HouseholdCategory.SCHOOL_CLUBS -> SkyMistTint to SkyMistInk
    HouseholdCategory.MUSIC_CREATIVE -> LavenderTint to LavenderInk
    HouseholdCategory.HOLIDAYS_EVENTS -> AmberGoldSoft to PeachInk
    HouseholdCategory.FINANCE_LEGAL -> SageTint to SageInk
    HouseholdCategory.CHILD_DEVELOPMENT -> PeachTint to PeachInk
    HouseholdCategory.HEALTH_MEDICAL -> CoralUrgentContainer to CoralUrgent
    HouseholdCategory.HOME_MAINTENANCE -> SageTint to ForestTeal
    HouseholdCategory.GENERAL -> AmberGoldSoft to ForestTeal
}

@Composable
fun PriorityPill(priority: TaskPriority, modifier: Modifier = Modifier) {
    val (bg, fg) = when (priority) {
        TaskPriority.URGENT -> CoralUrgentContainer to CoralUrgent
        TaskPriority.HIGH -> PeachTint to PeachInk
        TaskPriority.MEDIUM -> AmberGoldSoft to ForestTeal
        TaskPriority.LOW -> SageTint to SageInk
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(50),
        modifier = modifier
    ) {
        Text(
            text = priority.label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun StatusPill(status: TaskStatus, modifier: Modifier = Modifier) {
    val (bg, fg) = when (status) {
        TaskStatus.NOT_STARTED -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        TaskStatus.IN_PROGRESS -> SkyMistTint to SkyMistInk
        TaskStatus.WAITING_ON_REPLY -> AmberGoldSoft to PeachInk
        TaskStatus.COMPLETED -> EmeraldContainer to EmeraldSuccess
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(50),
        modifier = modifier
    ) {
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun MarkdownStepsView(
    markdown: String,
    modifier: Modifier = Modifier
) {
    val lines = markdown.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
    val numberedRegex = Regex("^(\\d+)[.)]\\s+(.*)$")
    val bulletRegex = Regex("^[-*•]\\s+(.*)$")

    @Composable
    fun formatInline(text: String) = buildAnnotatedString {
        var i = 0
        while (i < text.length) {
            if (text.startsWith("**", i)) {
                val end = text.indexOf("**", i + 2)
                if (end > i + 2) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(text.substring(i + 2, end))
                    }
                    i = end + 2
                    continue
                }
            }
            if (text[i] == '`') {
                val end = text.indexOf('`', i + 1)
                if (end > i + 1) {
                    withStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                            background = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        append(" ${text.substring(i + 1, end)} ")
                    }
                    i = end + 1
                    continue
                }
            }
            append(text[i])
            i++
        }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        lines.forEach { rawLine ->
            val cleaned = rawLine.trimStart()
            val numMatch = numberedRegex.matchEntire(cleaned)
            val bulletMatch = bulletRegex.matchEntire(cleaned)

            when {
                cleaned.startsWith("### ") || cleaned.startsWith("## ") || cleaned.startsWith("# ") -> {
                    val headingText = cleaned.trimStart('#', ' ')
                    Text(
                        text = formatInline(headingText),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = ForestTeal
                    )
                }
                numMatch != null -> {
                    val stepNum = numMatch.groupValues[1]
                    val body = numMatch.groupValues[2]
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(SageTint),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stepNum,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = SageInk
                            )
                        }
                        Text(
                            text = formatInline(body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                bulletMatch != null -> {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 7.dp)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(ForestTeal)
                        )
                        Text(
                            text = formatInline(bulletMatch.groupValues[1]),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                else -> {
                    Text(
                        text = formatInline(cleaned),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
fun InviteQrMatrixCanvas(
    inviteCode: String,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val gridSize = 21
        val cell = size.minDimension / gridSize.toFloat()
        val padX = (size.width - cell * gridSize) / 2f
        val padY = (size.height - cell * gridSize) / 2f

        // White QR quiet background
        drawRoundRect(
            color = Color.White,
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = CornerRadius(24f, 24f)
        )

        fun drawFinder(gx: Int, gy: Int) {
            for (r in 0..6) {
                for (c in 0..6) {
                    val isBorder = r == 0 || r == 6 || c == 0 || c == 6
                    val isCenter = r in 2..4 && c in 2..4
                    if (isBorder || isCenter) {
                        drawRect(
                            color = ForestTeal,
                            topLeft = Offset(padX + (gx + c) * cell, padY + (gy + r) * cell),
                            size = Size(cell * 0.94f, cell * 0.94f)
                        )
                    }
                }
            }
        }

        drawFinder(1, 1)
        drawFinder(gridSize - 8, 1)
        drawFinder(1, gridSize - 8)

        // Deterministic matrix encoding invite code bits
        val seedBytes = inviteCode.toByteArray()
        var state = seedBytes.fold(0x5A3C9617) { acc, b -> acc * 31 + b.toInt() }
        for (r in 1 until gridSize - 1) {
            for (c in 1 until gridSize - 1) {
                val inTopLeft = r in 1..8 && c in 1..8
                val inTopRight = r in 1..8 && c in (gridSize - 9)..(gridSize - 2)
                val inBottomLeft = r in (gridSize - 9)..(gridSize - 2) && c in 1..8
                if (!inTopLeft && !inTopRight && !inBottomLeft) {
                    state = state * 1664525 + 1013904223
                    if ((state ushr 16) and 1 == 1) {
                        drawRect(
                            color = ForestTeal,
                            topLeft = Offset(padX + c * cell, padY + r * cell),
                            size = Size(cell * 0.92f, cell * 0.92f)
                        )
                    }
                }
            }
        }

        // Amber gold corner brackets matching OurHome aesthetic
        val bracketLen = size.minDimension * 0.14f
        val strokeW = 8f
        drawRect(AmberGold, Offset(0f, 0f), Size(bracketLen, strokeW))
        drawRect(AmberGold, Offset(0f, 0f), Size(strokeW, bracketLen))
        drawRect(AmberGold, Offset(size.width - bracketLen, 0f), Size(bracketLen, strokeW))
        drawRect(AmberGold, Offset(size.width - strokeW, 0f), Size(strokeW, bracketLen))
        drawRect(AmberGold, Offset(0f, size.height - strokeW), Size(bracketLen, strokeW))
        drawRect(AmberGold, Offset(0f, size.height - bracketLen), Size(strokeW, bracketLen))
        drawRect(AmberGold, Offset(size.width - bracketLen, size.height - strokeW), Size(bracketLen, strokeW))
        drawRect(AmberGold, Offset(size.width - strokeW, size.height - bracketLen), Size(strokeW, bracketLen))
    }
}

@Composable
fun OurHomeBottomBar(
    currentTab: MainNavTab,
    unreadAlertsCount: Int,
    canCreate: Boolean,
    onSelectTab: (MainNavTab) -> Unit,
    onQuickCaptureClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        shadowElevation = 8.dp,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomTabItem(
                tab = MainNavTab.HOME,
                selected = currentTab == MainNavTab.HOME,
                badgeCount = 0,
                onClick = { onSelectTab(MainNavTab.HOME) }
            )
            BottomTabItem(
                tab = MainNavTab.ALERTS,
                selected = currentTab == MainNavTab.ALERTS,
                badgeCount = unreadAlertsCount,
                onClick = { onSelectTab(MainNavTab.ALERTS) }
            )

            // Center elevated Quick Capture "+" button (>= 48dp target)
            Surface(
                onClick = onQuickCaptureClick,
                enabled = canCreate,
                color = if (canCreate) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (canCreate) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                shape = CircleShape,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .size(54.dp)
                    .testTag("quick_capture_fab")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Quick Capture",
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            BottomTabItem(
                tab = MainNavTab.INSIGHTS,
                selected = currentTab == MainNavTab.INSIGHTS,
                badgeCount = 0,
                onClick = { onSelectTab(MainNavTab.INSIGHTS) }
            )
            BottomTabItem(
                tab = MainNavTab.SETTINGS,
                selected = currentTab == MainNavTab.SETTINGS,
                badgeCount = 0,
                onClick = { onSelectTab(MainNavTab.SETTINGS) }
            )
        }
    }
}

@Composable
private fun BottomTabItem(
    tab: MainNavTab,
    selected: Boolean,
    badgeCount: Int,
    onClick: () -> Unit
) {
    val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        BadgedBox(
            badge = {
                if (badgeCount > 0) {
                    Badge(containerColor = CoralUrgent, contentColor = Color.White) {
                        Text(if (badgeCount > 9) "9+" else badgeCount.toString())
                    }
                }
            }
        ) {
            Icon(
                imageVector = tab.icon,
                contentDescription = tab.label,
                tint = tint,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = tab.label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun OurHomeNavRail(
    currentTab: MainNavTab,
    unreadAlertsCount: Int,
    canCreate: Boolean,
    onSelectTab: (MainNavTab) -> Unit,
    onQuickCaptureClick: () -> Unit
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surface,
        header = {
            Spacer(Modifier.height(12.dp))
            Surface(
                onClick = onQuickCaptureClick,
                enabled = canCreate,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.size(54.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Add, contentDescription = "Quick Capture")
                }
            }
        }
    ) {
        MainNavTab.entries.forEach { tab ->
            NavigationRailItem(
                selected = currentTab == tab,
                onClick = { onSelectTab(tab) },
                icon = {
                    if (tab == MainNavTab.ALERTS && unreadAlertsCount > 0) {
                        BadgedBox(badge = { Badge { Text(unreadAlertsCount.toString()) } }) {
                            Icon(tab.icon, contentDescription = tab.label)
                        }
                    } else {
                        Icon(tab.icon, contentDescription = tab.label)
                    }
                },
                label = { Text(tab.label) }
            )
        }
    }
}
