package com.example.core.emulator

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.view.Surface
import java.io.File
import java.util.zip.ZipFile

sealed class NativeCoreStatus {
    data class Bundled(val hostPresent: Boolean, val corePresent: Boolean) : NativeCoreStatus()
    data class Ready(val coreName: String = "Play! (libplay_libretro.so)") : NativeCoreStatus()
    data class Missing(val reason: String) : NativeCoreStatus()
    data class Running(val isoLabel: String, val isoPath: String) : NativeCoreStatus()
    data class Paused(val isoLabel: String) : NativeCoreStatus()
    data class Error(val message: String) : NativeCoreStatus()
}

/**
 * Standalone Kotlin JNI bridge to libdownhill_host.so + libplay_libretro.so
 * compiled from jpd002/Play- via GitHub Actions Android NDK + CMake (-DBUILD_LIBRETRO_CORE=ON).
 *
 * Uses zero-copy /proc/self/fd/<fd> access via ParcelFileDescriptor for large SAF content:// ISOs
 * so multi-gigabyte disc images are never copied into internal storage.
 */
object NativeCoreBridge {

    // Standard Libretro RETRO_DEVICE_ID_JOYPAD_* indices mapped to DualShock 2 controls
    const val BTN_CROSS = 0      // RETRO_DEVICE_ID_JOYPAD_B
    const val BTN_SQUARE = 1     // RETRO_DEVICE_ID_JOYPAD_Y
    const val BTN_SELECT = 2     // RETRO_DEVICE_ID_JOYPAD_SELECT
    const val BTN_START = 3      // RETRO_DEVICE_ID_JOYPAD_START
    const val BTN_DPAD_UP = 4    // RETRO_DEVICE_ID_JOYPAD_UP
    const val BTN_DPAD_DOWN = 5  // RETRO_DEVICE_ID_JOYPAD_DOWN
    const val BTN_DPAD_LEFT = 6  // RETRO_DEVICE_ID_JOYPAD_LEFT
    const val BTN_DPAD_RIGHT = 7 // RETRO_DEVICE_ID_JOYPAD_RIGHT
    const val BTN_CIRCLE = 8     // RETRO_DEVICE_ID_JOYPAD_A
    const val BTN_TRIANGLE = 9   // RETRO_DEVICE_ID_JOYPAD_X
    const val BTN_L1 = 10        // RETRO_DEVICE_ID_JOYPAD_L
    const val BTN_R1 = 11        // RETRO_DEVICE_ID_JOYPAD_R
    const val BTN_L2 = 12        // RETRO_DEVICE_ID_JOYPAD_L2
    const val BTN_R2 = 13        // RETRO_DEVICE_ID_JOYPAD_R

    const val AXIS_LEFT_X = 0
    const val AXIS_LEFT_Y = 1
    const val AXIS_RIGHT_X = 2
    const val AXIS_RIGHT_Y = 3

    private var hostLoaded: Boolean = false
    private var loadError: String? = null
    private var activeIsoPfd: ParcelFileDescriptor? = null
    private var pendingSurface: Surface? = null

    @Synchronized
    fun ensureHostLoaded(): Boolean {
        if (hostLoaded) return true
        return try {
            System.loadLibrary("downhill_host")
            hostLoaded = true
            loadError = null
            pendingSurface?.let { surface ->
                if (surface.isValid) {
                    runCatching { nativeAttachSurface(surface) }
                }
            }
            true
        } catch (e: UnsatisfiedLinkError) {
            loadError = e.message ?: "Native host library libdownhill_host.so is not bundled in this build."
            false
        } catch (e: Exception) {
            loadError = e.message ?: "Failed to load native host bridge."
            false
        }
    }

    fun readLastBootLog(context: Context): String? = runCatching {
        val file = File(context.filesDir, "play_system/last_play_boot.log")
        if (!file.exists()) return@runCatching null
        val text = file.readText().trim()
        text.ifBlank { null }
    }.getOrNull()

    fun clearLastBootLog(context: Context) {
        runCatching {
            File(context.filesDir, "play_system/last_play_boot.log").delete()
        }
    }

    /**
     * Pure passive check across BOTH nativeLibraryDir AND APK zip entries (sourceDir / splitSourceDirs).
     * Handles modern Android builds where extractNativeLibs=false keeps .so files compressed/unextracted
     * inside base.apk! NEVER calls System.loadLibrary(), dlopen(), or retro_init().
     */
    fun inspectBundleStatus(context: Context): NativeCoreStatus {
        return try {
            val hostName = "libdownhill_host.so"
            val coreName = "libplay_libretro.so"
            val appInfo = context.applicationInfo

            var hostPresent = false
            var corePresent = false

            // 1. Check extracted nativeLibraryDir
            val nativeDir = appInfo.nativeLibraryDir
            if (!nativeDir.isNullOrBlank()) {
                val dir = File(nativeDir)
                hostPresent = File(dir, hostName).exists()
                corePresent = File(dir, coreName).exists()
            }

            // 2. Fallback: scan base.apk + split APKs for unextracted lib/<abi>/*.so entries
            val foundInApk = mutableSetOf<String>()
            if (!hostPresent || !corePresent) {
                val apkPaths = buildList {
                    if (!appInfo.sourceDir.isNullOrBlank()) add(appInfo.sourceDir)
                    appInfo.splitSourceDirs?.forEach { if (!it.isNullOrBlank()) add(it) }
                }
                val supportedAbis = Build.SUPPORTED_ABIS.toSet()
                for (path in apkPaths) {
                    runCatching {
                        ZipFile(path).use { zip ->
                            val entries = zip.entries()
                            while (entries.hasMoreElements()) {
                                val name = entries.nextElement().name
                                if (name.startsWith("lib/") && name.endsWith(".so")) {
                                    val parts = name.split('/')
                                    if (parts.size == 3) {
                                        val abi = parts[1]
                                        val soFile = parts[2]
                                        if (soFile == hostName || soFile == coreName) {
                                            foundInApk.add("$abi/$soFile")
                                            if (supportedAbis.isEmpty() || abi in supportedAbis) {
                                                if (soFile == hostName) hostPresent = true
                                                if (soFile == coreName) corePresent = true
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (hostPresent && corePresent) {
                NativeCoreStatus.Bundled(hostPresent = true, corePresent = true)
            } else {
                val missing = buildList {
                    if (!hostPresent) add(hostName)
                    if (!corePresent) add(coreName)
                }.joinToString(", ")
                val abiInfo = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"
                val extra = if (foundInApk.isNotEmpty()) {
                    " Found in APK: ${foundInApk.joinToString()} (device ABI: $abiInfo)."
                } else {
                    " No Play! .so entries found in this APK (device ABI: $abiInfo)."
                }
                NativeCoreStatus.Missing(
                    reason = "Missing native library ($missing).$extra Build via GitHub Actions 'Build Downhill Native Android APK' and install its arm64-v8a artifact."
                )
            }
        } catch (e: Exception) {
            NativeCoreStatus.Error(e.localizedMessage ?: "Failed to inspect native libraries.")
        }
    }

    /**
     * Active native probe — ONLY invoke on demand (e.g., when Play is pressed inside
     * GameplayActivity on a background thread, or when the user taps Test Core Load).
     */
    fun probeStatus(context: Context): NativeCoreStatus {
        if (!ensureHostLoaded()) {
            return NativeCoreStatus.Missing(
                reason = "This APK does not bundle the NDK-compiled Play! core yet. Push to GitHub to run the automated Android NDK + CMake workflow (-DBUILD_LIBRETRO_CORE=ON) and download the standalone APK artifact."
            )
        }
        val sysDir = File(context.filesDir, "play_system").apply { mkdirs() }.absolutePath
        val saveDir = File(context.filesDir, "play_saves").apply { mkdirs() }.absolutePath
        val ok = runCatching { nativeInit(sysDir, saveDir) }.getOrDefault(false)
        return if (ok) {
            NativeCoreStatus.Ready()
        } else {
            val nativeErr = runCatching { nativeGetLastError() }.getOrNull().orEmpty()
            NativeCoreStatus.Missing(
                reason = nativeErr.ifBlank {
                    "libplay_libretro.so could not be initialized. Rebuild via GitHub Actions NDK workflow."
                }
            )
        }
    }

    /**
     * Zero-copy SAF access: opens a read-only ParcelFileDescriptor and returns /proc/self/fd/<fd>
     * while holding the descriptor open for the lifetime of the gameplay session.
     */
    @Synchronized
    fun openZeroCopyIsoFd(context: Context, isoUri: Uri): Result<String> {
        closeIsoFd()
        return try {
            val pfd = context.contentResolver.openFileDescriptor(isoUri, "r")
                ?: return Result.failure(IllegalStateException("Unable to open read descriptor for ISO URI."))
            activeIsoPfd = pfd
            Result.success("/proc/self/fd/${pfd.fd}")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    @Synchronized
    fun closeIsoFd() {
        runCatching { activeIsoPfd?.close() }
        activeIsoPfd = null
    }

    fun initEngine(context: Context): Boolean {
        if (!ensureHostLoaded()) return false
        val sysDir = File(context.filesDir, "play_system").apply { mkdirs() }.absolutePath
        val saveDir = File(context.filesDir, "play_saves").apply { mkdirs() }.absolutePath
        return runCatching { nativeInit(sysDir, saveDir) }.getOrDefault(false)
    }

    @Synchronized
    fun attachSurface(surface: Surface) {
        pendingSurface = surface
        if (hostLoaded && surface.isValid) {
            runCatching { nativeAttachSurface(surface) }
        }
    }

    @Synchronized
    fun detachSurface() {
        pendingSurface = null
        if (hostLoaded) runCatching { nativeDetachSurface() }
    }

    fun startGameWithZeroCopyUri(context: Context, isoUri: Uri): Result<String> {
        if (!initEngine(context)) {
            val msg = runCatching { nativeGetLastError() }.getOrNull()
                ?.ifBlank { null }
                ?: loadError
                ?: "Play! native core is not available in this build."
            return Result.failure(IllegalStateException(msg))
        }
        val fdPath = openZeroCopyIsoFd(context, isoUri).getOrElse { return Result.failure(it) }
        val started = runCatching { nativeStartGame(fdPath) }.getOrDefault(false)
        return if (started) {
            Result.success(fdPath)
        } else {
            closeIsoFd()
            val msg = runCatching { nativeGetLastError() }.getOrNull().orEmpty()
            Result.failure(IllegalStateException(msg.ifBlank { "Play! core failed to boot ISO." }))
        }
    }

    fun setPaused(paused: Boolean) {
        if (hostLoaded) runCatching { nativeSetPaused(paused) }
    }

    fun resetGame() {
        if (hostLoaded) runCatching { nativeResetGame() }
    }

    fun stopGame() {
        if (hostLoaded) runCatching { nativeStopGame() }
        closeIsoFd()
    }

    fun setButtonState(retroButtonId: Int, pressed: Boolean) {
        if (hostLoaded) runCatching { nativeSetButtonState(retroButtonId, pressed) }
    }

    fun setAxisState(axisIndex: Int, value: Float) {
        if (hostLoaded) runCatching { nativeSetAxisState(axisIndex, value) }
    }

    fun frameCount(): Long = if (hostLoaded) runCatching { nativeGetFrameCount() }.getOrDefault(0L) else 0L

    fun lastError(): String = if (hostLoaded) runCatching { nativeGetLastError() }.getOrNull().orEmpty() else loadError.orEmpty()

    private external fun nativeInit(systemDir: String, saveDir: String): Boolean
    private external fun nativeAttachSurface(surface: Surface)
    private external fun nativeDetachSurface()
    private external fun nativeStartGame(isoPathOrFd: String): Boolean
    private external fun nativeSetPaused(paused: Boolean)
    private external fun nativeResetGame()
    private external fun nativeStopGame()
    private external fun nativeSetButtonState(retroButtonId: Int, pressed: Boolean)
    private external fun nativeSetAxisState(axisIndex: Int, value: Float)
    private external fun nativeGetFrameCount(): Long
    private external fun nativeGetLastError(): String
}
