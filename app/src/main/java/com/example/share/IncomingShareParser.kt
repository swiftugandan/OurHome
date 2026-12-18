package com.example.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import java.io.ByteArrayOutputStream
import java.util.UUID

private const val MAX_ATTACHMENT_BYTES = 18 * 1024 * 1024
private const val MAX_SHARED_IMAGES = 4
private const val MAX_SHARED_PDFS = 3

data class IncomingSharePayload(
    val id: String = UUID.randomUUID().toString(),
    val subject: String? = null,
    val bodyText: String? = null,
    val emailHints: List<String> = emptyList(),
    val pdfAttachments: List<ByteArray> = emptyList(),
    val imageBitmaps: List<Bitmap> = emptyList(),
    val attachmentNames: List<String> = emptyList(),
    val sourceLabel: String = "Shared Content"
) {
    val pdfBytes: ByteArray? get() = pdfAttachments.firstOrNull()
    val imageBitmap: Bitmap? get() = imageBitmaps.firstOrNull()
    val attachmentName: String? get() = attachmentNames.firstOrNull()

    val hasContent: Boolean
        get() = !subject.isNullOrBlank() ||
            !bodyText.isNullOrBlank() ||
            pdfAttachments.isNotEmpty() ||
            imageBitmaps.isNotEmpty()

    val previewSummary: String
        get() = IncomingShareParser.buildShareSummaryText(
            subject = subject,
            body = bodyText,
            emailHints = emailHints,
            attachmentName = attachmentNames.takeIf { it.isNotEmpty() }?.joinToString(", ")
        )
}

data class ParsedEmlContent(
    val subject: String? = null,
    val sender: String? = null,
    val body: String? = null,
    val emailAddresses: List<String> = emptyList()
)

object IncomingShareParser {

    fun isSupportedIncomingIntent(intent: Intent?): Boolean {
        val action = intent?.action ?: return false
        return action == Intent.ACTION_SEND ||
            action == Intent.ACTION_SEND_MULTIPLE ||
            (action == Intent.ACTION_VIEW && intent.data != null && intent.type == "message/rfc822")
    }

    fun extractFromIntent(context: Context, intent: Intent?): IncomingSharePayload? {
        if (!isSupportedIncomingIntent(intent) || intent == null) return null

        var subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.trim()?.takeIf { it.isNotEmpty() }
        val rawPlainText = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()?.takeIf { it.isNotEmpty() }
        val rawHtmlText = intent.getStringExtra(Intent.EXTRA_HTML_TEXT)?.trim()?.takeIf { it.isNotEmpty() }
        var bodyText = rawPlainText ?: rawHtmlText?.let { stripHtmlBasic(it) }

        val emailHints = linkedSetOf<String>()
        intent.getStringArrayExtra(Intent.EXTRA_EMAIL)?.forEach { addr ->
            addr.trim().takeIf { it.isNotBlank() }?.let { emailHints.add(it) }
        }
        intent.getStringArrayExtra(Intent.EXTRA_CC)?.forEach { addr ->
            addr.trim().takeIf { it.isNotBlank() }?.let { emailHints.add(it) }
        }

        val uris = collectStreamUris(intent)
        val pdfAttachments = mutableListOf<ByteArray>()
        val imageBitmaps = mutableListOf<Bitmap>()
        val attachmentNames = mutableListOf<String>()
        var cumulativePdfBytes = 0

        for (uri in uris) {
            val mime = resolveMimeType(context, uri, intent.type)
            val displayName = resolveDisplayName(context, uri)
            if (!displayName.isNullOrBlank()) {
                attachmentNames.add(displayName)
            }

            when {
                mime == "application/pdf" || displayName?.endsWith(".pdf", ignoreCase = true) == true -> {
                    if (pdfAttachments.size < MAX_SHARED_PDFS) {
                        val bytes = readLimitedBytes(context, uri)
                        if (bytes != null && bytes.isNotEmpty() && cumulativePdfBytes + bytes.size <= MAX_ATTACHMENT_BYTES) {
                            pdfAttachments.add(bytes)
                            cumulativePdfBytes += bytes.size
                        }
                    }
                }
                mime?.startsWith("image/") == true -> {
                    if (imageBitmaps.size < MAX_SHARED_IMAGES) {
                        decodeBitmap(context, uri)?.let { imageBitmaps.add(it) }
                    }
                }
                mime == "message/rfc822" ||
                    displayName?.endsWith(".eml", ignoreCase = true) == true ||
                    mime?.startsWith("text/") == true -> {
                    val bytes = readLimitedBytes(context, uri)
                    if (bytes != null && bytes.isNotEmpty()) {
                        val rawText = bytes.toString(Charsets.UTF_8)
                        if (mime == "message/rfc822" || displayName?.endsWith(".eml", ignoreCase = true) == true) {
                            val parsedEml = parseRfc822EmailText(rawText)
                            if (subject.isNullOrBlank() && !parsedEml.subject.isNullOrBlank()) {
                                subject = parsedEml.subject
                            }
                            if (!parsedEml.body.isNullOrBlank()) {
                                bodyText = listOfNotNull(bodyText, parsedEml.body)
                                    .distinct()
                                    .joinToString("\n\n")
                            }
                            parsedEml.emailAddresses.forEach { emailHints.add(it) }
                        } else {
                            val cleaned = if (mime == "text/html") stripHtmlBasic(rawText) else rawText.trim()
                            if (cleaned.isNotBlank()) {
                                bodyText = listOfNotNull(bodyText, cleaned)
                                    .distinct()
                                    .joinToString("\n\n")
                            }
                        }
                    }
                }
            }
        }

        val sourceLabel = when {
            pdfAttachments.size > 1 -> "Shared Email / ${pdfAttachments.size} PDFs"
            pdfAttachments.isNotEmpty() -> "Shared Email / PDF"
            imageBitmaps.size > 1 -> "Shared ${imageBitmaps.size} Images"
            imageBitmaps.isNotEmpty() -> "Shared Email / Image"
            emailHints.isNotEmpty() || subject != null -> "Shared Email"
            else -> "Shared from App"
        }

        val payload = IncomingSharePayload(
            subject = subject,
            bodyText = bodyText?.take(12_000),
            emailHints = emailHints.toList(),
            pdfAttachments = pdfAttachments,
            imageBitmaps = imageBitmaps,
            attachmentNames = attachmentNames.distinct(),
            sourceLabel = sourceLabel
        )
        return if (payload.hasContent) payload else null
    }

    private fun collectStreamUris(intent: Intent): List<Uri> {
        val result = linkedSetOf<Uri>()
        intent.data?.let { result.add(it) }

        val single = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
        single?.let { result.add(it) }

        val multi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
        }
        multi?.forEach { result.add(it) }

        val clip = intent.clipData
        if (clip != null) {
            for (i in 0 until clip.itemCount) {
                clip.getItemAt(i).uri?.let { result.add(it) }
            }
        }
        return result.toList()
    }

    private fun resolveMimeType(context: Context, uri: Uri, fallbackType: String?): String? {
        return runCatching { context.contentResolver.getType(uri) }.getOrNull() ?: fallbackType
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull() ?: uri.lastPathSegment
    }

    private fun readLimitedBytes(context: Context, uri: Uri): ByteArray? {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_ATTACHMENT_BYTES) return null
                    out.write(buf, 0, read)
                }
                out.toByteArray()
            }
        }.getOrNull()
    }

    private fun decodeBitmap(context: Context, uri: Uri): Bitmap? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                    val maxDim = 1800
                    val w = info.size.width
                    val h = info.size.height
                    if (w > maxDim || h > maxDim) {
                        val scale = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
                        decoder.setTargetSize((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
            }
        }.getOrNull() ?: runCatching {
            readLimitedBytes(context, uri)?.let { bytes ->
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
        }.getOrNull()
    }

    fun stripHtmlBasic(html: String): String {
        val withNewlines = html
            .replace(Regex("(?is)<(script|style)[^>]*>.*?</\\1>"), " ")
            .replace(Regex("(?i)<br\\s*/?>"), "\n")
            .replace(Regex("(?i)</(p|div|li|tr|h[1-6])>"), "\n")
            .replace(Regex("(?i)<li[^>]*>"), "- ")
            .replace(Regex("<[^>]+>"), " ")
        val decoded = withNewlines
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
        return decoded
            .lines()
            .map { it.replace(Regex("[ \\t]+"), " ").trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
    }

    fun parseRfc822EmailText(rawEml: String): ParsedEmlContent {
        val normalized = rawEml.replace("\r\n", "\n")
        val splitIdx = normalized.indexOf("\n\n")
        val headerBlock = if (splitIdx >= 0) normalized.substring(0, splitIdx) else normalized
        val rawBody = if (splitIdx >= 0) normalized.substring(splitIdx + 2) else ""

        // Unfold RFC 822 multi-line headers
        val unfoldedHeaders = headerBlock.replace(Regex("\n[ \\t]+"), " ")
        var subject: String? = null
        var fromHeader: String? = null
        var replyToHeader: String? = null
        var contentTypeHeader: String? = null

        unfoldedHeaders.lines().forEach { line ->
            val colon = line.indexOf(':')
            if (colon > 0) {
                val key = line.substring(0, colon).trim().lowercase()
                val value = line.substring(colon + 1).trim()
                when (key) {
                    "subject" -> if (subject == null) subject = value
                    "from" -> if (fromHeader == null) fromHeader = value
                    "reply-to" -> if (replyToHeader == null) replyToHeader = value
                    "content-type" -> if (contentTypeHeader == null) contentTypeHeader = value
                }
            }
        }

        val emailRegex = Regex("[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}")
        val emails = linkedSetOf<String>()
        listOfNotNull(fromHeader, replyToHeader).forEach { hdr ->
            emailRegex.findAll(hdr).forEach { emails.add(it.value) }
        }

        val extractedBody = extractReadableMimeBody(rawBody, contentTypeHeader)
        return ParsedEmlContent(
            subject = subject?.takeIf { it.isNotBlank() },
            sender = fromHeader?.takeIf { it.isNotBlank() },
            body = extractedBody?.takeIf { it.isNotBlank() },
            emailAddresses = emails.toList()
        )
    }

    private fun extractReadableMimeBody(rawBody: String, rootContentType: String?): String? {
        if (rawBody.isBlank()) return null
        val boundaryMatch = rootContentType?.let {
            Regex("boundary=\"?([^\";\\s]+)\"?", RegexOption.IGNORE_CASE).find(it)
        }
        if (boundaryMatch == null) {
            return if (rootContentType?.contains("text/html", ignoreCase = true) == true) {
                stripHtmlBasic(rawBody)
            } else {
                rawBody.trim()
            }
        }

        val boundary = "--" + boundaryMatch.groupValues[1]
        val parts = rawBody.split(boundary)
        var plainCandidate: String? = null
        var htmlCandidate: String? = null

        for (part in parts) {
            val trimmed = part.trim()
            if (trimmed.isEmpty() || trimmed == "--") continue
            val partSplit = trimmed.indexOf("\n\n")
            if (partSplit < 0) continue
            val partHeaders = trimmed.substring(0, partSplit).lowercase()
            val partContent = trimmed.substring(partSplit + 2).trim()
            when {
                "content-type: text/plain" in partHeaders && plainCandidate == null -> {
                    plainCandidate = partContent
                }
                "content-type: text/html" in partHeaders && htmlCandidate == null -> {
                    htmlCandidate = stripHtmlBasic(partContent)
                }
            }
        }
        return plainCandidate ?: htmlCandidate ?: rawBody.trim()
    }

    fun buildShareSummaryText(
        subject: String?,
        body: String?,
        emailHints: List<String>,
        attachmentName: String?
    ): String {
        val parts = mutableListOf<String>()
        if (!subject.isNullOrBlank()) parts.add("Subject: $subject")
        if (emailHints.isNotEmpty()) parts.add("Contacts: ${emailHints.joinToString(", ")}")
        if (!attachmentName.isNullOrBlank()) parts.add("Attachment: $attachmentName")
        if (!body.isNullOrBlank()) parts.add(body.trim())
        return parts.joinToString("\n\n").trim()
    }
}
