package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.UUID

enum class ModuleType(val label: String) {
    TODO("To-Dos"),
    ROUTINE("Routines"),
    VALUE("Values");

    companion object {
        fun safeValueOf(raw: String?): ModuleType =
            entries.firstOrNull { it.name == raw } ?: TODO
    }
}

enum class TaskStatus(val label: String) {
    NOT_STARTED("Not Started"),
    IN_PROGRESS("In Progress"),
    WAITING_ON_REPLY("Waiting On Reply"),
    COMPLETED("Completed");

    companion object {
        fun safeValueOf(raw: String?): TaskStatus =
            entries.firstOrNull { it.name == raw } ?: NOT_STARTED
    }
}

enum class TaskPriority(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High"),
    URGENT("Urgent");

    companion object {
        fun safeValueOf(raw: String?): TaskPriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class HouseholdCategory(val label: String) {
    SCHOOL_CLUBS("School & Clubs"),
    MUSIC_CREATIVE("Music & Creative"),
    HOLIDAYS_EVENTS("Holidays & Events"),
    FINANCE_LEGAL("Finance & Legal"),
    CHILD_DEVELOPMENT("Child Development"),
    HEALTH_MEDICAL("Health & Medical"),
    HOME_MAINTENANCE("Home Maintenance"),
    GENERAL("General");

    companion object {
        fun safeValueOf(raw: String?): HouseholdCategory =
            entries.firstOrNull { it.name == raw } ?: GENERAL
    }
}

enum class MemberRole(val label: String) {
    ADMIN("Admin"),
    MEMBER("Member"),
    READ_ONLY("Read-Only");

    companion object {
        fun safeValueOf(raw: String?): MemberRole =
            entries.firstOrNull { it.name == raw } ?: MEMBER
    }
}

enum class BeneficiaryType(val label: String) {
    CHILD("Child"),
    ADULT("Adult"),
    PET("Pet"),
    PROPERTY("Property"),
    FAMILY("Whole Family");

    companion object {
        fun safeValueOf(raw: String?): BeneficiaryType =
            entries.firstOrNull { it.name == raw } ?: FAMILY
    }
}

enum class NotificationType(val label: String) {
    CUTOFF("Cutoff Alert"),
    REASSIGNED("Reassigned"),
    COMPLETED("Completed"),
    AI_SUGGESTION("AI Suggestion"),
    FOLLOW_UP("Follow-Up"),
    INACTIVITY("Inactivity");

    companion object {
        fun safeValueOf(raw: String?): NotificationType =
            entries.firstOrNull { it.name == raw } ?: AI_SUGGESTION
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val photoUrl: String? = null,
    val activeHouseholdId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Household(
    @DocumentId val id: String = "",
    val name: String = "",
    val inviteCode: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val adminUids: List<String> = emptyList(),
    val sheetSyncEnabled: Boolean = true,
    val lastSheetSyncAt: Timestamp? = null,
    val inactivityReminderHours: Long = 72L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class HouseholdMember(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    val role: String = MemberRole.MEMBER.name,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val roleEnum: MemberRole get() = MemberRole.safeValueOf(role)
}

@Keep
@IgnoreExtraProperties
data class Beneficiary(
    @DocumentId val id: String = "",
    val name: String = "",
    val type: String = BeneficiaryType.FAMILY.name,
    val notes: String? = null,
    val memberUids: List<String> = emptyList(),
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val typeEnum: BeneficiaryType get() = BeneficiaryType.safeValueOf(type)
}

@Keep
@IgnoreExtraProperties
data class ProviderTemplate(
    @DocumentId val id: String = "",
    val name: String = "",
    val category: String = HouseholdCategory.GENERAL.name,
    val portalUrl: String? = null,
    val contactName: String? = null,
    val contactPhone: String? = null,
    val contactEmail: String? = null,
    val vaultTag: String? = null,
    val referenceCode: String? = null,
    val defaultInstructions: String? = null,
    val memberUids: List<String> = emptyList(),
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: HouseholdCategory get() = HouseholdCategory.safeValueOf(category)
}

@Keep
@IgnoreExtraProperties
data class HouseholdItem(
    @DocumentId val id: String = "",
    val householdId: String = "",
    val moduleType: String = ModuleType.TODO.name,
    val title: String = "",
    val status: String = TaskStatus.NOT_STARTED.name,
    val priority: String = TaskPriority.MEDIUM.name,
    val category: String = HouseholdCategory.GENERAL.name,
    val assigneeUid: String? = null,
    val assigneeName: String? = null,
    val beneficiaryId: String? = null,
    val beneficiaryName: String = "Whole Family",
    val providerId: String? = null,
    val providerName: String? = null,
    val dueDateMillis: Long? = null,
    val cutoffRule: String? = null,
    val reminderLeadHours: Long = 2L,
    val recurrenceCadence: String? = null,
    val goalProgressCurrent: Long = 0L,
    val goalProgressTarget: Long = 1L,
    val portalUrl: String? = null,
    val contactName: String? = null,
    val contactPhone: String? = null,
    val contactEmail: String? = null,
    val vaultTag: String? = null,
    val referenceCode: String? = null,
    val instructionsMarkdown: String? = null,
    val waitingSinceMillis: Long? = null,
    val memberUids: List<String> = emptyList(),
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val moduleTypeEnum: ModuleType get() = ModuleType.safeValueOf(moduleType)
    val statusEnum: TaskStatus get() = TaskStatus.safeValueOf(status)
    val priorityEnum: TaskPriority get() = TaskPriority.safeValueOf(priority)
    val categoryEnum: HouseholdCategory get() = HouseholdCategory.safeValueOf(category)
}

@Keep
@IgnoreExtraProperties
data class NotificationItem(
    @DocumentId val id: String = "",
    val type: String = NotificationType.AI_SUGGESTION.name,
    val title: String = "",
    val body: String = "",
    val relatedItemId: String? = null,
    val targetUid: String? = null,
    val read: Boolean = false,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val typeEnum: NotificationType get() = NotificationType.safeValueOf(type)
}

enum class CaptureSource(val displayLabel: String, val badgeText: String) {
    TEXT("smart text", "From Smart Text"),
    VOICE("voice note", "From Voice Note"),
    IMAGE("photo scan", "From Photo Scan"),
    PDF("PDF document", "From PDF Scan"),
    EMAIL_SHARE("shared email", "From Shared Content")
}

data class ParsedTaskDraft(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val moduleType: ModuleType = ModuleType.TODO,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val category: HouseholdCategory = HouseholdCategory.GENERAL,
    val assigneeName: String? = null,
    val beneficiaryName: String = "Whole Family",
    val providerName: String? = null,
    val dueDateIsoOrLabel: String? = null,
    val dueDateMillis: Long? = null,
    val cutoffRule: String? = null,
    val reminderLeadHours: Long = 2L,
    val recurrenceCadence: String? = null,
    val portalUrl: String? = null,
    val contactName: String? = null,
    val contactPhone: String? = null,
    val contactEmail: String? = null,
    val vaultTag: String? = null,
    val referenceCode: String? = null,
    val instructionsMarkdown: String? = null
)

data class WorkloadSuggestion(
    val summary: String,
    val itemId: String,
    val itemTitle: String,
    val suggestedAssigneeUid: String,
    val suggestedAssigneeName: String,
    val reason: String
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
