package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.Beneficiary
import com.example.model.BeneficiaryType
import com.example.model.Household
import com.example.model.MemberRole
import com.example.ui.auth.OurHomeEmblem
import com.example.ui.components.FormSectionCard
import com.example.ui.components.InviteQrMatrixCanvas
import com.example.ui.components.MemberAvatarBadge
import com.example.ui.components.ModalOptionCard
import com.example.ui.components.OurHomeFormModal
import com.example.ui.components.OurHomeFormTextField
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.ForestTeal
import com.example.ui.theme.ForestTealDark
import com.example.ui.theme.PeachInk
import com.example.ui.theme.PeachTint
import com.example.ui.theme.SageInk
import com.example.ui.theme.SageTint
import com.example.ui.theme.SkyMistInk
import com.example.ui.theme.SkyMistTint
import com.example.ui.viewmodel.HouseholdViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

@Composable
fun SettingsScreen(
    viewModel: HouseholdViewModel,
    household: Household,
    onOpenMembers: () -> Unit,
    onOpenBeneficiaries: () -> Unit,
    onOpenProviders: () -> Unit,
    onOpenSpreadsheetExport: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val members by viewModel.members.collectAsStateWithLifecycle()
    val beneficiaries by viewModel.beneficiaries.collectAsStateWithLifecycle()
    val providers by viewModel.providers.collectAsStateWithLifecycle()
    val role by viewModel.currentMemberRole.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    var showInviteQrDialog by remember { mutableStateOf(false) }
    var showEditHouseholdDialog by remember { mutableStateOf(false) }
    var showNotificationsPrefsDialog by remember { mutableStateOf(false) }
    var showAppPrefsDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    val lastSyncLabel = remember(household.lastSheetSyncAt, prefs.lastLocalBackupMillis) {
        val ms = household.lastSheetSyncAt?.toDate()?.time
            ?: prefs.lastLocalBackupMillis.takeIf { it > 0L }
        ms?.let {
            "Last sync: " + SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(it))
        } ?: "Ready for daily sync"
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Settings", style = MaterialTheme.typography.headlineMedium)
            }

            // Family Household Hero Card + Invite QR trigger
            item {
                Card(
                    onClick = { showInviteQrDialog = true },
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_household_home_1797580637379),
                            contentDescription = household.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = household.name,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "${members.size} member${if (members.size == 1) "" else "s"} • ${role.label} • Code: ${household.inviteCode}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (role == MemberRole.ADMIN) {
                            IconButton(onClick = { showEditHouseholdDialog = true }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit household", tint = ForestTeal)
                            }
                        }
                        Icon(Icons.Rounded.QrCode2, contentDescription = "Show Invite QR", tint = ForestTeal)
                    }
                }
            }

            item {
                SettingsRowCard(
                    icon = Icons.Rounded.Group,
                    iconBg = SkyMistTint,
                    iconInk = SkyMistInk,
                    title = "Members & Roles",
                    subtitle = members.joinToString(", ") { it.displayName }.ifBlank { "Manage access" },
                    onClick = onOpenMembers
                )
            }

            item {
                SettingsRowCard(
                    icon = Icons.Rounded.FamilyRestroom,
                    iconBg = PeachTint,
                    iconInk = PeachInk,
                    title = "Beneficiaries",
                    subtitle = beneficiaries.joinToString(", ") { it.name }.ifBlank { "Children, pets, properties" },
                    onClick = onOpenBeneficiaries
                )
            }

            item {
                SettingsRowCard(
                    icon = Icons.Rounded.Business,
                    iconBg = SageTint,
                    iconInk = SageInk,
                    title = "Provider Templates",
                    subtitle = "${providers.size} saved portals, contacts & vault tags",
                    onClick = onOpenProviders
                )
            }

            item {
                SettingsRowCard(
                    icon = Icons.Rounded.TableChart,
                    iconBg = EmeraldContainer,
                    iconInk = EmeraldSuccess,
                    title = "Export to Google Sheets",
                    subtitle = lastSyncLabel,
                    onClick = onOpenSpreadsheetExport
                )
            }

            item {
                SettingsRowCard(
                    icon = Icons.Rounded.Notifications,
                    iconBg = AmberGold.copy(alpha = 0.25f),
                    iconInk = PeachInk,
                    title = "Notifications & Cutoff Alerts",
                    subtitle = "${prefs.defaultLeadHours}h before deadlines • ${if (prefs.pushAlertsEnabled) "Enabled" else "Paused"}",
                    onClick = { showNotificationsPrefsDialog = true }
                )
            }

            item {
                SettingsRowCard(
                    icon = Icons.Rounded.DarkMode,
                    iconBg = MaterialTheme.colorScheme.surfaceVariant,
                    iconInk = MaterialTheme.colorScheme.onSurface,
                    title = "App Preferences",
                    subtitle = when (prefs.darkModeOverride) {
                        true -> "Dark theme"
                        false -> "Light theme"
                        null -> "Follow system theme"
                    },
                    onClick = { showAppPrefsDialog = true }
                )
            }

            item {
                SettingsRowCard(
                    icon = Icons.Rounded.Info,
                    iconBg = SageTint,
                    iconInk = SageInk,
                    title = "About OurHome",
                    subtitle = "Shared household operations & AI co-pilot",
                    onClick = { showAboutDialog = true }
                )
            }

            item {
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.leaveHousehold() },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Switch Home")
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Sign Out")
                    }
                }
            }
        }
    }

    if (showInviteQrDialog) {
        OurHomeFormModal(
            title = "Join ${household.name}",
            subtitle = "Scan the QR code or enter the 6-character code",
            icon = Icons.Rounded.QrCode2,
            iconBg = AmberGold.copy(alpha = 0.2f),
            iconTint = AmberGold,
            containerColor = ForestTealDark,
            contentColor = Color.White,
            onDismiss = { showInviteQrDialog = false },
            footer = {
                OutlinedButton(
                    onClick = {
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "Join ${household.name} on OurHome! Enter invite code: ${household.inviteCode}"
                            )
                        }
                        runCatching { context.startActivity(Intent.createChooser(share, "Share Invite Code")) }
                    },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, tint = AmberGold, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share Invite", color = Color.White)
                }
                Button(
                    onClick = { showInviteQrDialog = false },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmberGold,
                        contentColor = ForestTealDark
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Done", fontWeight = FontWeight.Bold)
                }
            }
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                OurHomeEmblem(modifier = Modifier.size(44.dp), color = AmberGold)
                InviteQrMatrixCanvas(
                    inviteCode = household.inviteCode,
                    modifier = Modifier.size(196.dp)
                )
                Surface(
                    onClick = {
                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cb.setPrimaryClip(ClipData.newPlainText("Invite code", household.inviteCode))
                        viewModel.showMessage("Invite code ${household.inviteCode} copied")
                    },
                    color = Color.White.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = household.inviteCode,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Spacer(Modifier.width(12.dp))
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy code", tint = AmberGold)
                    }
                }
            }
        }
    }

    if (showEditHouseholdDialog) {
        var nextName by remember(household.name) { mutableStateOf(household.name) }
        var nextHours by remember(household.inactivityReminderHours) { mutableLongStateOf(household.inactivityReminderHours) }
        OurHomeFormModal(
            title = "Household Settings",
            subtitle = "Manage your home name & review reminders",
            icon = Icons.Rounded.Home,
            iconBg = SageTint,
            iconTint = SageInk,
            onDismiss = { showEditHouseholdDialog = false },
            footer = {
                OutlinedButton(
                    onClick = { showEditHouseholdDialog = false },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        viewModel.updateHouseholdSettings(nextName, nextHours) {
                            showEditHouseholdDialog = false
                        }
                    },
                    enabled = nextName.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Save Changes")
                }
            }
        ) {
            FormSectionCard(title = "Home Identity", icon = Icons.Rounded.Edit) {
                OurHomeFormTextField(
                    value = nextName,
                    onValueChange = { nextName = it },
                    label = "Household Name",
                    placeholder = "e.g. The Johnson Family",
                    leadingIcon = Icons.Rounded.Home
                )
            }

            FormSectionCard(title = "Routine Inactivity Alert", icon = Icons.Rounded.Schedule) {
                Text(
                    text = "Remind members if routines haven't been synced or reviewed within:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(24L to "24h", 48L to "48h", 72L to "72h", 168L to "7 days").forEach { (hrs, lbl) ->
                        FilterChip(
                            selected = nextHours == hrs,
                            onClick = { nextHours = hrs },
                            label = { Text(lbl) }
                        )
                    }
                }
            }
        }
    }

    if (showNotificationsPrefsDialog) {
        NotificationSettingsDialog(
            leadHours = prefs.defaultLeadHours,
            pushEnabled = prefs.pushAlertsEnabled,
            onLeadHoursChange = { viewModel.setDefaultLeadHours(it) },
            onTogglePush = { viewModel.setPushAlertsEnabled(it) },
            onSendInactivityPrompt = { viewModel.sendInactivityTestAlert() },
            onDismiss = { showNotificationsPrefsDialog = false }
        )
    }

    if (showAppPrefsDialog) {
        OurHomeFormModal(
            title = "Appearance",
            subtitle = "Choose how OurHome looks on this device",
            icon = Icons.Rounded.DarkMode,
            iconBg = MaterialTheme.colorScheme.surfaceVariant,
            iconTint = MaterialTheme.colorScheme.onSurface,
            onDismiss = { showAppPrefsDialog = false },
            footer = {
                Button(
                    onClick = { showAppPrefsDialog = false },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Done")
                }
            }
        ) {
            ModalOptionCard(
                title = "Follow System Theme",
                subtitle = "Automatically match your device display settings",
                icon = Icons.Rounded.SettingsBrightness,
                iconBg = SkyMistTint,
                iconTint = SkyMistInk,
                selected = prefs.darkModeOverride == null,
                onClick = { viewModel.setDarkModeOverride(null) }
            )
            ModalOptionCard(
                title = "Warm Linen Light",
                subtitle = "Soft cream canvas with forest teal and pastel accents",
                icon = Icons.Rounded.LightMode,
                iconBg = AmberGold.copy(alpha = 0.25f),
                iconTint = PeachInk,
                selected = prefs.darkModeOverride == false,
                onClick = { viewModel.setDarkModeOverride(false) }
            )
            ModalOptionCard(
                title = "Evergreen Dark",
                subtitle = "Deep slate-teal surfaces for comfortable evening viewing",
                icon = Icons.Rounded.DarkMode,
                iconBg = SageTint,
                iconTint = SageInk,
                selected = prefs.darkModeOverride == true,
                onClick = { viewModel.setDarkModeOverride(true) }
            )
        }
    }

    if (showAboutDialog) {
        OurHomeFormModal(
            title = "About OurHome",
            subtitle = "Shared household operations & AI co-pilot",
            icon = Icons.Rounded.Info,
            iconBg = SageTint,
            iconTint = SageInk,
            onDismiss = { showAboutDialog = false },
            footer = {
                Button(
                    onClick = { showAboutDialog = false },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Close")
                }
            }
        ) {
            Surface(
                color = ForestTealDark,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OurHomeEmblem(modifier = Modifier.size(46.dp), color = AmberGold)
                    Text(
                        text = "OurHome",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Text(
                        text = "Plan. Share. Get it done.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AmberGold,
                        textAlign = TextAlign.Center
                    )
                }
            }
            FormSectionCard(title = "Zero Single-Point-of-Failure", icon = Icons.Rounded.FamilyRestroom) {
                Text(
                    text = "Designed so any household member can pick up and finish any task, routine, or goal by pairing it with portals, contacts, vault references, and clear step-by-step instructions.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SettingsRowCard(
    icon: ImageVector,
    iconBg: Color,
    iconInk: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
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
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = iconInk, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
        }
    }
}

@Composable
private fun NotificationSettingsDialog(
    leadHours: Long,
    pushEnabled: Boolean,
    onLeadHoursChange: (Long) -> Unit,
    onTogglePush: (Boolean) -> Unit,
    onSendInactivityPrompt: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        onTogglePush(granted)
    }

    OurHomeFormModal(
        title = "Notifications & Alerts",
        subtitle = "Deadlines, cutoffs & routine check-ins",
        icon = Icons.Rounded.Notifications,
        iconBg = AmberGold.copy(alpha = 0.25f),
        iconTint = PeachInk,
        onDismiss = onDismiss,
        footer = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Done")
            }
        }
    ) {
        FormSectionCard(title = "Push Cutoff Reminders", icon = Icons.Rounded.NotificationsActive) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Enable Cutoff Alerts",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text = "Send reminders before strict deadlines & school cutoffs",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = pushEnabled,
                    onCheckedChange = { enable ->
                        if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) onTogglePush(true)
                            else notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            onTogglePush(enable)
                        }
                    }
                )
            }
        }

        FormSectionCard(title = "Default Reminder Lead Time", icon = Icons.Rounded.Schedule) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Alert before deadline",
                    style = MaterialTheme.typography.bodyMedium
                )
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "${leadHours}h before",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            Slider(
                value = leadHours.toFloat(),
                onValueChange = { onLeadHoursChange(it.roundToLong().coerceIn(1L, 24L)) },
                valueRange = 1f..24f
            )
        }

        FormSectionCard(title = "Routine Review Check-In", icon = Icons.Rounded.CheckCircleOutline) {
            Text(
                text = "Send a household notification prompting everyone to review routines.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = onSendInactivityPrompt,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Post Routine Review Check-In")
            }
        }
    }
}

@Composable
fun MembersScreen(
    viewModel: HouseholdViewModel,
    household: Household,
    onNavigateBack: () -> Unit
) {
    val members by viewModel.members.collectAsStateWithLifecycle()
    val myRole by viewModel.currentMemberRole.collectAsStateWithLifecycle()
    val isAdmin = myRole == MemberRole.ADMIN
    var memberToRemove by remember { mutableStateOf<com.example.model.HouseholdMember?>(null) }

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
                Text("Members & Roles", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.size(48.dp))
            }

            Spacer(Modifier.height(10.dp))

            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(members, key = { it.userId }) { m ->
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                MemberAvatarBadge(name = m.displayName, photoUrl = m.photoUrl, size = 38.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(m.displayName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = if (m.userId == household.ownerId) "Household Owner" else m.roleEnum.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isAdmin && m.userId != household.ownerId) {
                                    IconButton(onClick = { memberToRemove = m }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove ${m.displayName}")
                                    }
                                }
                            }
                            if (isAdmin && m.userId != household.ownerId) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MemberRole.entries.forEach { r ->
                                        FilterChip(
                                            selected = m.roleEnum == r,
                                            onClick = { viewModel.updateMemberRole(m.userId, r) },
                                            label = { Text(r.label) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    memberToRemove?.let { target ->
        OurHomeFormModal(
            title = "Remove Member?",
            subtitle = "Access change for ${household.name}",
            icon = Icons.Rounded.PersonRemove,
            iconBg = MaterialTheme.colorScheme.errorContainer,
            iconTint = MaterialTheme.colorScheme.error,
            onDismiss = { memberToRemove = null },
            footer = {
                OutlinedButton(
                    onClick = { memberToRemove = null },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        viewModel.removeMember(target.userId, target.displayName)
                        memberToRemove = null
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Remove")
                }
            }
        ) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Remove ${target.displayName} from ${household.name}? They will immediately lose access to shared tasks, routines, and saved provider portals.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }
    }
}

@Composable
fun BeneficiariesScreen(
    viewModel: HouseholdViewModel,
    onNavigateBack: () -> Unit
) {
    val beneficiaries by viewModel.beneficiaries.collectAsStateWithLifecycle()
    val role by viewModel.currentMemberRole.collectAsStateWithLifecycle()
    val canWrite = role != MemberRole.READ_ONLY

    var editing by remember { mutableStateOf<Beneficiary?>(null) }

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
                Text("Beneficiaries", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.size(48.dp))
            }

            Spacer(Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(beneficiaries, key = { it.id }) { b ->
                    Card(
                        onClick = { if (canWrite) editing = b },
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MemberAvatarBadge(name = b.name, photoUrl = null, size = 38.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(b.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = buildString {
                                        append(b.typeEnum.label)
                                        if (!b.notes.isNullOrBlank()) append(" • ${b.notes}")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (canWrite && b.name != "Whole Family") {
                                IconButton(onClick = { viewModel.deleteBeneficiary(b.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete")
                                }
                            }
                        }
                    }
                }
            }

            if (canWrite) {
                Button(
                    onClick = { editing = Beneficiary() },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Add Beneficiary")
                }
            }
        }
    }

    editing?.let { initial ->
        var name by remember { mutableStateOf(initial.name) }
        var type by remember { mutableStateOf(initial.typeEnum) }
        var notes by remember { mutableStateOf(initial.notes.orEmpty()) }

        OurHomeFormModal(
            title = if (initial.id.isBlank()) "New Beneficiary" else "Edit Beneficiary",
            subtitle = "Track tasks & goals by child, pet, or home asset",
            icon = Icons.Rounded.FamilyRestroom,
            iconBg = PeachTint,
            iconTint = PeachInk,
            onDismiss = { editing = null },
            footer = {
                OutlinedButton(
                    onClick = { editing = null },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        viewModel.saveBeneficiary(
                            initial.copy(
                                name = name.trim(),
                                type = type.name,
                                notes = notes.trim().ifBlank { null }
                            )
                        ) { editing = null }
                    },
                    enabled = name.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Save Beneficiary")
                }
            }
        ) {
            FormSectionCard(title = "Beneficiary Details", icon = Icons.Rounded.Person) {
                OurHomeFormTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "Name",
                    placeholder = "e.g. Daniel, Max, Oak St Rental",
                    leadingIcon = Icons.Rounded.Badge
                )
                Text(
                    text = "Type",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BeneficiaryType.entries.forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = { type = t },
                            label = { Text(t.label) }
                        )
                    }
                }
            }

            FormSectionCard(title = "Helpful Context", icon = Icons.Rounded.Notes) {
                OurHomeFormTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = "Notes (Optional)",
                    placeholder = "e.g. Year 4, Allergies, Policy ID",
                    singleLine = false,
                    minLines = 2,
                    maxLines = 4
                )
            }
        }
    }
}

@Composable
fun SpreadsheetExportScreen(
    viewModel: HouseholdViewModel,
    household: Household,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val items by viewModel.items.collectAsStateWithLifecycle()
    val latestBackup by viewModel.latestBackup.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    val saveCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            val summary = viewModel.exportSpreadsheetNow()
            if (summary != null) {
                runCatching {
                    val fileContent = java.io.File(summary.filePath).readText()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(fileContent.toByteArray(Charsets.UTF_8))
                    }
                    viewModel.showMessage("Saved CSV spreadsheet for Google Sheets import")
                }
            }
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text("Spreadsheet Backup & Sync", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.size(48.dp))
            }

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
                            Text("Automated Daily Backup", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Snapshots active tasks, routines, values, and completed history daily as Google Sheets-ready CSV.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = household.sheetSyncEnabled && prefs.autoDailySheetBackup,
                            onCheckedChange = { viewModel.toggleDailySheetSync(it) }
                        )
                    }

                    Surface(
                        color = EmeraldContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Items ready for archive: ${items.size} total (${items.count { it.status == "COMPLETED" }} completed)",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = EmeraldSuccess,
                            modifier = Modifier.padding(12.dp)
                        )
                    }

                    Button(
                        onClick = {
                            val summary = viewModel.exportSpreadsheetNow()
                            if (summary != null) {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/csv"
                                    putExtra(Intent.EXTRA_STREAM, summary.shareUri)
                                    putExtra(Intent.EXTRA_SUBJECT, "${household.name} OurHome Backup")
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(shareIntent, "Open in Google Sheets or Share"))
                                }
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("export_now_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Export Now to Google Sheets / CSV")
                    }

                    OutlinedButton(
                        onClick = {
                            val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                            saveCsvLauncher.launch("OurHome_${household.name.replace(" ", "_")}_$stamp.csv")
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Save CSV Copy to Device")
                    }
                }
            }

            latestBackup?.let { b ->
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Latest Snapshot: ${b.fileName}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        Text(
                            text = "${b.activeTodos} To-Dos • ${b.routinesCount} Routines • ${b.valuesCount} Values • ${b.completedCount} Completed",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = b.previewCsvLines.joinToString("\n"),
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
