package com.example.integration.documents

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.StatFs
import android.provider.OpenableColumns
import com.example.core.common.FormatUtils
import com.example.data.model.IsoAccessStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest

data class DocumentDetails(
    val uri: String,
    val fileName: String,
    val fileSizeBytes: Long,
    val storageLocation: String,
    val accessStatus: IsoAccessStatus
)

class DocumentManager(private val context: Context) {
    private val backupDir: File
        get() = File(context.filesDir, "save_backups").apply { if (!exists()) mkdirs() }

    private val artworkDir: File
        get() = File(context.filesDir, "custom_artwork").apply { if (!exists()) mkdirs() }

    fun takePersistableReadPermission(uri: Uri): Boolean {
        return runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, flags)
            true
        }.getOrDefault(false)
    }

    fun takePersistableReadWritePermission(uri: Uri): Boolean {
        return runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, flags)
            true
        }.getOrDefault(takePersistableReadPermission(uri))
    }

    suspend fun inspectDocument(uriString: String): DocumentDetails = withContext(Dispatchers.IO) {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull()
            ?: return@withContext DocumentDetails(
                uri = uriString,
                fileName = "Invalid URI",
                fileSizeBytes = 0L,
                storageLocation = "Unknown",
                accessStatus = IsoAccessStatus.MISSING
            )

        var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "Unknown file"
        var fileSize = 0L

        val queryOk = runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        displayName = cursor.getString(nameIdx)
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        fileSize = cursor.getLong(sizeIdx)
                    }
                }
            }
            true
        }.isSuccess

        val status = checkReadability(uri, queryOk)
        DocumentDetails(
            uri = uriString,
            fileName = displayName,
            fileSizeBytes = fileSize,
            storageLocation = FormatUtils.formatStorageLocation(uriString),
            accessStatus = status
        )
    }

    fun checkReadability(uri: Uri, querySucceeded: Boolean = true): IsoAccessStatus {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val probe = ByteArray(1)
                stream.read(probe)
                IsoAccessStatus.READY
            } ?: IsoAccessStatus.MISSING
        } catch (_: SecurityException) {
            IsoAccessStatus.PERMISSION_REVOKED
        } catch (_: Exception) {
            if (!querySucceeded) IsoAccessStatus.PERMISSION_REVOKED else IsoAccessStatus.MISSING
        }
    }

    suspend fun inspectIsoMetadata(uriString: String): IsoMetadata = withContext(Dispatchers.IO) {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull()
            ?: return@withContext IsoMetadata(null, null, null)
        IsoInspector.inspect {
            context.contentResolver.openInputStream(uri)
        }
    }

    suspend fun computeSha256(
        uriString: String,
        expectedSizeBytes: Long,
        onProgress: (Float) -> Unit
    ): String = withContext(Dispatchers.IO) {
        val uri = Uri.parse(uriString)
        val input: InputStream = if (uri.scheme == "file" && uri.path != null) {
            FileInputStream(File(uri.path!!))
        } else {
            context.contentResolver.openInputStream(uri)
                ?: error("Cannot open file stream for checksum calculation.")
        }
        input.use { stream ->
            computeSha256FromStream(stream, expectedSizeBytes, onProgress)
        }
    }

    suspend fun computeSha256ForFile(
        filePath: String,
        onProgress: (Float) -> Unit = {}
    ): String = withContext(Dispatchers.IO) {
        val file = File(filePath)
        require(file.exists()) { "Backup file no longer exists on disk." }
        FileInputStream(file).use { stream ->
            computeSha256FromStream(stream, file.length(), onProgress)
        }
    }

    suspend fun computeSha256FromStream(
        stream: InputStream,
        expectedSizeBytes: Long,
        onProgress: (Float) -> Unit
    ): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(128 * 1024)
        var bytesReadTotal = 0L
        var lastReported = -1f
        while (true) {
            currentCoroutineContext().ensureActive()
            val read = stream.read(buffer)
            if (read <= 0) break
            digest.update(buffer, 0, read)
            bytesReadTotal += read
            if (expectedSizeBytes > 0L) {
                val progress = (bytesReadTotal.toFloat() / expectedSizeBytes.toFloat()).coerceIn(0f, 1f)
                if (progress - lastReported >= 0.01f || progress >= 1f) {
                    lastReported = progress
                    onProgress(progress)
                }
            }
        }
        onProgress(1f)
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun getAvailableStorageBytes(): Long {
        return runCatching {
            val stat = StatFs(context.filesDir.absolutePath)
            stat.availableBytes
        }.getOrDefault(0L)
    }

    suspend fun copyUriToBackupVault(
        sourceUriString: String,
        suggestedName: String,
        expectedSizeBytes: Long
    ): File = withContext(Dispatchers.IO) {
        val available = getAvailableStorageBytes()
        if (expectedSizeBytes > 0L && available > 0L && expectedSizeBytes + 1_048_576L > available) {
            error("Insufficient storage space. Free space: ${FormatUtils.formatBytes(available)}.")
        }
        val safeName = suggestedName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val target = File(backupDir, "${System.currentTimeMillis()}_$safeName")
        val uri = Uri.parse(sourceUriString)
        val input = context.contentResolver.openInputStream(uri)
            ?: error("Unable to read source save file. Permission may have been revoked.")
        input.use { src ->
            FileOutputStream(target).use { dst ->
                streamCopy(src, dst)
            }
        }
        target
    }

    suspend fun duplicateLocalBackup(sourceFilePath: String, label: String): File =
        withContext(Dispatchers.IO) {
            val srcFile = File(sourceFilePath)
            require(srcFile.exists()) { "Source backup file not found." }
            val safe = label.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val target = File(backupDir, "${System.currentTimeMillis()}_safety_$safe")
            FileInputStream(srcFile).use { src ->
                FileOutputStream(target).use { dst ->
                    streamCopy(src, dst)
                }
            }
            target
        }

    suspend fun exportBackupToUri(backupFilePath: String, destinationUri: Uri): Long =
        withContext(Dispatchers.IO) {
            val srcFile = File(backupFilePath)
            require(srcFile.exists()) { "Backup file not found in local vault." }
            val output = context.contentResolver.openOutputStream(destinationUri, "wt")
                ?: error("Unable to open destination file for writing.")
            output.use { dst ->
                FileInputStream(srcFile).use { src ->
                    streamCopy(src, dst)
                }
            }
        }

    suspend fun copyArtworkBitmapToInternal(bitmap: Bitmap, prefix: String): String =
        withContext(Dispatchers.IO) {
            val outFile = File(artworkDir, "${prefix}_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            Uri.fromFile(outFile).toString()
        }

    fun deleteBackupFileIfExists(path: String) {
        runCatching {
            val file = File(path)
            if (file.exists() && file.canonicalPath.startsWith(backupDir.canonicalPath)) {
                file.delete()
            }
        }
    }

    private suspend fun streamCopy(src: InputStream, dst: OutputStream): Long {
        val buffer = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            currentCoroutineContext().ensureActive()
            val read = src.read(buffer)
            if (read <= 0) break
            dst.write(buffer, 0, read)
            total += read
        }
        dst.flush()
        return total
    }
}
