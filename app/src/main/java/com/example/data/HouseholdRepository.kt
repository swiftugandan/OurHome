package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.Beneficiary
import com.example.model.BeneficiaryType
import com.example.model.Household
import com.example.model.HouseholdCategory
import com.example.model.HouseholdItem
import com.example.model.HouseholdMember
import com.example.model.MemberRole
import com.example.model.ModuleType
import com.example.model.NotificationItem
import com.example.model.NotificationType
import com.example.model.ProviderTemplate
import com.example.model.TaskPriority
import com.example.model.TaskStatus
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class HouseholdRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun generateInviteCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..6).map { alphabet.random() }.joinToString("")
    }

    private fun <T> Flow<T>.guardFirestoreErrors(
        operationType: OperationType,
        path: String,
        expectedUid: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    // --- User Profile ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .guardFirestoreErrors(OperationType.GET, path, uid)
        )
    }

    suspend fun ensureUserProfile(): Result<UserProfile> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Not authenticated"))
        val path = "users/${user.uid}"
        return try {
            val docRef = db.collection("users").document(user.uid)
            val snap = docRef.get().await()
            val displayName = user.displayName?.takeIf { it.isNotBlank() }
                ?: user.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
                ?: "Family Member"

            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to user.uid,
                    "displayName" to displayName.take(80),
                    "email" to user.email?.take(160),
                    "photoUrl" to user.photoUrl?.toString()?.take(500),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
                val created = docRef.get().await()
                    .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(id = user.uid, userId = user.uid, displayName = displayName)
                Result.success(created)
            } else {
                val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(id = user.uid, userId = user.uid, displayName = displayName)
                Result.success(existing)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Household Lifecycle ---

    fun observeHousehold(householdId: String): Flow<Household?> = flow {
        val uid = requireUserId()
        val path = "households/$householdId"
        emitAll(
            db.collection("households").document(householdId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(Household::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .guardFirestoreErrors(OperationType.GET, path, uid)
        )
    }

    suspend fun createHousehold(householdName: String): Result<String> {
        val trimmedName = householdName.trim()
        if (trimmedName.isEmpty() || trimmedName.length > 80) {
            return Result.failure(IllegalArgumentException("Household name must be between 1 and 80 characters."))
        }
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not authenticated"))
        val uid = user.uid
        val displayName = (user.displayName?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore("@")
            ?: "Admin").take(80)

        var path = "households"
        return try {
            ensureUserProfile().getOrThrow()

            val householdRef = db.collection("households").document()
            val householdId = householdRef.id
            path = householdRef.path

            var inviteCode = generateInviteCode()
            var attempts = 0
            while (attempts < 5) {
                val existingInvite = db.collection("household_invites").document(inviteCode).get().await()
                if (!existingInvite.exists()) break
                inviteCode = generateInviteCode()
                attempts++
            }

            val hhPayload = mapOf(
                "name" to trimmedName,
                "inviteCode" to inviteCode,
                "ownerId" to uid,
                "memberUids" to listOf(uid),
                "adminUids" to listOf(uid),
                "sheetSyncEnabled" to true,
                "inactivityReminderHours" to 72L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            householdRef.set(hhPayload).await()

            val invitePayload = mapOf(
                "inviteCode" to inviteCode,
                "householdId" to householdId,
                "householdName" to trimmedName,
                "ownerId" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("household_invites").document(inviteCode).set(invitePayload).await()

            val memberPayload = mapOf(
                "userId" to uid,
                "displayName" to displayName,
                "photoUrl" to user.photoUrl?.toString()?.take(500),
                "role" to MemberRole.ADMIN.name,
                "memberUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            householdRef.collection("members").document(uid).set(memberPayload).await()

            db.collection("users").document(uid).update(
                mapOf(
                    "activeHouseholdId" to householdId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            seedStarterHouseholdProfiles(householdId, uid, listOf(uid))

            Result.success(householdId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private suspend fun seedStarterHouseholdProfiles(
        householdId: String,
        uid: String,
        memberUids: List<String>
    ) {
        val hhRef = db.collection("households").document(householdId)

        // Default beneficiary: Whole Family (deterministic ID for reliable multi-member sync)
        hhRef.collection("beneficiaries").document(STARTER_BENEFICIARY_ID).set(
            mapOf(
                "name" to "Whole Family",
                "type" to BeneficiaryType.FAMILY.name,
                "notes" to "Shared household goals, bills, and home operations",
                "memberUids" to memberUids,
                "createdBy" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        val starterProviders = listOf(
            "starter_school" to mapOf(
                "name" to "School",
                "category" to HouseholdCategory.SCHOOL_CLUBS.name,
                "portalUrl" to "https://edubey.co.uk",
                "contactPhone" to "020 7123 4567",
                "vaultTag" to "1Password > School Portal",
                "defaultInstructions" to "1. Open school portal\n2. Select child profile\n3. Confirm lunch or trip selection before Sunday 8 PM",
                "memberUids" to memberUids,
                "createdBy" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            "starter_swim_club" to mapOf(
                "name" to "Swim Club",
                "category" to HouseholdCategory.SCHOOL_CLUBS.name,
                "portalUrl" to "https://swimclub.org",
                "contactEmail" to "info@swimclub.org",
                "vaultTag" to "1Password > Swim Club",
                "defaultInstructions" to "1. Log into swim club portal\n2. Confirm term booking or gala slot",
                "memberUids" to memberUids,
                "createdBy" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            "starter_music_teacher" to mapOf(
                "name" to "Music Teacher",
                "category" to HouseholdCategory.MUSIC_CREATIVE.name,
                "portalUrl" to "https://music.co.uk",
                "contactEmail" to "sarah@music.co.uk",
                "vaultTag" to "1Password > Music Teacher",
                "referenceCode" to "MT-4827",
                "defaultInstructions" to "1. Log into teacher portal\n2. Book preferred Tuesday slot\n3. Confirm and save",
                "memberUids" to memberUids,
                "createdBy" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            "starter_family_clinic" to mapOf(
                "name" to "Family Clinic",
                "category" to HouseholdCategory.HEALTH_MEDICAL.name,
                "portalUrl" to "https://nhs.uk/nhs-app",
                "vaultTag" to "1Password > Family Health",
                "defaultInstructions" to "1. Open health portal\n2. Verify patient NHS/insurance ID\n3. Request appointment",
                "memberUids" to memberUids,
                "createdBy" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            "starter_landlord" to mapOf(
                "name" to "Landlord & Home",
                "category" to HouseholdCategory.FINANCE_LEGAL.name,
                "portalUrl" to "https://my.rent.com",
                "vaultTag" to "1Password > Property Portal",
                "defaultInstructions" to "1. Open property portal\n2. Upload renewal document or confirm payment",
                "memberUids" to memberUids,
                "createdBy" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

        starterProviders.forEach { (docId, payload) ->
            hhRef.collection("providers").document(docId).set(payload).await()
        }
    }

    suspend fun joinHouseholdByInviteCode(rawCode: String): Result<String> {
        val code = rawCode.trim().uppercase().replace(Regex("[^A-Z0-9]"), "")
        if (!code.matches(Regex("^[A-Z0-9]{6}$"))) {
            return Result.failure(IllegalArgumentException("Enter a valid 6-character invite code."))
        }
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not authenticated"))
        val uid = user.uid
        val displayName = (user.displayName?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore("@")
            ?: "Family Member").take(80)

        var path = "household_invites/$code"
        return try {
            ensureUserProfile().getOrThrow()
            val inviteSnap = db.collection("household_invites").document(code).get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalArgumentException("Invite code '$code' was not found."))
            }
            val householdId = inviteSnap.getString("householdId")
                ?: return Result.failure(IllegalStateException("Invite record is missing householdId."))

            val hhRef = db.collection("households").document(householdId)
            path = hhRef.path

            val existingHouseholdSnap = try {
                hhRef.get().await()
            } catch (_: Exception) {
                null
            }
            if (existingHouseholdSnap == null || !existingHouseholdSnap.exists()) {
                hhRef.update(
                    mapOf(
                        "memberUids" to FieldValue.arrayUnion(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val hhSnap = hhRef.get().await()
            val household = hhSnap.toObject(Household::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val updatedMemberUids = (household?.memberUids.orEmpty() + uid).distinct()

            val memberDocRef = hhRef.collection("members").document(uid)
            val existingMember = try {
                memberDocRef.get().await()
            } catch (_: Exception) {
                null
            }
            if (existingMember == null || !existingMember.exists()) {
                val memberPayload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName,
                    "photoUrl" to user.photoUrl?.toString()?.take(500),
                    "role" to MemberRole.MEMBER.name,
                    "memberUids" to updatedMemberUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                memberDocRef.set(memberPayload).await()
            }

            // Immediately sync known member docs + deterministic starter docs so the new member
            // sees housemates, Whole Family beneficiary, and starter providers without waiting.
            val syncPayload = mapOf(
                "memberUids" to updatedMemberUids,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            for (existingUid in updatedMemberUids) {
                if (existingUid != uid) {
                    runCatching {
                        hhRef.collection("members").document(existingUid).update(syncPayload).await()
                    }
                }
            }
            runCatching {
                hhRef.collection("beneficiaries").document(STARTER_BENEFICIARY_ID).update(syncPayload).await()
            }
            for (starterProviderId in STARTER_PROVIDER_IDS) {
                runCatching {
                    hhRef.collection("providers").document(starterProviderId).update(syncPayload).await()
                }
            }

            db.collection("users").document(uid).update(
                mapOf(
                    "activeHouseholdId" to householdId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            createNotification(
                householdId = householdId,
                memberUids = updatedMemberUids,
                type = NotificationType.AI_SUGGESTION,
                title = "$displayName joined the household",
                body = "Shared tasks, routines, and provider templates are now syncing.",
                relatedItemId = null,
                targetUid = null
            )

            Result.success(householdId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncMemberUidsAcrossHousehold(householdId: String, memberUids: List<String>): Result<Unit> {
        val path = "households/$householdId"
        return try {
            val uid = requireUserId()
            val hhRef = db.collection("households").document(householdId)
            val subcollections = listOf("members", "beneficiaries", "providers", "items", "notifications")
            val refsToUpdate = mutableListOf<com.google.firebase.firestore.DocumentReference>()

            for (sub in subcollections) {
                val snap = hhRef.collection(sub)
                    .whereArrayContains("memberUids", uid)
                    .get()
                    .await()
                for (doc in snap.documents) {
                    val current = (doc.get("memberUids") as? List<*>)?.filterIsInstance<String>().orEmpty()
                    if (current.toSet() != memberUids.toSet()) {
                        refsToUpdate += doc.reference
                    }
                }
            }
            for (chunk in refsToUpdate.chunked(400)) {
                val batch = db.batch()
                val updatePayload = mapOf(
                    "memberUids" to memberUids,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                chunk.forEach { ref -> batch.update(ref, updatePayload) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveActiveHousehold(): Result<Unit> {
        val path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).update(
                mapOf(
                    "activeHouseholdId" to FieldValue.delete(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Real-Time Subcollection Streams ---

    fun observeMembers(householdId: String): Flow<List<HouseholdMember>> = flow {
        val uid = requireUserId()
        val path = "households/$householdId/members"
        emitAll(
            db.collection("households").document(householdId).collection("members")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap -> snap.toObjects(HouseholdMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .guardFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeBeneficiaries(householdId: String): Flow<List<Beneficiary>> = flow {
        val uid = requireUserId()
        val path = "households/$householdId/beneficiaries"
        emitAll(
            db.collection("households").document(householdId).collection("beneficiaries")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap -> snap.toObjects(Beneficiary::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .guardFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeProviders(householdId: String): Flow<List<ProviderTemplate>> = flow {
        val uid = requireUserId()
        val path = "households/$householdId/providers"
        emitAll(
            db.collection("households").document(householdId).collection("providers")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap -> snap.toObjects(ProviderTemplate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .guardFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeItems(householdId: String): Flow<List<HouseholdItem>> = flow {
        val uid = requireUserId()
        val path = "households/$householdId/items"
        emitAll(
            db.collection("households").document(householdId).collection("items")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap -> snap.toObjects(HouseholdItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .guardFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeNotifications(householdId: String): Flow<List<NotificationItem>> = flow {
        val uid = requireUserId()
        val path = "households/$householdId/notifications"
        emitAll(
            db.collection("households").document(householdId).collection("notifications")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(NotificationItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .guardFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    // --- Items CRUD ---

    suspend fun createItem(
        householdId: String,
        memberUids: List<String>,
        item: HouseholdItem
    ): Result<String> {
        val title = item.title.trim()
        if (title.isEmpty() || title.length > 200) {
            return Result.failure(IllegalArgumentException("Title must be 1 to 200 characters."))
        }
        var docPath = "households/$householdId/items"
        return try {
            val uid = requireUserId()
            val effectiveMembers = (memberUids + uid).distinct()
            val docRef = db.collection("households").document(householdId).collection("items").document()
            docPath = docRef.path

            val waitingSince = if (item.statusEnum == TaskStatus.WAITING_ON_REPLY) {
                item.waitingSinceMillis ?: System.currentTimeMillis()
            } else null

            val payload = mapOf(
                "householdId" to householdId,
                "moduleType" to item.moduleTypeEnum.name,
                "title" to title,
                "status" to item.statusEnum.name,
                "priority" to item.priorityEnum.name,
                "category" to item.categoryEnum.name,
                "assigneeUid" to item.assigneeUid?.takeIf { it.isNotBlank() },
                "assigneeName" to item.assigneeName?.takeIf { it.isNotBlank() }?.take(80),
                "beneficiaryId" to item.beneficiaryId?.takeIf { it.isNotBlank() },
                "beneficiaryName" to item.beneficiaryName.ifBlank { "Whole Family" }.take(80),
                "providerId" to item.providerId?.takeIf { it.isNotBlank() },
                "providerName" to item.providerName?.takeIf { it.isNotBlank() }?.take(100),
                "dueDateMillis" to item.dueDateMillis,
                "cutoffRule" to item.cutoffRule?.takeIf { it.isNotBlank() }?.take(160),
                "reminderLeadHours" to item.reminderLeadHours.coerceIn(0L, 168L),
                "recurrenceCadence" to item.recurrenceCadence?.takeIf { it.isNotBlank() }?.take(40),
                "goalProgressCurrent" to item.goalProgressCurrent.coerceIn(0L, 1000L),
                "goalProgressTarget" to item.goalProgressTarget.coerceIn(1L, 1000L),
                "portalUrl" to item.portalUrl?.takeIf { it.isNotBlank() }?.take(500),
                "contactName" to item.contactName?.takeIf { it.isNotBlank() }?.take(100),
                "contactPhone" to item.contactPhone?.takeIf { it.isNotBlank() }?.take(40),
                "contactEmail" to item.contactEmail?.takeIf { it.isNotBlank() }?.take(160),
                "vaultTag" to item.vaultTag?.takeIf { it.isNotBlank() }?.take(160),
                "referenceCode" to item.referenceCode?.takeIf { it.isNotBlank() }?.take(100),
                "instructionsMarkdown" to item.instructionsMarkdown?.takeIf { it.isNotBlank() }?.take(4000),
                "waitingSinceMillis" to waitingSince,
                "memberUids" to effectiveMembers,
                "createdBy" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()

            if (!item.assigneeUid.isNullOrBlank() && item.assigneeUid != uid) {
                createNotification(
                    householdId = householdId,
                    memberUids = effectiveMembers,
                    type = NotificationType.REASSIGNED,
                    title = "New task assigned to ${item.assigneeName ?: "member"}",
                    body = "\"$title\" for ${item.beneficiaryName}",
                    relatedItemId = docRef.id,
                    targetUid = item.assigneeUid
                )
            }

            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateItemStatus(
        householdId: String,
        item: HouseholdItem,
        newStatus: TaskStatus,
        memberUids: List<String>
    ): Result<Unit> {
        val docPath = "households/$householdId/items/${item.id}"
        return try {
            requireUserId()
            require(item.id.isNotBlank()) { "Item ID must not be blank" }
            val waitingSinceVal: Any = if (newStatus == TaskStatus.WAITING_ON_REPLY) {
                item.waitingSinceMillis ?: System.currentTimeMillis()
            } else {
                FieldValue.delete()
            }
            db.collection("households").document(householdId)
                .collection("items").document(item.id)
                .update(
                    mapOf(
                        "status" to newStatus.name,
                        "waitingSinceMillis" to waitingSinceVal,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            if (newStatus == TaskStatus.COMPLETED) {
                createNotification(
                    householdId = householdId,
                    memberUids = memberUids,
                    type = NotificationType.COMPLETED,
                    title = "Task completed",
                    body = "\"${item.title}\" marked completed",
                    relatedItemId = item.id,
                    targetUid = null
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun incrementValueGoalProgress(
        householdId: String,
        item: HouseholdItem,
        delta: Long
    ): Result<Unit> {
        val docPath = "households/$householdId/items/${item.id}"
        return try {
            requireUserId()
            val next = (item.goalProgressCurrent + delta).coerceIn(0L, item.goalProgressTarget)
            val nextStatus = if (next >= item.goalProgressTarget) TaskStatus.COMPLETED.name else TaskStatus.IN_PROGRESS.name
            db.collection("households").document(householdId)
                .collection("items").document(item.id)
                .update(
                    mapOf(
                        "goalProgressCurrent" to next,
                        "status" to nextStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun reassignItem(
        householdId: String,
        item: HouseholdItem,
        newAssigneeUid: String?,
        newAssigneeName: String?,
        memberUids: List<String>
    ): Result<Unit> {
        val docPath = "households/$householdId/items/${item.id}"
        return try {
            requireUserId()
            val uidVal: Any = newAssigneeUid?.takeIf { it.isNotBlank() } ?: FieldValue.delete()
            val nameVal: Any = newAssigneeName?.takeIf { it.isNotBlank() }?.take(80) ?: FieldValue.delete()
            db.collection("households").document(householdId)
                .collection("items").document(item.id)
                .update(
                    mapOf(
                        "assigneeUid" to uidVal,
                        "assigneeName" to nameVal,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            if (!newAssigneeUid.isNullOrBlank()) {
                createNotification(
                    householdId = householdId,
                    memberUids = memberUids,
                    type = NotificationType.REASSIGNED,
                    title = "Task reassigned",
                    body = "\"${item.title}\" now belongs to ${newAssigneeName ?: "Member"}",
                    relatedItemId = item.id,
                    targetUid = newAssigneeUid
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateItemDetails(
        householdId: String,
        item: HouseholdItem
    ): Result<Unit> {
        val title = item.title.trim()
        if (title.isEmpty() || title.length > 200) {
            return Result.failure(IllegalArgumentException("Title must be 1 to 200 characters."))
        }
        val docPath = "households/$householdId/items/${item.id}"
        return try {
            requireUserId()
            val waitingSinceVal: Any = if (item.statusEnum == TaskStatus.WAITING_ON_REPLY) {
                item.waitingSinceMillis ?: System.currentTimeMillis()
            } else {
                FieldValue.delete()
            }
            val payload = mapOf(
                "moduleType" to item.moduleTypeEnum.name,
                "title" to title,
                "status" to item.statusEnum.name,
                "priority" to item.priorityEnum.name,
                "category" to item.categoryEnum.name,
                "assigneeUid" to (item.assigneeUid?.takeIf { it.isNotBlank() } ?: FieldValue.delete()),
                "assigneeName" to (item.assigneeName?.takeIf { it.isNotBlank() }?.take(80) ?: FieldValue.delete()),
                "beneficiaryId" to (item.beneficiaryId?.takeIf { it.isNotBlank() } ?: FieldValue.delete()),
                "beneficiaryName" to item.beneficiaryName.ifBlank { "Whole Family" }.take(80),
                "providerId" to (item.providerId?.takeIf { it.isNotBlank() } ?: FieldValue.delete()),
                "providerName" to (item.providerName?.takeIf { it.isNotBlank() }?.take(100) ?: FieldValue.delete()),
                "dueDateMillis" to (item.dueDateMillis ?: FieldValue.delete()),
                "cutoffRule" to (item.cutoffRule?.takeIf { it.isNotBlank() }?.take(160) ?: FieldValue.delete()),
                "reminderLeadHours" to item.reminderLeadHours.coerceIn(0L, 168L),
                "recurrenceCadence" to (item.recurrenceCadence?.takeIf { it.isNotBlank() }?.take(40) ?: FieldValue.delete()),
                "goalProgressCurrent" to item.goalProgressCurrent.coerceIn(0L, 1000L),
                "goalProgressTarget" to item.goalProgressTarget.coerceIn(1L, 1000L),
                "portalUrl" to (item.portalUrl?.takeIf { it.isNotBlank() }?.take(500) ?: FieldValue.delete()),
                "contactName" to (item.contactName?.takeIf { it.isNotBlank() }?.take(100) ?: FieldValue.delete()),
                "contactPhone" to (item.contactPhone?.takeIf { it.isNotBlank() }?.take(40) ?: FieldValue.delete()),
                "contactEmail" to (item.contactEmail?.takeIf { it.isNotBlank() }?.take(160) ?: FieldValue.delete()),
                "vaultTag" to (item.vaultTag?.takeIf { it.isNotBlank() }?.take(160) ?: FieldValue.delete()),
                "referenceCode" to (item.referenceCode?.takeIf { it.isNotBlank() }?.take(100) ?: FieldValue.delete()),
                "instructionsMarkdown" to (item.instructionsMarkdown?.takeIf { it.isNotBlank() }?.take(4000) ?: FieldValue.delete()),
                "waitingSinceMillis" to waitingSinceVal,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("households").document(householdId)
                .collection("items").document(item.id)
                .update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteItem(householdId: String, itemId: String): Result<Unit> {
        val docPath = "households/$householdId/items/$itemId"
        return try {
            requireUserId()
            db.collection("households").document(householdId)
                .collection("items").document(itemId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Providers, Beneficiaries & Members ---

    suspend fun saveProvider(
        householdId: String,
        memberUids: List<String>,
        provider: ProviderTemplate
    ): Result<Unit> {
        val name = provider.name.trim()
        if (name.isEmpty() || name.length > 100) {
            return Result.failure(IllegalArgumentException("Provider name must be 1 to 100 characters."))
        }
        var docPath = "households/$householdId/providers"
        return try {
            val uid = requireUserId()
            val effectiveMembers = (memberUids + uid).distinct()
            val colRef = db.collection("households").document(householdId).collection("providers")
            if (provider.id.isBlank()) {
                val docRef = colRef.document()
                docPath = docRef.path
                val payload = mapOf(
                    "name" to name,
                    "category" to provider.categoryEnum.name,
                    "portalUrl" to provider.portalUrl?.takeIf { it.isNotBlank() }?.take(500),
                    "contactName" to provider.contactName?.takeIf { it.isNotBlank() }?.take(100),
                    "contactPhone" to provider.contactPhone?.takeIf { it.isNotBlank() }?.take(40),
                    "contactEmail" to provider.contactEmail?.takeIf { it.isNotBlank() }?.take(160),
                    "vaultTag" to provider.vaultTag?.takeIf { it.isNotBlank() }?.take(160),
                    "referenceCode" to provider.referenceCode?.takeIf { it.isNotBlank() }?.take(100),
                    "defaultInstructions" to provider.defaultInstructions?.takeIf { it.isNotBlank() }?.take(2000),
                    "memberUids" to effectiveMembers,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val docRef = colRef.document(provider.id)
                docPath = docRef.path
                val payload = mapOf(
                    "name" to name,
                    "category" to provider.categoryEnum.name,
                    "portalUrl" to (provider.portalUrl?.takeIf { it.isNotBlank() }?.take(500) ?: FieldValue.delete()),
                    "contactName" to (provider.contactName?.takeIf { it.isNotBlank() }?.take(100) ?: FieldValue.delete()),
                    "contactPhone" to (provider.contactPhone?.takeIf { it.isNotBlank() }?.take(40) ?: FieldValue.delete()),
                    "contactEmail" to (provider.contactEmail?.takeIf { it.isNotBlank() }?.take(160) ?: FieldValue.delete()),
                    "vaultTag" to (provider.vaultTag?.takeIf { it.isNotBlank() }?.take(160) ?: FieldValue.delete()),
                    "referenceCode" to (provider.referenceCode?.takeIf { it.isNotBlank() }?.take(100) ?: FieldValue.delete()),
                    "defaultInstructions" to (provider.defaultInstructions?.takeIf { it.isNotBlank() }?.take(2000) ?: FieldValue.delete()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProvider(householdId: String, providerId: String): Result<Unit> {
        val docPath = "households/$householdId/providers/$providerId"
        return try {
            requireUserId()
            db.collection("households").document(householdId)
                .collection("providers").document(providerId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveBeneficiary(
        householdId: String,
        memberUids: List<String>,
        beneficiary: Beneficiary
    ): Result<Unit> {
        val name = beneficiary.name.trim()
        if (name.isEmpty() || name.length > 80) {
            return Result.failure(IllegalArgumentException("Beneficiary name must be 1 to 80 characters."))
        }
        var docPath = "households/$householdId/beneficiaries"
        return try {
            val uid = requireUserId()
            val effectiveMembers = (memberUids + uid).distinct()
            val colRef = db.collection("households").document(householdId).collection("beneficiaries")
            if (beneficiary.id.isBlank()) {
                val docRef = colRef.document()
                docPath = docRef.path
                val payload = mapOf(
                    "name" to name,
                    "type" to beneficiary.typeEnum.name,
                    "notes" to beneficiary.notes?.takeIf { it.isNotBlank() }?.take(500),
                    "memberUids" to effectiveMembers,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val docRef = colRef.document(beneficiary.id)
                docPath = docRef.path
                val payload = mapOf(
                    "name" to name,
                    "type" to beneficiary.typeEnum.name,
                    "notes" to (beneficiary.notes?.takeIf { it.isNotBlank() }?.take(500) ?: FieldValue.delete()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteBeneficiary(householdId: String, beneficiaryId: String): Result<Unit> {
        val docPath = "households/$householdId/beneficiaries/$beneficiaryId"
        return try {
            requireUserId()
            db.collection("households").document(householdId)
                .collection("beneficiaries").document(beneficiaryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMemberRole(
        householdId: String,
        targetMemberUid: String,
        newRole: MemberRole,
        currentAdminUids: List<String>
    ): Result<Unit> {
        val docPath = "households/$householdId/members/$targetMemberUid"
        return try {
            requireUserId()
            db.collection("households").document(householdId)
                .collection("members").document(targetMemberUid)
                .update(
                    mapOf(
                        "role" to newRole.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            val nextAdmins = if (newRole == MemberRole.ADMIN) {
                (currentAdminUids + targetMemberUid).distinct()
            } else {
                currentAdminUids.filterNot { it == targetMemberUid }.ifEmpty { currentAdminUids }
            }
            db.collection("households").document(householdId).update(
                mapOf(
                    "adminUids" to nextAdmins,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun removeMember(
        householdId: String,
        targetMemberUid: String,
        currentMemberUids: List<String>,
        currentAdminUids: List<String>
    ): Result<Unit> {
        val docPath = "households/$householdId/members/$targetMemberUid"
        return try {
            requireUserId()
            val hhRef = db.collection("households").document(householdId)
            hhRef.collection("members").document(targetMemberUid).delete().await()

            val nextMembers = currentMemberUids.filterNot { it == targetMemberUid }.distinct()
            val nextAdmins = currentAdminUids.filterNot { it == targetMemberUid }.distinct()
            if (nextMembers.isNotEmpty() && nextAdmins.isNotEmpty()) {
                hhRef.update(
                    mapOf(
                        "memberUids" to nextMembers,
                        "adminUids" to nextAdmins,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                syncMemberUidsAcrossHousehold(householdId, nextMembers)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateHouseholdSettings(
        householdId: String,
        name: String,
        inviteCode: String,
        isOwner: Boolean,
        inactivityReminderHours: Long
    ): Result<Unit> {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty() || trimmedName.length > 80) {
            return Result.failure(IllegalArgumentException("Household name must be between 1 and 80 characters."))
        }
        val docPath = "households/$householdId"
        return try {
            requireUserId()
            val clampedHours = inactivityReminderHours.coerceIn(1L, 720L)
            db.collection("households").document(householdId).update(
                mapOf(
                    "name" to trimmedName,
                    "inactivityReminderHours" to clampedHours,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (isOwner && inviteCode.length == 6) {
                runCatching {
                    db.collection("household_invites").document(inviteCode).update(
                        mapOf(
                            "householdName" to trimmedName,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun advanceRoutineNextCycle(
        householdId: String,
        item: HouseholdItem
    ): Result<Long> {
        val docPath = "households/$householdId/items/${item.id}"
        return try {
            requireUserId()
            val nextDueMillis = computeNextRoutineDueDate(item.dueDateMillis, item.recurrenceCadence)
            db.collection("households").document(householdId)
                .collection("items").document(item.id)
                .update(
                    mapOf(
                        "status" to TaskStatus.NOT_STARTED.name,
                        "dueDateMillis" to nextDueMillis,
                        "waitingSinceMillis" to FieldValue.delete(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(nextDueMillis)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateHouseholdSheetSync(
        householdId: String,
        sheetSyncEnabled: Boolean? = null,
        markSyncedNow: Boolean = false
    ): Result<Unit> {
        val docPath = "households/$householdId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (sheetSyncEnabled != null) updates["sheetSyncEnabled"] = sheetSyncEnabled
            if (markSyncedNow) updates["lastSheetSyncAt"] = FieldValue.serverTimestamp()
            db.collection("households").document(householdId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Notifications ---

    suspend fun createNotification(
        householdId: String,
        memberUids: List<String>,
        type: NotificationType,
        title: String,
        body: String,
        relatedItemId: String?,
        targetUid: String?
    ): Result<Unit> {
        var docPath = "households/$householdId/notifications"
        return try {
            val uid = requireUserId()
            val effectiveMembers = (memberUids + uid).distinct()
            val docRef = db.collection("households").document(householdId)
                .collection("notifications").document()
            docPath = docRef.path
            val payload = mapOf(
                "type" to type.name,
                "title" to title.take(160),
                "body" to body.take(500),
                "relatedItemId" to relatedItemId?.takeIf { it.isNotBlank() },
                "targetUid" to targetUid?.takeIf { it.isNotBlank() },
                "read" to false,
                "memberUids" to effectiveMembers,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(
        householdId: String,
        notifications: List<NotificationItem>
    ): Result<Unit> {
        val path = "households/$householdId/notifications"
        return try {
            requireUserId()
            val unread = notifications.filter { !it.read && it.id.isNotBlank() }
            if (unread.isEmpty()) return Result.success(Unit)
            val batch = db.batch()
            val col = db.collection("households").document(householdId).collection("notifications")
            unread.forEach { n ->
                batch.update(
                    col.document(n.id),
                    mapOf("read" to true, "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    companion object {
        const val STARTER_BENEFICIARY_ID = "whole_family"
        val STARTER_PROVIDER_IDS = listOf(
            "starter_school",
            "starter_swim_club",
            "starter_music_teacher",
            "starter_family_clinic",
            "starter_landlord"
        )

        fun computeNextRoutineDueDate(
            currentDueMillis: Long?,
            cadence: String?,
            nowMillis: Long = System.currentTimeMillis()
        ): Long {
            val base = maxOf(currentDueMillis ?: nowMillis, nowMillis)
            val cal = java.util.Calendar.getInstance().apply { timeInMillis = base }
            when (cadence?.trim()?.uppercase()) {
                "DAILY" -> cal.add(java.util.Calendar.DAY_OF_YEAR, 1)
                "MONTHLY" -> cal.add(java.util.Calendar.MONTH, 1)
                "QUARTERLY" -> cal.add(java.util.Calendar.MONTH, 3)
                "YEARLY" -> cal.add(java.util.Calendar.YEAR, 1)
                else -> cal.add(java.util.Calendar.WEEK_OF_YEAR, 1)
            }
            return cal.timeInMillis
        }
    }
}
