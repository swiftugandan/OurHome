package com.example.export

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.model.Household
import com.example.model.HouseholdItem
import com.example.model.ModuleType
import com.example.model.TaskStatus
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BackupFileSummary(
    val fileName: String,
    val filePath: String,
    val rowCount: Int,
    val activeTodos: Int,
    val routinesCount: Int,
    val valuesCount: Int,
    val completedCount: Int,
    val createdAtMillis: Long,
    val previewCsvLines: List<String>,
    val shareUri: Uri
)

class SpreadsheetBackupEngine(private val context: Context) {

    private val backupDir: File
        get() = File(context.filesDir, "backups").apply { if (!exists()) mkdirs() }

    fun generateCsvContent(
        household: Household,
        items: List<HouseholdItem>
    ): String {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        val sb = StringBuilder()

        // Header metadata row + columns compatible with Google Sheets & Excel
        sb.appendLine(
            listOf(
                "Household",
                "Module",
                "Title",
                "Status",
                "Priority",
                "Category",
                "Assignee",
                "Beneficiary",
                "Provider",
                "Due / Cutoff",
                "Recurrence",
                "Goal Progress",
                "Portal URL",
                "Vault Tag",
                "Reference Code",
                "Contact Name",
                "Contact Phone",
                "Contact Email",
                "Instructions",
                "Last Updated"
            ).joinToString(",") { escapeCsv(it) }
        )

        val sorted = items.sortedWith(
            compareBy<HouseholdItem> { it.statusEnum == TaskStatus.COMPLETED }
                .thenBy { it.moduleTypeEnum.ordinal }
                .thenBy { it.dueDateMillis ?: Long.MAX_VALUE }
        )

        for (item in sorted) {
            val dueText = item.dueDateMillis?.let { dateFormat.format(Date(it)) }
                ?: item.cutoffRule
                ?: ""
            val progressText = if (item.moduleTypeEnum == ModuleType.VALUE) {
                "${item.goalProgressCurrent}/${item.goalProgressTarget}"
            } else {
                ""
            }
            val updatedText = item.updatedAt?.toDate()?.let { dateFormat.format(it) } ?: ""

            sb.appendLine(
                listOf(
                    household.name,
                    item.moduleTypeEnum.label,
                    item.title,
                    item.statusEnum.label,
                    item.priorityEnum.label,
                    item.categoryEnum.label,
                    item.assigneeName ?: "Unassigned",
                    item.beneficiaryName,
                    item.providerName.orEmpty(),
                    dueText,
                    item.recurrenceCadence.orEmpty(),
                    progressText,
                    item.portalUrl.orEmpty(),
                    item.vaultTag.orEmpty(),
                    item.referenceCode.orEmpty(),
                    item.contactName.orEmpty(),
                    item.contactPhone.orEmpty(),
                    item.contactEmail.orEmpty(),
                    item.instructionsMarkdown.orEmpty().replace("\n", " | "),
                    updatedText
                ).joinToString(",") { escapeCsv(it) }
            )
        }

        return sb.toString()
    }

    fun exportSnapshot(
        household: Household,
        items: List<HouseholdItem>,
        isDailyAuto: Boolean = false
    ): BackupFileSummary {
        val dayStamp = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val timeStamp = SimpleDateFormat("HHmmss", Locale.getDefault()).format(Date())
        val prefix = if (isDailyAuto) "OurHome_DailySync_$dayStamp" else "OurHome_Export_${dayStamp}_$timeStamp"
        val safeName = prefix.replace(Regex("[^a-zA-Z0-9_\\-]"), "_") + ".csv"
        val file = File(backupDir, safeName)

        val csv = generateCsvContent(household, items)
        file.writeText(csv, Charsets.UTF_8)

        val shareUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )

        val lines = csv.lines().filter { it.isNotBlank() }
        return BackupFileSummary(
            fileName = safeName,
            filePath = file.absolutePath,
            rowCount = items.size,
            activeTodos = items.count { it.moduleTypeEnum == ModuleType.TODO && it.statusEnum != TaskStatus.COMPLETED },
            routinesCount = items.count { it.moduleTypeEnum == ModuleType.ROUTINE },
            valuesCount = items.count { it.moduleTypeEnum == ModuleType.VALUE },
            completedCount = items.count { it.statusEnum == TaskStatus.COMPLETED },
            createdAtMillis = System.currentTimeMillis(),
            previewCsvLines = lines.take(12),
            shareUri = shareUri
        )
    }

    fun loadLatestBackupFromDisk(currentItems: List<HouseholdItem> = emptyList()): BackupFileSummary? {
        val file = listRecentBackups().firstOrNull() ?: return null
        val lines = runCatching { file.readLines(Charsets.UTF_8) }.getOrNull()?.filter { it.isNotBlank() }.orEmpty()
        val dataRowCount = (lines.size - 1).coerceAtLeast(0)
        return BackupFileSummary(
            fileName = file.name,
            filePath = file.absolutePath,
            rowCount = if (currentItems.isNotEmpty()) currentItems.size else dataRowCount,
            activeTodos = currentItems.count { it.moduleTypeEnum == ModuleType.TODO && it.statusEnum != TaskStatus.COMPLETED },
            routinesCount = currentItems.count { it.moduleTypeEnum == ModuleType.ROUTINE },
            valuesCount = currentItems.count { it.moduleTypeEnum == ModuleType.VALUE },
            completedCount = currentItems.count { it.statusEnum == TaskStatus.COMPLETED },
            createdAtMillis = file.lastModified(),
            previewCsvLines = lines.take(12),
            shareUri = uriForFile(file)
        )
    }

    fun listRecentBackups(): List<File> {
        return backupDir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".csv") }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }

    fun uriForFile(file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    private fun escapeCsv(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        return if (needsQuotes) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }
}
