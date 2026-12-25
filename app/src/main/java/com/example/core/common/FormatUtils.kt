package com.example.core.common

import android.net.Uri
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FormatUtils {
    private val sizeFormat = DecimalFormat("0.00")
    private val dateFormat = SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.getDefault())
    private val shortDateFormat = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> "${sizeFormat.format(bytes / gb)} GB"
            bytes >= mb -> "${sizeFormat.format(bytes / mb)} MB"
            bytes >= kb -> "${DecimalFormat("0.0").format(bytes / kb)} KB"
            else -> "$bytes B"
        }
    }

    fun formatTimestamp(timestampMs: Long?): String {
        if (timestampMs == null || timestampMs <= 0L) return "Never"
        return dateFormat.format(Date(timestampMs))
    }

    fun formatShortDate(timestampMs: Long?): String {
        if (timestampMs == null || timestampMs <= 0L) return "—"
        return shortDateFormat.format(Date(timestampMs))
    }

    fun formatStorageLocation(uriString: String?): String {
        if (uriString.isNullOrBlank()) return "Unknown location"
        return runCatching {
            val uri = Uri.parse(uriString)
            val docSegment = uri.lastPathSegment.orEmpty()
            when {
                docSegment.startsWith("primary:") -> {
                    val path = docSegment.removePrefix("primary:")
                    "Internal Storage / $path"
                }
                docSegment.contains(":") -> {
                    val parts = docSegment.split(":", limit = 2)
                    "External Volume (${parts[0]}) / ${parts.getOrNull(1).orEmpty()}"
                }
                uri.scheme == "file" -> uri.path ?: uriString
                else -> uri.authority ?: "Document Provider"
            }
        }.getOrDefault("Document Provider")
    }

    fun shortenChecksum(checksum: String?): String {
        if (checksum.isNullOrBlank()) return "Not verified"
        return if (checksum.length > 16) {
            "${checksum.take(8)}…${checksum.takeLast(8)}"
        } else {
            checksum
        }
    }
}
