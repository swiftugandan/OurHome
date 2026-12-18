package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.example.model.Beneficiary
import com.example.model.HouseholdCategory
import com.example.model.HouseholdItem
import com.example.model.HouseholdMember
import com.example.model.ModuleType
import com.example.model.ParsedTaskDraft
import com.example.model.ProviderTemplate
import com.example.model.TaskPriority
import com.example.model.TaskStatus
import com.example.model.WorkloadSuggestion
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerationConfig
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "AiCoPilotRepository"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class AiCoPilotRepository {

    private val singleTaskSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Concise actionable task or goal title"),
            "moduleType" to Schema.enumeration(listOf("TODO", "ROUTINE", "VALUE")),
            "priority" to Schema.enumeration(listOf("LOW", "MEDIUM", "HIGH", "URGENT")),
            "category" to Schema.enumeration(
                listOf(
                    "SCHOOL_CLUBS", "MUSIC_CREATIVE", "HOLIDAYS_EVENTS", "FINANCE_LEGAL",
                    "CHILD_DEVELOPMENT", "HEALTH_MEDICAL", "HOME_MAINTENANCE", "GENERAL"
                )
            ),
            "assigneeName" to Schema.string(description = "First name or display name of assigned member if mentioned", nullable = true),
            "beneficiaryName" to Schema.string(description = "Who this is for (child, pet, property, or Whole Family)"),
            "providerName" to Schema.string(description = "Matched provider name if relevant", nullable = true),
            "dueDateIso" to Schema.string(description = "ISO-8601 local date-time yyyy-MM-dd'T'HH:mm if determinable", nullable = true),
            "cutoffRule" to Schema.string(description = "Recurring cutoff rule e.g. Every Sunday 8:00 PM", nullable = true),
            "recurrenceCadence" to Schema.enumeration(listOf("DAILY", "WEEKLY", "MONTHLY", "QUARTERLY", "YEARLY")),
            "reminderLeadHours" to Schema.integer(description = "Hours before deadline to remind, default 2"),
            "portalUrl" to Schema.string(nullable = true),
            "contactName" to Schema.string(nullable = true),
            "contactPhone" to Schema.string(nullable = true),
            "contactEmail" to Schema.string(nullable = true),
            "vaultTag" to Schema.string(nullable = true),
            "referenceCode" to Schema.string(nullable = true),
            "instructionsMarkdown" to Schema.string(description = "Numbered Markdown step-by-step instructions", nullable = true)
        ),
        optionalProperties = listOf(
            "assigneeName", "providerName", "dueDateIso", "cutoffRule", "recurrenceCadence",
            "portalUrl", "contactName", "contactPhone", "contactEmail", "vaultTag",
            "referenceCode", "instructionsMarkdown"
        )
    )

    private val multiTaskSchema = Schema.obj(
        properties = mapOf(
            "tasks" to Schema.array(
                items = singleTaskSchema,
                description = "Actionable household tasks extracted from the document or flyer"
            )
        )
    )

    private val enrichSchema = Schema.obj(
        properties = mapOf(
            "portalUrl" to Schema.string(nullable = true),
            "contactName" to Schema.string(nullable = true),
            "contactPhone" to Schema.string(nullable = true),
            "contactEmail" to Schema.string(nullable = true),
            "vaultTag" to Schema.string(nullable = true),
            "referenceCode" to Schema.string(nullable = true),
            "instructionsMarkdown" to Schema.string(description = "Clear numbered step-by-step handoff instructions")
        ),
        optionalProperties = listOf(
            "portalUrl", "contactName", "contactPhone", "contactEmail", "vaultTag", "referenceCode"
        )
    )

    private val workloadSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(description = "Concise 1-2 sentence insight on household task balance"),
            "suggestions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "itemId" to Schema.string(),
                        "itemTitle" to Schema.string(),
                        "suggestedAssigneeName" to Schema.string(),
                        "reason" to Schema.string()
                    )
                )
            )
        )
    )

    private fun jsonConfig(schema: Schema, maxTokens: Int, level: ThinkingLevel): GenerationConfig =
        generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        }

    private fun textConfig(level: ThinkingLevel): GenerationConfig =
        generationConfig {
            maxOutputTokens = 2048
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        }

    private val primaryMultiTaskModel by lazy {
        Firebase.ai.generativeModel(PRIMARY_MODEL, jsonConfig(multiTaskSchema, 8192, ThinkingLevel.LOW))
    }
    private val fallbackMultiTaskModel by lazy {
        Firebase.ai.generativeModel(FALLBACK_MODEL, jsonConfig(multiTaskSchema, 8192, ThinkingLevel.MINIMAL))
    }

    private val primaryEnrichModel by lazy {
        Firebase.ai.generativeModel(PRIMARY_MODEL, jsonConfig(enrichSchema, 4096, ThinkingLevel.LOW))
    }
    private val fallbackEnrichModel by lazy {
        Firebase.ai.generativeModel(FALLBACK_MODEL, jsonConfig(enrichSchema, 4096, ThinkingLevel.MINIMAL))
    }

    private val primaryWorkloadModel by lazy {
        Firebase.ai.generativeModel(PRIMARY_MODEL, jsonConfig(workloadSchema, 4096, ThinkingLevel.LOW))
    }
    private val fallbackWorkloadModel by lazy {
        Firebase.ai.generativeModel(FALLBACK_MODEL, jsonConfig(workloadSchema, 4096, ThinkingLevel.MINIMAL))
    }

    private val primaryTextModel by lazy {
        Firebase.ai.generativeModel(PRIMARY_MODEL, textConfig(ThinkingLevel.LOW))
    }
    private val fallbackTextModel by lazy {
        Firebase.ai.generativeModel(FALLBACK_MODEL, textConfig(ThinkingLevel.MINIMAL))
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over to $FALLBACK_MODEL", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private suspend fun streamText(model: GenerativeModel, prompt: com.google.firebase.ai.type.Content): String {
        val sb = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) sb.append(delta)
        }
        return sb.toString()
    }

    private fun buildContextPrompt(
        members: List<HouseholdMember>,
        beneficiaries: List<Beneficiary>,
        providers: List<ProviderTemplate>
    ): String {
        val today = SimpleDateFormat("yyyy-MM-dd (EEEE) HH:mm", Locale.US).format(Date())
        val memberNames = members.joinToString(", ") { it.displayName }.ifBlank { "None" }
        val benNames = beneficiaries.joinToString(", ") { "${it.name} (${it.type})" }.ifBlank { "Whole Family" }
        val provSummary = providers.joinToString("\n") { p ->
            "- ${p.name} [category=${p.category}, portal=${p.portalUrl.orEmpty()}, contact=${p.contactName.orEmpty()} ${p.contactEmail.orEmpty()} ${p.contactPhone.orEmpty()}, vault=${p.vaultTag.orEmpty()}, ref=${p.referenceCode.orEmpty()}]"
        }.ifBlank { "None" }

        return """
            Current local date/time: $today
            Household members: $memberNames
            Beneficiaries: $benNames
            Saved Provider Templates:
            $provSummary
            
            Rules:
            - Match any mentioned provider and copy its portal, contact, vaultTag, and referenceCode if helpful.
            - Use moduleType=ROUTINE for recurring chores/cutoffs (e.g. weekly lunch booking, monthly rent), VALUE for principles/habits (e.g. encourage reading, limit screen time), TODO for single tasks.
            - Always output step-by-step instructionsMarkdown when execution steps are inferable.
        """.trimIndent()
    }

    suspend fun parseNaturalLanguageTasks(
        input: String,
        members: List<HouseholdMember>,
        beneficiaries: List<Beneficiary>,
        providers: List<ProviderTemplate>
    ): Result<List<ParsedTaskDraft>> {
        return try {
            val prompt = content {
                text(buildContextPrompt(members, beneficiaries, providers))
                text(
                    """
                    Analyze this household text (which may be a single task, a list, a pasted message, or multiple requests) and extract EVERY distinct actionable task, recurring routine, or family goal into the JSON 'tasks' list.
                    If only one task is present, return a single item in 'tasks'.

                    Input:
                    "${input.take(10_000)}"
                    """.trimIndent()
                )
            }
            val raw = runWithFallback(primaryMultiTaskModel, fallbackMultiTaskModel) { m ->
                streamText(m, prompt)
            }
            if (raw.isBlank()) return Result.failure(IllegalStateException("AI returned an empty response."))
            Result.success(parseTaskListJson(raw))
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("AI parsing timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "parseNaturalLanguageTasks failed", e)
            Result.failure(e)
        }
    }

    suspend fun parseVoiceNoteAudio(
        audioBytes: ByteArray,
        mimeType: String,
        members: List<HouseholdMember>,
        beneficiaries: List<Beneficiary>,
        providers: List<ProviderTemplate>
    ): Result<List<ParsedTaskDraft>> {
        if (audioBytes.size > 18 * 1024 * 1024) {
            return Result.failure(IllegalArgumentException("Voice note is too large (max 18MB)."))
        }
        return try {
            val prompt = content {
                inlineData(audioBytes, mimeType)
                text(buildContextPrompt(members, beneficiaries, providers))
                text(
                    """
                    Listen carefully to this household voice note and extract EVERY distinct actionable task, recurring routine, or family goal mentioned — with assignee, beneficiary, due date/cutoff, portal/contact details, and execution instructions — into the JSON 'tasks' list.
                    If only one task is mentioned, return a single item in 'tasks'.
                    """.trimIndent()
                )
            }
            val raw = runWithFallback(primaryMultiTaskModel, fallbackMultiTaskModel) { m ->
                streamText(m, prompt)
            }
            if (raw.isBlank()) return Result.failure(IllegalStateException("AI returned an empty response."))
            Result.success(parseTaskListJson(raw))
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Voice parsing timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "parseVoiceNoteAudio failed", e)
            Result.failure(e)
        }
    }

    suspend fun parseDocumentImages(
        bitmaps: List<Bitmap>,
        members: List<HouseholdMember>,
        beneficiaries: List<Beneficiary>,
        providers: List<ProviderTemplate>
    ): Result<List<ParsedTaskDraft>> {
        if (bitmaps.isEmpty()) return Result.success(emptyList())
        val limited = bitmaps.take(5)
        val maxDimPerImage = if (limited.size > 1) 1280 else 1600
        return try {
            val prompt = content {
                limited.forEach { bmp ->
                    image(scaleBitmapForAi(bmp, maxDimPerImage))
                }
                text(buildContextPrompt(members, beneficiaries, providers))
                text(
                    "Extract every actionable household task, deadline, permission slip, club schedule, or bill across ${if (limited.size > 1) "all ${limited.size} images" else "this image"} into the JSON 'tasks' list."
                )
            }
            val raw = runWithFallback(primaryMultiTaskModel, fallbackMultiTaskModel) { m ->
                streamText(m, prompt)
            }
            if (raw.isBlank()) return Result.failure(IllegalStateException("AI returned an empty response."))
            Result.success(parseTaskListJson(raw))
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Document scan timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "parseDocumentImages failed", e)
            Result.failure(e)
        }
    }

    suspend fun parseDocumentPdf(
        pdfBytes: ByteArray,
        members: List<HouseholdMember>,
        beneficiaries: List<Beneficiary>,
        providers: List<ProviderTemplate>
    ): Result<List<ParsedTaskDraft>> {
        if (pdfBytes.size > 18 * 1024 * 1024) {
            return Result.failure(IllegalArgumentException("PDF file is too large (max 18MB)."))
        }
        return try {
            val prompt = content {
                inlineData(pdfBytes, "application/pdf")
                text(buildContextPrompt(members, beneficiaries, providers))
                text("Read this household PDF document (e.g. school letter, schedule, invoice) and extract all actionable tasks, cutoff rules, portals, and instructions into the JSON 'tasks' list.")
            }
            val raw = runWithFallback(primaryMultiTaskModel, fallbackMultiTaskModel) { m ->
                streamText(m, prompt)
            }
            if (raw.isBlank()) return Result.failure(IllegalStateException("AI returned an empty response."))
            Result.success(parseTaskListJson(raw))
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("PDF scan timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "parseDocumentPdf failed", e)
            Result.failure(e)
        }
    }

    suspend fun parseSharedEmailContent(
        subject: String?,
        bodyText: String?,
        emailHints: List<String>,
        pdfAttachments: List<ByteArray>,
        imageBitmaps: List<Bitmap>,
        attachmentNames: List<String> = emptyList(),
        members: List<HouseholdMember>,
        beneficiaries: List<Beneficiary>,
        providers: List<ProviderTemplate>
    ): Result<List<ParsedTaskDraft>> {
        val totalPdfSize = pdfAttachments.sumOf { it.size }
        if (totalPdfSize > 18 * 1024 * 1024) {
            return Result.failure(IllegalArgumentException("Attached PDFs exceed the 18MB size limit."))
        }
        val limitedImages = imageBitmaps.take(4)
        val maxImageDim = if (limitedImages.size > 1 || pdfAttachments.isNotEmpty()) 1280 else 1600
        return try {
            val emailSection = buildString {
                if (!subject.isNullOrBlank()) appendLine("Email Subject: $subject")
                if (emailHints.isNotEmpty()) appendLine("Email Addresses Mentioned: ${emailHints.joinToString(", ")}")
                if (attachmentNames.isNotEmpty()) appendLine("Attachments: ${attachmentNames.joinToString(", ")}")
                if (!bodyText.isNullOrBlank()) {
                    appendLine("Email Body:")
                    appendLine(bodyText.take(10_000))
                }
            }.trim()

            val prompt = content {
                pdfAttachments.take(3).forEach { pdf ->
                    inlineData(pdf, "application/pdf")
                }
                limitedImages.forEach { bmp ->
                    image(scaleBitmapForAi(bmp, maxImageDim))
                }
                text(buildContextPrompt(members, beneficiaries, providers))
                text(
                    """
                    Analyze this shared email (and all attached documents/images) and extract EVERY actionable household task, deadline, booking cutoff, portal URL, reference number, and sender/provider contact info into the JSON 'tasks' list.
                    If only one task is present, return a single item in 'tasks'.
                    
                    $emailSection
                    """.trimIndent()
                )
            }
            val raw = runWithFallback(primaryMultiTaskModel, fallbackMultiTaskModel) { m ->
                streamText(m, prompt)
            }
            if (raw.isBlank()) return Result.failure(IllegalStateException("AI returned an empty response."))
            Result.success(parseTaskListJson(raw))
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Shared email parsing timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "parseSharedEmailContent failed", e)
            Result.failure(e)
        }
    }

    suspend fun autoEnrichItem(
        item: HouseholdItem,
        providers: List<ProviderTemplate>,
        pastItems: List<HouseholdItem>
    ): Result<HouseholdItem> {
        return try {
            val providerInfo = providers.joinToString("\n") {
                "- ${it.name}: url=${it.portalUrl}, contact=${it.contactName} ${it.contactPhone} ${it.contactEmail}, vault=${it.vaultTag}, ref=${it.referenceCode}, notes=${it.defaultInstructions}"
            }
            val pastContext = pastItems.take(15).joinToString("\n") {
                "- ${it.title} (${it.category}): url=${it.portalUrl}, vault=${it.vaultTag}, ref=${it.referenceCode}"
            }
            val prompt = content {
                text(
                    """
                    Enrich this household task so ANY family member can execute it with zero hand-holding.
                    Task: ${item.title}
                    Category: ${item.categoryEnum.label}
                    Beneficiary: ${item.beneficiaryName}
                    Current notes: ${item.instructionsMarkdown.orEmpty()}
                    
                    Saved Providers:
                    $providerInfo
                    
                    Recent Household History:
                    $pastContext
                    
                    Attach matching portal/contact/vault/reference if found in household data, and write crisp 1-2-3 Markdown step-by-step instructions.
                    """.trimIndent()
                )
            }
            val raw = runWithFallback(primaryEnrichModel, fallbackEnrichModel) { m ->
                streamText(m, prompt)
            }
            if (raw.isBlank()) return Result.failure(IllegalStateException("AI returned an empty response."))
            val obj = JSONObject(raw)
            val enriched = item.copy(
                portalUrl = item.portalUrl ?: obj.optNullableString("portalUrl"),
                contactName = item.contactName ?: obj.optNullableString("contactName"),
                contactPhone = item.contactPhone ?: obj.optNullableString("contactPhone"),
                contactEmail = item.contactEmail ?: obj.optNullableString("contactEmail"),
                vaultTag = item.vaultTag ?: obj.optNullableString("vaultTag"),
                referenceCode = item.referenceCode ?: obj.optNullableString("referenceCode"),
                instructionsMarkdown = obj.optNullableString("instructionsMarkdown") ?: item.instructionsMarkdown
            )
            Result.success(enriched)
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Auto-enrichment timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "autoEnrichItem failed", e)
            Result.failure(e)
        }
    }

    suspend fun draftProviderMessage(
        item: HouseholdItem,
        senderName: String,
        isFollowUp: Boolean = false
    ): Result<String> {
        return try {
            val modePrompt = if (isFollowUp) {
                "Draft a polite, warm follow-up message (ready to send via SMS or email) because this item has been waiting on an external reply for over 72 hours."
            } else {
                "Draft a concise, polite message (ready to send via SMS or email) to the provider/contact for this task (e.g., confirming attendance, asking availability, or clarifying details)."
            }
            val prompt = content {
                text(
                    """
                    $modePrompt
                    Include subject line on first line if email-style, then the short message body.
                    Task: ${item.title}
                    Beneficiary: ${item.beneficiaryName}
                    Provider: ${item.providerName ?: item.contactName ?: "Provider"}
                    Reference Code: ${item.referenceCode ?: "N/A"}
                    Notes: ${item.instructionsMarkdown ?: "N/A"}
                    Sender Name: $senderName
                    """.trimIndent()
                )
            }
            val text = runWithFallback(primaryTextModel, fallbackTextModel) { m ->
                streamText(m, prompt)
            }
            if (text.isBlank()) Result.failure(IllegalStateException("Empty draft returned."))
            else Result.success(text.trim())
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Message drafting timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "draftProviderMessage failed", e)
            Result.failure(e)
        }
    }

    suspend fun analyzeWorkloadBalance(
        items: List<HouseholdItem>,
        members: List<HouseholdMember>
    ): Result<Pair<String, List<WorkloadSuggestion>>> {
        return try {
            val active = items.filter { it.statusEnum != TaskStatus.COMPLETED && it.moduleTypeEnum != ModuleType.VALUE }
            if (active.isEmpty() || members.isEmpty()) {
                return Result.success("Add tasks and household members to unlock weekly AI workload balancing." to emptyList())
            }
            val memberList = members.joinToString(", ") { "${it.displayName} (uid=${it.userId}, role=${it.role})" }
            val taskList = active.take(30).joinToString("\n") {
                "- id=${it.id} | title=${it.title} | priority=${it.priority} | assignee=${it.assigneeName ?: "Unassigned"} | category=${it.category}"
            }
            val prompt = content {
                text(
                    """
                    Analyze this family's weekly task workload and suggest up to 3 balanced reassignments (either assigning unassigned tasks or moving tasks from an overloaded member to a lighter-loaded member).
                    Members: $memberList
                    Active Tasks:
                    $taskList
                    """.trimIndent()
                )
            }
            val raw = runWithFallback(primaryWorkloadModel, fallbackWorkloadModel) { m ->
                streamText(m, prompt)
            }
            if (raw.isBlank()) return Result.failure(IllegalStateException("Empty workload response."))
            val json = JSONObject(raw)
            val summary = json.optString("summary", "Workload analyzed.")
            val arr = json.optJSONArray("suggestions") ?: JSONArray()
            val suggestions = (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.getJSONObject(idx)
                val itemId = obj.optString("itemId")
                val targetName = obj.optString("suggestedAssigneeName")
                val matchedMember = members.firstOrNull {
                    it.displayName.equals(targetName, ignoreCase = true) ||
                        it.displayName.contains(targetName, ignoreCase = true)
                }
                if (itemId.isBlank() || matchedMember == null) null
                else WorkloadSuggestion(
                    summary = summary,
                    itemId = itemId,
                    itemTitle = obj.optString("itemTitle"),
                    suggestedAssigneeUid = matchedMember.userId,
                    suggestedAssigneeName = matchedMember.displayName,
                    reason = obj.optString("reason")
                )
            }
            Result.success(summary to suggestions)
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Workload analysis timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "analyzeWorkloadBalance failed", e)
            Result.failure(e)
        }
    }

    suspend fun extractInviteCodeFromImage(bitmap: Bitmap): Result<String> {
        return try {
            // 1. Deterministic on-device QR decoding (ML Kit + ZXing)
            com.example.share.InviteQrCodec.decodeInviteCodeFromBitmap(bitmap)?.let { decoded ->
                return Result.success(decoded)
            }

            // 2. Fallback to Gemini OCR when image shows printed/handwritten 6-char text
            val scaled = scaleBitmapForAi(com.example.share.InviteQrCodec.ensureSoftwareBitmap(bitmap))
            val prompt = content {
                image(scaled)
                text(
                    "Read the 6-character OurHome invite code (letters and digits only) or decode any QR code visible in this image. " +
                        "Return ONLY the 6-character uppercase code, or NONE if no code is present."
                )
            }
            val raw = runWithFallback(primaryTextModel, fallbackTextModel) { m ->
                streamText(m, prompt)
            }
            val match = Regex("[A-Z0-9]{6}").find(raw.uppercase())?.value
            if (match != null && match != "NONE") {
                Result.success(match)
            } else {
                Result.failure(IllegalArgumentException("No valid QR code or 6-character invite code was detected. Try holding steady or entering the code manually."))
            }
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("QR code scan timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "extractInviteCodeFromImage failed", e)
            Result.failure(e)
        }
    }

    private fun scaleBitmapForAi(bitmap: Bitmap, maxDim: Int = 1600): Bitmap {
        val safeBitmap = com.example.share.InviteQrCodec.ensureSoftwareBitmap(bitmap)
        if (safeBitmap.width <= maxDim && safeBitmap.height <= maxDim) return safeBitmap
        val ratio = minOf(maxDim.toFloat() / safeBitmap.width, maxDim.toFloat() / safeBitmap.height)
        val w = (safeBitmap.width * ratio).toInt().coerceAtLeast(1)
        val h = (safeBitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(safeBitmap, w, h, true)
    }

    companion object {
        internal fun parseTaskListJson(raw: String): List<ParsedTaskDraft> {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return emptyList()
            val json = JSONObject(trimmed)
            val arr = json.optJSONArray("tasks")
            if (arr != null) {
                return (0 until arr.length()).mapNotNull { idx ->
                    val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                    parseDraftJson(obj).takeIf { it.title.isNotBlank() }
                }
            }
            return if (json.has("title")) {
                listOfNotNull(parseDraftJson(json).takeIf { it.title.isNotBlank() })
            } else {
                emptyList()
            }
        }

        internal fun parseDraftJson(obj: JSONObject): ParsedTaskDraft {
            val iso = obj.optNullableString("dueDateIso")
            val millis = parseIsoToMillis(iso)
            return ParsedTaskDraft(
                title = obj.optString("title", "New Household Task").trim(),
                moduleType = ModuleType.safeValueOf(obj.optString("moduleType")),
                priority = TaskPriority.safeValueOf(obj.optString("priority")),
                category = HouseholdCategory.safeValueOf(obj.optString("category")),
                assigneeName = obj.optNullableString("assigneeName"),
                beneficiaryName = obj.optString("beneficiaryName", "Whole Family").ifBlank { "Whole Family" },
                providerName = obj.optNullableString("providerName"),
                dueDateIsoOrLabel = iso,
                dueDateMillis = millis,
                cutoffRule = obj.optNullableString("cutoffRule"),
                reminderLeadHours = obj.optLong("reminderLeadHours", 2L).coerceIn(1L, 72L),
                recurrenceCadence = obj.optNullableString("recurrenceCadence"),
                portalUrl = obj.optNullableString("portalUrl"),
                contactName = obj.optNullableString("contactName"),
                contactPhone = obj.optNullableString("contactPhone"),
                contactEmail = obj.optNullableString("contactEmail"),
                vaultTag = obj.optNullableString("vaultTag"),
                referenceCode = obj.optNullableString("referenceCode"),
                instructionsMarkdown = obj.optNullableString("instructionsMarkdown")
            )
        }

        private fun JSONObject.optNullableString(key: String): String? {
            if (!has(key) || isNull(key)) return null
            val s = optString(key, "").trim()
            return s.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
        }

        private fun parseIsoToMillis(iso: String?): Long? {
            if (iso.isNullOrBlank()) return null
            val patterns = listOf("yyyy-MM-dd'T'HH:mm", "yyyy-MM-dd HH:mm", "yyyy-MM-dd")
            for (p in patterns) {
                try {
                    return SimpleDateFormat(p, Locale.US).parse(iso)?.time
                } catch (_: Exception) { }
            }
            return null
        }
    }
}
