package com.example.ui.viewmodel

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiCoPilotRepository
import com.example.data.AppPreferences
import com.example.data.HouseholdRepository
import com.example.data.PreferencesRepository
import com.example.export.BackupFileSummary
import com.example.export.SpreadsheetBackupEngine
import com.example.model.Beneficiary
import com.example.model.CaptureSource
import com.example.model.Household
import com.example.model.HouseholdCategory
import com.example.model.HouseholdItem
import com.example.model.HouseholdMember
import com.example.model.MemberRole
import com.example.model.ModuleType
import com.example.model.NotificationItem
import com.example.model.NotificationType
import com.example.model.ParsedTaskDraft
import com.example.model.ProviderTemplate
import com.example.model.TaskPriority
import com.example.model.TaskStatus
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.WorkloadSuggestion
import com.example.notifications.CutoffReminderScheduler
import com.example.share.IncomingSharePayload
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AssigneeFilter {
    data object All : AssigneeFilter
    data object MyTasks : AssigneeFilter
    data object Unassigned : AssigneeFilter
    data class Member(val uid: String, val name: String) : AssigneeFilter
}

data class DashboardFilters(
    val moduleType: ModuleType = ModuleType.TODO,
    val assignee: AssigneeFilter = AssigneeFilter.All,
    val beneficiaryName: String? = null,
    val category: HouseholdCategory? = null,
    val priority: TaskPriority? = null,
    val showCompleted: Boolean = true,
    val searchQuery: String = ""
)

sealed interface AiTaskParseState {
    data object Idle : AiTaskParseState
    data class Loading(val label: String = "Smart parsing...") : AiTaskParseState
    data class SingleParsed(val draft: ParsedTaskDraft, val source: CaptureSource) : AiTaskParseState
    data class MultiParsed(
        val drafts: List<ParsedTaskDraft>,
        val selectedIds: Set<String>,
        val source: CaptureSource
    ) : AiTaskParseState {
        val selectedDrafts: List<ParsedTaskDraft>
            get() = drafts.filter { it.id in selectedIds }
    }
    data class Error(val message: String) : AiTaskParseState
}

@OptIn(ExperimentalCoroutinesApi::class)
class HouseholdViewModel(
    private val repository: HouseholdRepository,
    private val aiRepository: AiCoPilotRepository,
    private val preferencesRepository: PreferencesRepository,
    private val reminderScheduler: CutoffReminderScheduler,
    private val backupEngine: SpreadsheetBackupEngine,
    val currentUserId: String
) : ViewModel() {

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _filters = MutableStateFlow(DashboardFilters())
    val filters: StateFlow<DashboardFilters> = _filters.asStateFlow()

    private val _aiParseState = MutableStateFlow<AiTaskParseState>(AiTaskParseState.Idle)
    val aiParseState: StateFlow<AiTaskParseState> = _aiParseState.asStateFlow()

    private val _aiMessageDraft = MutableStateFlow<UiState<String>?>(null)
    val aiMessageDraft: StateFlow<UiState<String>?> = _aiMessageDraft.asStateFlow()

    private val _workloadState = MutableStateFlow<UiState<Pair<String, List<WorkloadSuggestion>>>?>(null)
    val workloadState: StateFlow<UiState<Pair<String, List<WorkloadSuggestion>>>?> = _workloadState.asStateFlow()

    private val _latestBackup = MutableStateFlow<BackupFileSummary?>(null)
    val latestBackup: StateFlow<BackupFileSummary?> = _latestBackup.asStateFlow()

    private val _incomingShare = MutableStateFlow<IncomingSharePayload?>(null)
    val incomingShare: StateFlow<IncomingSharePayload?> = _incomingShare.asStateFlow()

    private var lastAutoParsedShareId: String? = null

    val preferences: StateFlow<AppPreferences> = preferencesRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppPreferences())

    private fun <T> Flow<T>.toUiStateFlow(initial: UiState<T> = UiState.Loading, fallbackError: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                emit(UiState.Error(root.localizedMessage ?: fallbackError))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), initial)

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .toUiStateFlow(fallbackError = "Failed to load user profile")

    val activeHouseholdId: StateFlow<String?> = userProfileState
        .map { state -> (state as? UiState.Success)?.data?.activeHouseholdId }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val householdState: StateFlow<UiState<Household?>> = activeHouseholdId
        .flatMapLatest { hhId ->
            if (hhId.isNullOrBlank()) flowOf(null) else repository.observeHousehold(hhId)
        }
        .toUiStateFlow(fallbackError = "Failed to load household")

    val members: StateFlow<List<HouseholdMember>> = activeHouseholdId
        .flatMapLatest { hhId ->
            if (hhId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeMembers(hhId).catch { emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val beneficiaries: StateFlow<List<Beneficiary>> = activeHouseholdId
        .flatMapLatest { hhId ->
            if (hhId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeBeneficiaries(hhId).catch { emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val providers: StateFlow<List<ProviderTemplate>> = activeHouseholdId
        .flatMapLatest { hhId ->
            if (hhId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeProviders(hhId).catch { emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val itemsState: StateFlow<UiState<List<HouseholdItem>>> = activeHouseholdId
        .flatMapLatest { hhId ->
            if (hhId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeItems(hhId)
        }
        .toUiStateFlow(fallbackError = "Failed to load household items")

    val items: StateFlow<List<HouseholdItem>> = itemsState
        .map { (it as? UiState.Success)?.data.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val notifications: StateFlow<List<NotificationItem>> = activeHouseholdId
        .flatMapLatest { hhId ->
            if (hhId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeNotifications(hhId).catch { emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val filteredItems: StateFlow<List<HouseholdItem>> = combine(items, filters) { allItems, f ->
        val query = f.searchQuery.trim()
        allItems
            .filter { it.moduleTypeEnum == f.moduleType }
            .filter { item ->
                when (val a = f.assignee) {
                    AssigneeFilter.All -> true
                    AssigneeFilter.MyTasks -> item.assigneeUid == currentUserId
                    AssigneeFilter.Unassigned -> item.assigneeUid.isNullOrBlank()
                    is AssigneeFilter.Member -> item.assigneeUid == a.uid
                }
            }
            .filter { f.beneficiaryName == null || it.beneficiaryName.equals(f.beneficiaryName, ignoreCase = true) }
            .filter { f.category == null || it.categoryEnum == f.category }
            .filter { f.priority == null || it.priorityEnum == f.priority }
            .filter { f.showCompleted || it.statusEnum != TaskStatus.COMPLETED }
            .filter { item ->
                query.isEmpty() ||
                    item.title.contains(query, ignoreCase = true) ||
                    item.beneficiaryName.contains(query, ignoreCase = true) ||
                    item.providerName.orEmpty().contains(query, ignoreCase = true) ||
                    item.assigneeName.orEmpty().contains(query, ignoreCase = true) ||
                    item.referenceCode.orEmpty().contains(query, ignoreCase = true)
            }
            .sortedWith(
                compareBy<HouseholdItem> { it.statusEnum == TaskStatus.COMPLETED }
                    .thenByDescending { it.priorityEnum.ordinal }
                    .thenBy { it.dueDateMillis ?: Long.MAX_VALUE }
            )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // Items stuck in WAITING_ON_REPLY for > 72 hours
    val overdueFollowUpItems: StateFlow<List<HouseholdItem>> = items
        .map { list ->
            val cutoffMs = System.currentTimeMillis() - (72L * 3_600_000L)
            list.filter {
                it.statusEnum == TaskStatus.WAITING_ON_REPLY &&
                    (it.waitingSinceMillis ?: Long.MAX_VALUE) <= cutoffMs
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // Active items untouched longer than household.inactivityReminderHours
    val staleInactivityItems: StateFlow<List<HouseholdItem>> = combine(householdState, items) { hhState, list ->
        val hh = (hhState as? UiState.Success)?.data ?: return@combine emptyList()
        val thresholdMs = hh.inactivityReminderHours.coerceAtLeast(1L) * 3_600_000L
        val cutoff = System.currentTimeMillis() - thresholdMs
        list.filter { item ->
            item.moduleTypeEnum != ModuleType.VALUE &&
                item.statusEnum != TaskStatus.COMPLETED &&
                item.statusEnum != TaskStatus.WAITING_ON_REPLY &&
                ((item.updatedAt?.toDate()?.time ?: item.createdAt?.toDate()?.time ?: Long.MAX_VALUE) <= cutoff)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val currentMemberRole: StateFlow<MemberRole> = members
        .map { list -> list.firstOrNull { it.userId == currentUserId }?.roleEnum ?: MemberRole.MEMBER }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), MemberRole.MEMBER)

    private var lastSyncedMemberSet: Set<String> = emptySet()
    private var dailyBackupCheckedForHousehold: String? = null

    init {
        viewModelScope.launch {
            repository.ensureUserProfile()
        }

        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            _latestBackup.value = backupEngine.loadLatestBackupFromDisk()
        }

        // Propagate new household members to existing subcollection docs (skip READ_ONLY members)
        viewModelScope.launch {
            combine(householdState, currentMemberRole) { state, role -> state to role }
                .collect { (state, role) ->
                    val hh = (state as? UiState.Success)?.data ?: return@collect
                    val set = hh.memberUids.toSet()
                    if (role != MemberRole.READ_ONLY && set.isNotEmpty() && set != lastSyncedMemberSet) {
                        lastSyncedMemberSet = set
                        repository.syncMemberUidsAcrossHousehold(hh.id, hh.memberUids)
                    }
                }
        }

        // Schedule local cutoff alarms & run daily spreadsheet backup check
        viewModelScope.launch {
            combine(householdState, items, preferences) { hhState, itemList, prefs ->
                Triple((hhState as? UiState.Success)?.data, itemList, prefs)
            }.collect { (hh, itemList, prefs) ->
                if (prefs.pushAlertsEnabled) {
                    itemList.forEach { reminderScheduler.scheduleCutoffReminder(it) }
                }
                if (hh != null && hh.sheetSyncEnabled && prefs.autoDailySheetBackup &&
                    dailyBackupCheckedForHousehold != hh.id && itemList.isNotEmpty()
                ) {
                    val oneDayMs = 24L * 3_600_000L
                    if (System.currentTimeMillis() - prefs.lastLocalBackupMillis > oneDayMs) {
                        dailyBackupCheckedForHousehold = hh.id
                        val summary = backupEngine.exportSnapshot(hh, itemList, isDailyAuto = true)
                        _latestBackup.value = summary
                        preferencesRepository.setLastLocalBackupMillis(summary.createdAtMillis)
                        repository.updateHouseholdSheetSync(hh.id, markSyncedNow = true)
                    } else {
                        dailyBackupCheckedForHousehold = hh.id
                    }
                }
            }
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    // --- Filters ---

    fun selectModule(moduleType: ModuleType) {
        _filters.value = _filters.value.copy(moduleType = moduleType)
    }

    fun setAssigneeFilter(filter: AssigneeFilter) {
        _filters.value = _filters.value.copy(assignee = filter)
    }

    fun setBeneficiaryFilter(name: String?) {
        _filters.value = _filters.value.copy(beneficiaryName = name)
    }

    fun setCategoryFilter(category: HouseholdCategory?) {
        _filters.value = _filters.value.copy(category = category)
    }

    fun setPriorityFilter(priority: TaskPriority?) {
        _filters.value = _filters.value.copy(priority = priority)
    }

    fun setSearchQuery(query: String) {
        _filters.value = _filters.value.copy(searchQuery = query)
    }

    fun toggleShowCompleted() {
        _filters.value = _filters.value.copy(showCompleted = !_filters.value.showCompleted)
    }

    fun clearAllFilters() {
        _filters.value = DashboardFilters(moduleType = _filters.value.moduleType)
    }

    // --- Household Setup ---

    fun createHousehold(name: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createHousehold(name)
            _isBusy.value = false
            res.onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to create household" }
                .onSuccess { _snackbarMessage.value = "Household created! Share your 6-character code." }
        }
    }

    fun joinHousehold(code: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.joinHouseholdByInviteCode(code)
            _isBusy.value = false
            res.onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to join household" }
                .onSuccess { _snackbarMessage.value = "Welcome home! Syncing household tasks..." }
        }
    }

    fun leaveHousehold() {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.leaveActiveHousehold()
            _isBusy.value = false
            res.onFailure { _snackbarMessage.value = it.localizedMessage ?: "Unable to switch household" }
        }
    }

    // --- Items CRUD ---

    fun createItem(item: HouseholdItem, onDone: (String) -> Unit = {}) {
        val hh = (householdState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createItem(hh.id, hh.memberUids, item)
            _isBusy.value = false
            res.onSuccess { id ->
                if (preferences.value.pushAlertsEnabled) {
                    reminderScheduler.scheduleCutoffReminder(item.copy(id = id))
                }
                _snackbarMessage.value = "Saved \"${item.title}\""
                onDone(id)
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Could not save task"
            }
        }
    }

    fun createItemsFromDrafts(
        drafts: List<ParsedTaskDraft>,
        source: CaptureSource? = null,
        onDone: () -> Unit = {}
    ) {
        if (drafts.isEmpty()) return
        val hh = (householdState.value as? UiState.Success)?.data ?: return
        val memberList = members.value
        val benList = beneficiaries.value
        val provList = providers.value
        val defaultLead = preferences.value.defaultLeadHours
        val pushEnabled = preferences.value.pushAlertsEnabled

        viewModelScope.launch {
            _isBusy.value = true
            var savedCount = 0
            drafts.forEach { d ->
                val matchedMember = d.assigneeName?.let { name ->
                    memberList.firstOrNull {
                        it.displayName.equals(name, ignoreCase = true) ||
                            it.displayName.contains(name, ignoreCase = true)
                    }
                }
                val matchedBen = benList.firstOrNull {
                    it.name.equals(d.beneficiaryName, ignoreCase = true)
                }
                val matchedProv = d.providerName?.let { pName ->
                    provList.firstOrNull { it.name.equals(pName, ignoreCase = true) }
                }

                val item = HouseholdItem(
                    householdId = hh.id,
                    moduleType = d.moduleType.name,
                    title = d.title,
                    status = TaskStatus.NOT_STARTED.name,
                    priority = d.priority.name,
                    category = d.category.name,
                    assigneeUid = matchedMember?.userId,
                    assigneeName = matchedMember?.displayName ?: d.assigneeName,
                    beneficiaryId = matchedBen?.id,
                    beneficiaryName = matchedBen?.name ?: d.beneficiaryName,
                    providerId = matchedProv?.id,
                    providerName = matchedProv?.name ?: d.providerName,
                    dueDateMillis = d.dueDateMillis,
                    cutoffRule = d.cutoffRule,
                    reminderLeadHours = if (d.reminderLeadHours > 0) d.reminderLeadHours else defaultLead,
                    recurrenceCadence = d.recurrenceCadence,
                    goalProgressCurrent = 0L,
                    goalProgressTarget = if (d.moduleType == ModuleType.VALUE) 7L else 1L,
                    portalUrl = d.portalUrl ?: matchedProv?.portalUrl,
                    contactName = d.contactName ?: matchedProv?.contactName,
                    contactPhone = d.contactPhone ?: matchedProv?.contactPhone,
                    contactEmail = d.contactEmail ?: matchedProv?.contactEmail,
                    vaultTag = d.vaultTag ?: matchedProv?.vaultTag,
                    referenceCode = d.referenceCode ?: matchedProv?.referenceCode,
                    instructionsMarkdown = d.instructionsMarkdown ?: matchedProv?.defaultInstructions
                )
                repository.createItem(hh.id, hh.memberUids, item).onSuccess { id ->
                    savedCount++
                    if (pushEnabled) {
                        reminderScheduler.scheduleCutoffReminder(item.copy(id = id))
                    }
                }
            }
            _isBusy.value = false
            val sourceSuffix = source?.displayLabel?.let { " from $it" }.orEmpty()
            _snackbarMessage.value = if (savedCount == 1) {
                "Added 1 task$sourceSuffix"
            } else {
                "Added $savedCount tasks$sourceSuffix"
            }
            onDone()
        }
    }

    fun updateItemStatus(item: HouseholdItem, newStatus: TaskStatus) {
        val hh = (householdState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            val res = repository.updateItemStatus(hh.id, item, newStatus, hh.memberUids)
            res.onSuccess {
                if (newStatus == TaskStatus.COMPLETED) reminderScheduler.cancelReminder(item.id)
                _snackbarMessage.value = "Status: ${newStatus.label}"
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to update status"
            }
        }
    }

    fun advanceRoutineCycle(item: HouseholdItem) {
        val hh = (householdState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.advanceRoutineNextCycle(hh.id, item)
            _isBusy.value = false
            res.onSuccess { nextDue ->
                if (preferences.value.pushAlertsEnabled) {
                    reminderScheduler.scheduleCutoffReminder(
                        item.copy(status = TaskStatus.NOT_STARTED.name, dueDateMillis = nextDue)
                    )
                }
                _snackbarMessage.value = "Next cycle scheduled"
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to advance routine"
            }
        }
    }

    fun incrementValueProgress(item: HouseholdItem, delta: Long = 1L) {
        val hh = (householdState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.incrementValueGoalProgress(hh.id, item, delta)
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to update progress" }
        }
    }

    fun reassignItem(item: HouseholdItem, member: HouseholdMember?) {
        val hh = (householdState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.reassignItem(hh.id, item, member?.userId, member?.displayName, hh.memberUids)
                .onSuccess {
                    _snackbarMessage.value = if (member != null) "Assigned to ${member.displayName}" else "Marked unassigned"
                }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Reassignment failed" }
        }
    }

    fun updateItemDetails(item: HouseholdItem, onDone: () -> Unit = {}) {
        val hh = (householdState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateItemDetails(hh.id, item)
            _isBusy.value = false
            res.onSuccess {
                if (preferences.value.pushAlertsEnabled) reminderScheduler.scheduleCutoffReminder(item)
                _snackbarMessage.value = "Task updated"
                onDone()
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to update task"
            }
        }
    }

    fun deleteItem(itemId: String, onDone: () -> Unit = {}) {
        val hh = (householdState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.deleteItem(hh.id, itemId)
                .onSuccess {
                    reminderScheduler.cancelReminder(itemId)
                    _snackbarMessage.value = "Item deleted"
                    onDone()
                }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to delete item" }
        }
    }

    // --- Providers, Beneficiaries, Members ---

    fun saveProvider(provider: ProviderTemplate, onDone: () -> Unit = {}) {
        val hh = (householdState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveProvider(hh.id, hh.memberUids, provider)
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessage.value = "Provider \"${provider.name}\" saved"
                onDone()
            }.onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to save provider" }
        }
    }

    fun deleteProvider(providerId: String) {
        val hh = (householdState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.deleteProvider(hh.id, providerId)
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Delete failed" }
        }
    }

    fun saveBeneficiary(beneficiary: Beneficiary, onDone: () -> Unit = {}) {
        val hh = (householdState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveBeneficiary(hh.id, hh.memberUids, beneficiary)
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessage.value = "Saved \"${beneficiary.name}\""
                onDone()
            }.onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to save beneficiary" }
        }
    }

    fun deleteBeneficiary(beneficiaryId: String) {
        val hh = (householdState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.deleteBeneficiary(hh.id, beneficiaryId)
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Delete failed" }
        }
    }

    fun updateMemberRole(memberUid: String, newRole: MemberRole) {
        val hh = (householdState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.updateMemberRole(hh.id, memberUid, newRole, hh.adminUids)
                .onSuccess { _snackbarMessage.value = "Role updated to ${newRole.label}" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to update role" }
        }
    }

    fun removeMember(memberUid: String, displayName: String) {
        val hh = (householdState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.removeMember(hh.id, memberUid, hh.memberUids, hh.adminUids)
            _isBusy.value = false
            res.onSuccess { _snackbarMessage.value = "Removed $displayName from household" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to remove member" }
        }
    }

    fun updateHouseholdSettings(name: String, inactivityReminderHours: Long, onDone: () -> Unit = {}) {
        val hh = (householdState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateHouseholdSettings(
                householdId = hh.id,
                name = name,
                inviteCode = hh.inviteCode,
                isOwner = hh.ownerId == currentUserId,
                inactivityReminderHours = inactivityReminderHours
            )
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessage.value = "Household settings updated"
                onDone()
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to update household"
            }
        }
    }

    suspend fun extractInviteCode(bitmap: Bitmap): Result<String> =
        aiRepository.extractInviteCodeFromImage(bitmap)

    // --- Notifications ---

    fun markAllNotificationsRead() {
        val hh = (householdState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.markAllNotificationsRead(hh.id, notifications.value)
        }
    }

    // --- AI Co-Pilot Operations ---

    fun resetAiParseState() {
        _aiParseState.value = AiTaskParseState.Idle
    }

    fun toggleDraftSelection(draftId: String) {
        val current = _aiParseState.value as? AiTaskParseState.MultiParsed ?: return
        val nextSelected = if (draftId in current.selectedIds) {
            current.selectedIds - draftId
        } else {
            current.selectedIds + draftId
        }
        _aiParseState.value = current.copy(selectedIds = nextSelected)
    }

    fun toggleSelectAllDrafts() {
        val current = _aiParseState.value as? AiTaskParseState.MultiParsed ?: return
        val allIds = current.drafts.map { it.id }.toSet()
        val nextSelected = if (current.selectedIds.size == current.drafts.size) emptySet() else allIds
        _aiParseState.value = current.copy(selectedIds = nextSelected)
    }

    fun updateMultiParsedDraft(updated: ParsedTaskDraft) {
        val current = _aiParseState.value as? AiTaskParseState.MultiParsed ?: return
        val nextDrafts = current.drafts.map { if (it.id == updated.id) updated else it }
        _aiParseState.value = current.copy(
            drafts = nextDrafts,
            selectedIds = current.selectedIds + updated.id
        )
    }

    fun removeMultiParsedDraft(draftId: String) {
        val current = _aiParseState.value as? AiTaskParseState.MultiParsed ?: return
        val remaining = current.drafts.filterNot { it.id == draftId }
        _aiParseState.value = if (remaining.isEmpty()) {
            AiTaskParseState.Idle
        } else {
            current.copy(
                drafts = remaining,
                selectedIds = current.selectedIds - draftId
            )
        }
    }

    private fun emitParsedDraftsResult(
        result: Result<List<ParsedTaskDraft>>,
        source: CaptureSource,
        emptyErrorMessage: String,
        failureFallbackMessage: String
    ) {
        result.onSuccess { drafts ->
            _aiParseState.value = when {
                drafts.isEmpty() -> AiTaskParseState.Error(emptyErrorMessage)
                drafts.size == 1 -> AiTaskParseState.SingleParsed(drafts.first(), source)
                else -> AiTaskParseState.MultiParsed(
                    drafts = drafts,
                    selectedIds = drafts.map { it.id }.toSet(),
                    source = source
                )
            }
        }.onFailure { err ->
            _aiParseState.value = AiTaskParseState.Error(err.localizedMessage ?: failureFallbackMessage)
        }
    }

    fun receiveIncomingShare(payload: IncomingSharePayload) {
        _incomingShare.value = payload
        _aiParseState.value = AiTaskParseState.Idle
    }

    fun clearIncomingShare() {
        _incomingShare.value = null
    }

    fun parseIncomingShare(payload: IncomingSharePayload) {
        if (lastAutoParsedShareId == payload.id) return
        lastAutoParsedShareId = payload.id
        viewModelScope.launch {
            _aiParseState.value = AiTaskParseState.Loading("Analyzing shared content...")
            val res = aiRepository.parseSharedEmailContent(
                subject = payload.subject,
                bodyText = payload.bodyText,
                emailHints = payload.emailHints,
                pdfAttachments = payload.pdfAttachments,
                imageBitmaps = payload.imageBitmaps,
                attachmentNames = payload.attachmentNames,
                members = members.value,
                beneficiaries = beneficiaries.value,
                providers = providers.value
            )
            emitParsedDraftsResult(
                result = res,
                source = CaptureSource.EMAIL_SHARE,
                emptyErrorMessage = "No actionable tasks found in the shared email.",
                failureFallbackMessage = "Failed to parse shared email."
            )
        }
    }

    fun parseNaturalLanguage(input: String) {
        if (input.isBlank()) return
        viewModelScope.launch {
            _aiParseState.value = AiTaskParseState.Loading("Smart parsing text for tasks...")
            val res = aiRepository.parseNaturalLanguageTasks(
                input = input.trim(),
                members = members.value,
                beneficiaries = beneficiaries.value,
                providers = providers.value
            )
            emitParsedDraftsResult(
                result = res,
                source = CaptureSource.TEXT,
                emptyErrorMessage = "No actionable household tasks detected in that text.",
                failureFallbackMessage = "AI parsing failed."
            )
        }
    }

    fun parseVoiceAudio(audioBytes: ByteArray, mimeType: String = "audio/mp4") {
        viewModelScope.launch {
            _aiParseState.value = AiTaskParseState.Loading("Smart parsing voice note...")
            val res = aiRepository.parseVoiceNoteAudio(
                audioBytes = audioBytes,
                mimeType = mimeType,
                members = members.value,
                beneficiaries = beneficiaries.value,
                providers = providers.value
            )
            emitParsedDraftsResult(
                result = res,
                source = CaptureSource.VOICE,
                emptyErrorMessage = "No actionable household tasks heard in that voice note.",
                failureFallbackMessage = "Voice parsing failed."
            )
        }
    }

    fun parseDocumentBitmaps(bitmaps: List<Bitmap>) {
        if (bitmaps.isEmpty()) return
        viewModelScope.launch {
            val label = if (bitmaps.size > 1) "Scanning ${bitmaps.size} images for tasks..." else "Scanning image for tasks..."
            _aiParseState.value = AiTaskParseState.Loading(label)
            val res = aiRepository.parseDocumentImages(
                bitmaps = bitmaps,
                members = members.value,
                beneficiaries = beneficiaries.value,
                providers = providers.value
            )
            emitParsedDraftsResult(
                result = res,
                source = CaptureSource.IMAGE,
                emptyErrorMessage = "No actionable tasks found in ${if (bitmaps.size > 1) "those images" else "that image"}.",
                failureFallbackMessage = "Document scan failed."
            )
        }
    }

    fun parseDocumentPdf(pdfBytes: ByteArray) {
        viewModelScope.launch {
            _aiParseState.value = AiTaskParseState.Loading("Scanning PDF document for tasks...")
            val res = aiRepository.parseDocumentPdf(
                pdfBytes = pdfBytes,
                members = members.value,
                beneficiaries = beneficiaries.value,
                providers = providers.value
            )
            emitParsedDraftsResult(
                result = res,
                source = CaptureSource.PDF,
                emptyErrorMessage = "No actionable tasks found in that PDF.",
                failureFallbackMessage = "PDF scan failed."
            )
        }
    }

    fun autoEnrichItem(item: HouseholdItem) {
        val hh = (householdState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = aiRepository.autoEnrichItem(item, providers.value, items.value)
            res.onSuccess { enriched ->
                repository.updateItemDetails(hh.id, enriched)
                    .onSuccess { _snackbarMessage.value = "Execution context enriched with AI!" }
                    .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to save enrichment" }
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "AI enrichment failed"
            }
            _isBusy.value = false
        }
    }

    fun draftMessageForItem(item: HouseholdItem, isFollowUp: Boolean = false) {
        val sender = members.value.firstOrNull { it.userId == currentUserId }?.displayName
            ?: (userProfileState.value as? UiState.Success)?.data?.displayName
            ?: "Family Member"
        viewModelScope.launch {
            _aiMessageDraft.value = UiState.Loading
            val res = aiRepository.draftProviderMessage(item, sender, isFollowUp)
            _aiMessageDraft.value = res.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "Failed to draft message") }
            )
        }
    }

    fun clearMessageDraft() {
        _aiMessageDraft.value = null
    }

    fun analyzeWorkload() {
        viewModelScope.launch {
            _workloadState.value = UiState.Loading
            val res = aiRepository.analyzeWorkloadBalance(items.value, members.value)
            _workloadState.value = res.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "Failed to analyze workload") }
            )
        }
    }

    fun applyWorkloadSuggestion(suggestion: WorkloadSuggestion) {
        val hh = (householdState.value as? UiState.Success)?.data ?: return
        val item = items.value.firstOrNull { it.id == suggestion.itemId } ?: return
        val member = members.value.firstOrNull { it.userId == suggestion.suggestedAssigneeUid } ?: return
        viewModelScope.launch {
            repository.reassignItem(hh.id, item, member.userId, member.displayName, hh.memberUids)
                .onSuccess {
                    _snackbarMessage.value = "Reassigned \"${item.title}\" to ${member.displayName}"
                    analyzeWorkload()
                }
        }
    }

    // --- Spreadsheet Backup & Preferences ---

    fun exportSpreadsheetNow(): BackupFileSummary? {
        val hh = (householdState.value as? UiState.Success)?.data ?: return null
        val summary = backupEngine.exportSnapshot(hh, items.value, isDailyAuto = false)
        _latestBackup.value = summary
        viewModelScope.launch {
            preferencesRepository.setLastLocalBackupMillis(summary.createdAtMillis)
            repository.updateHouseholdSheetSync(hh.id, markSyncedNow = true)
            _snackbarMessage.value = "Exported ${summary.rowCount} items to ${summary.fileName}"
        }
        return summary
    }

    fun toggleDailySheetSync(enabled: Boolean) {
        val hh = (householdState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            preferencesRepository.setAutoDailyBackup(enabled)
            if (currentMemberRole.value == MemberRole.ADMIN) {
                repository.updateHouseholdSheetSync(hh.id, sheetSyncEnabled = enabled)
            }
        }
    }

    fun setDefaultLeadHours(hours: Long) {
        viewModelScope.launch { preferencesRepository.setDefaultLeadHours(hours) }
    }

    fun setPushAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setPushAlertsEnabled(enabled) }
    }

    fun setDarkModeOverride(dark: Boolean?) {
        viewModelScope.launch { preferencesRepository.setDarkModeOverride(dark) }
    }

    fun sendInactivityTestAlert() {
        val hh = (householdState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.createNotification(
                householdId = hh.id,
                memberUids = hh.memberUids,
                type = NotificationType.INACTIVITY,
                title = "Routine review check-in",
                body = "Review weekly routines and confirm upcoming cutoffs so nothing slips.",
                relatedItemId = null,
                targetUid = null
            )
            _snackbarMessage.value = "Inactivity check-in alert posted"
        }
    }
}
