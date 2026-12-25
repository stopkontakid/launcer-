package com.example.integration.documents

import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class IsoMetadata(
    val serial: String?,
    val region: String?,
    val volumeId: String?
)

/**
 * Lightweight, streaming ISO 9660 inspector for PlayStation 2 disc images.
 * Reads only the Primary Volume Descriptor (sector 16), root directory record, and
 * SYSTEM.CNF file — never loading multi-gigabyte ISOs into RAM.
 */
object IsoInspector {
    private const val SECTOR_SIZE = 2048
    private const val PVD_SECTOR = 16L
    private const val MAX_SYSTEM_CNF_BYTES = 16 * 1024
    private const val MAX_ROOT_DIR_BYTES = 64 * 1024

    private val bootSerialRegex = Regex(
        """BOOT2\s*=\s*cdrom0:\\?([A-Z]{4})[_-]?(\d{3})\.?(\d{2})""",
        RegexOption.IGNORE_CASE
    )
    private val genericSerialRegex = Regex(
        """\b(SCUS|SLUS|SCES|SLES|SCPS|SLPS|SLPM|SCCS|SCKA|SLKA)[_-]?(\d{3})\.?(\d{2})\b""",
        RegexOption.IGNORE_CASE
    )

    fun parseSystemCnf(text: String): Pair<String?, String?> {
        val match = bootSerialRegex.find(text) ?: genericSerialRegex.find(text) ?: return null to null
        val prefix = match.groupValues[1].uppercase()
        val major = match.groupValues[2]
        val minor = match.groupValues[3]
        val serial = "$prefix-$major$minor"
        val region = regionFromPrefix(prefix)
        return serial to region
    }

    fun regionFromPrefix(prefix: String): String = when (prefix.uppercase()) {
        "SCUS", "SLUS" -> "NTSC-U"
        "SCES", "SLES" -> "PAL"
        "SCPS", "SLPS", "SLPM" -> "NTSC-J"
        "SCKA", "SLKA" -> "NTSC-K"
        "SCCS" -> "NTSC-C"
        else -> "Unknown"
    }

    fun inspect(openStream: () -> InputStream?): IsoMetadata {
        return runCatching {
            val pvd = openStream()?.use { stream ->
                if (!skipFully(stream, PVD_SECTOR * SECTOR_SIZE)) return@use null
                readExactly(stream, SECTOR_SIZE)
            } ?: return IsoMetadata(null, null, null)

            // Verify ISO 9660 signature: type 0x01 and "CD001"
            if (pvd[0].toInt() != 1 || String(pvd, 1, 5, Charsets.US_ASCII) != "CD001") {
                return IsoMetadata(null, null, null)
            }

            val volumeId = String(pvd, 40, 32, Charsets.US_ASCII).trim().takeIf { it.isNotEmpty() }

            // Root directory record starts at offset 156 inside PVD
            val rootExtentLba = readLeUInt32(pvd, 156 + 2)
            val rootDataLength = readLeUInt32(pvd, 156 + 10)
                .coerceAtMost(MAX_ROOT_DIR_BYTES.toLong())
                .toInt()
            if (rootExtentLba <= 0L || rootDataLength <= 0) {
                return IsoMetadata(null, null, volumeId)
            }

            val rootDir = openStream()?.use { stream ->
                if (!skipFully(stream, rootExtentLba * SECTOR_SIZE)) return@use null
                readExactly(stream, rootDataLength)
            } ?: return IsoMetadata(null, null, volumeId)

            val systemCnfLoc = findFileInDirectory(rootDir, "SYSTEM.CNF")
                ?: return IsoMetadata(null, null, volumeId)

            val cnfSize = systemCnfLoc.second.coerceAtMost(MAX_SYSTEM_CNF_BYTES.toLong()).toInt()
            val cnfBytes = openStream()?.use { stream ->
                if (!skipFully(stream, systemCnfLoc.first * SECTOR_SIZE)) return@use null
                readExactly(stream, cnfSize)
            } ?: return IsoMetadata(null, null, volumeId)

            val cnfText = String(cnfBytes, Charsets.US_ASCII)
            val (serial, region) = parseSystemCnf(cnfText)
            IsoMetadata(serial = serial, region = region, volumeId = volumeId)
        }.getOrDefault(IsoMetadata(null, null, null))
    }

    private fun findFileInDirectory(dirBytes: ByteArray, targetName: String): Pair<Long, Long>? {
        var offset = 0
        while (offset < dirBytes.size) {
            val recordLen = dirBytes[offset].toInt() and 0xFF
            if (recordLen == 0) {
                // Jump to next sector boundary
                val nextSector = ((offset / SECTOR_SIZE) + 1) * SECTOR_SIZE
                if (nextSector <= offset || nextSector >= dirBytes.size) break
                offset = nextSector
                continue
            }
            if (offset + recordLen > dirBytes.size) break
            val nameLen = dirBytes[offset + 32].toInt() and 0xFF
            if (offset + 33 + nameLen <= dirBytes.size && nameLen > 0) {
                val rawName = String(dirBytes, offset + 33, nameLen, Charsets.US_ASCII)
                val cleanName = rawName.substringBefore(';').uppercase()
                if (cleanName == targetName.uppercase()) {
                    val extentLba = readLeUInt32(dirBytes, offset + 2)
                    val dataLength = readLeUInt32(dirBytes, offset + 10)
                    return extentLba to dataLength
                }
            }
            offset += recordLen
        }
        return null
    }

    private fun readLeUInt32(bytes: ByteArray, offset: Int): Long {
        if (offset + 4 > bytes.size) return 0L
        return ByteBuffer.wrap(bytes, offset, 4)
            .order(ByteOrder.LITTLE_ENDIAN)
            .int.toLong() and 0xFFFFFFFFL
    }

    private fun skipFully(stream: InputStream, bytesToSkip: Long): Boolean {
        var remaining = bytesToSkip
        val discard = ByteArray(16 * 1024)
        while (remaining > 0) {
            val skipped = stream.skip(remaining)
            if (skipped > 0) {
                remaining -= skipped
            } else {
                val read = stream.read(discard, 0, minOf(discard.size.toLong(), remaining).toInt())
                if (read <= 0) return false
                remaining -= read
            }
        }
        return true
    }

    private fun readExactly(stream: InputStream, length: Int): ByteArray? {
        val result = ByteArray(length)
        var offset = 0
        while (offset < length) {
            val read = stream.read(result, offset, length - offset)
            if (read <= 0) break
            offset += read
        }
        return if (offset == 0) null else if (offset == length) result else result.copyOf(offset)
    }
}
