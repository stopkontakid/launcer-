package com.example.integration.emulator

import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.example.data.local.DDDatabase
import com.example.data.model.EmulatorLaunchMode

data class EmulatorStatusSnapshot(
    val emulatorId: String,
    val displayName: String,
    val packageName: String,
    val isInstalled: Boolean,
    val launchMode: EmulatorLaunchMode,
    val supportsDirectIsoBoot: Boolean,
    val supportsExternalSettingsApi: Boolean = false,
    val supportsDirectSaveAccess: Boolean = false,
    val statusDetail: String
)

sealed interface LaunchResult {
    data class Launched(val mode: EmulatorLaunchMode, val message: String) : LaunchResult
    data class RequiresManualHandoff(val reason: String, val steps: List<String>) : LaunchResult
    data class Failed(val reason: String) : LaunchResult
}

interface EmulatorAdapter {
    val emulatorId: String
    val displayName: String
    val packageName: String
    val launchMode: EmulatorLaunchMode
    fun inspectStatus(context: Context): EmulatorStatusSnapshot
    fun launchIso(context: Context, isoUriString: String): LaunchResult
    fun openEmulatorApp(context: Context): LaunchResult
}

/**
 * Documented NetherSX2 / AetherSX2 launch adapter.
 * Uses the widely documented package ID (`xyz.aethersx2.android`), EmulationActivity,
 * ACTION_MAIN, and `bootPath` extra with URI read permission grant.
 */
class AetherNetherSx2Adapter : EmulatorAdapter {
    override val emulatorId: String = DDDatabase.ID_NETHER_AETHER
    override val displayName: String = "NetherSX2 / AetherSX2"
    override val packageName: String = "xyz.aethersx2.android"
    private val activityName: String = "xyz.aethersx2.android.EmulationActivity"
    override val launchMode: EmulatorLaunchMode = EmulatorLaunchMode.DIRECT_INTENT

    override fun inspectStatus(context: Context): EmulatorStatusSnapshot {
        val installed = isPackageInstalled(context, packageName)
        return EmulatorStatusSnapshot(
            emulatorId = emulatorId,
            displayName = displayName,
            packageName = packageName,
            isInstalled = installed,
            launchMode = launchMode,
            supportsDirectIsoBoot = installed,
            supportsExternalSettingsApi = false,
            supportsDirectSaveAccess = false,
            statusDetail = if (installed) {
                "Installed • Ready for direct bootPath intent handoff"
            } else {
                "Not installed • Install NetherSX2 or AetherSX2, or use Manual Handoff"
            }
        )
    }

    override fun launchIso(context: Context, isoUriString: String): LaunchResult {
        if (!isPackageInstalled(context, packageName)) {
            return LaunchResult.Failed(
                "NetherSX2 / AetherSX2 ($packageName) is not installed on this device."
            )
        }
        return try {
            val uri = Uri.parse(isoUriString)
            val intent = Intent(Intent.ACTION_MAIN).apply {
                component = ComponentName(packageName, activityName)
                putExtra("bootPath", isoUriString)
                clipData = ClipData.newRawUri("Downhill Domination ISO", uri)
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TASK or
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            // Grant URI read permission explicitly to the emulator package
            runCatching {
                context.grantUriPermission(packageName, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
            LaunchResult.Launched(
                mode = EmulatorLaunchMode.DIRECT_INTENT,
                message = "Launched via documented EmulationActivity bootPath intent."
            )
        } catch (e: Exception) {
            LaunchResult.RequiresManualHandoff(
                reason = "Direct boot failed (${e.localizedMessage ?: "activity unavailable"}).",
                steps = listOf(
                    "Open NetherSX2 / AetherSX2 directly.",
                    "Confirm your games folder points to the directory containing your Downhill Domination .iso.",
                    "Launch Downhill Domination from inside the emulator library."
                )
            )
        }
    }

    override fun openEmulatorApp(context: Context): LaunchResult {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return LaunchResult.Failed(
                "NetherSX2 / AetherSX2 ($packageName) is not installed on this device."
            )
        return try {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
            LaunchResult.Launched(
                mode = EmulatorLaunchMode.MANUAL_HANDOFF,
                message = "Opened NetherSX2 / AetherSX2."
            )
        } catch (e: Exception) {
            LaunchResult.Failed("Failed to open emulator: ${e.localizedMessage ?: "Unknown error"}")
        }
    }
}

/**
 * Honest generic manual handoff adapter for any other installed PS2 emulator
 * that does not expose a documented external direct-boot API.
 */
class GenericManualHandoffAdapter : EmulatorAdapter {
    override val emulatorId: String = DDDatabase.ID_MANUAL_HANDOFF
    override val displayName: String = "Generic Manual Handoff"
    override val packageName: String = ""
    override val launchMode: EmulatorLaunchMode = EmulatorLaunchMode.MANUAL_HANDOFF

    override fun inspectStatus(context: Context): EmulatorStatusSnapshot {
        return EmulatorStatusSnapshot(
            emulatorId = emulatorId,
            displayName = displayName,
            packageName = "Manual Workflow",
            isInstalled = true,
            launchMode = launchMode,
            supportsDirectIsoBoot = false,
            supportsExternalSettingsApi = false,
            supportsDirectSaveAccess = false,
            statusDetail = "Always available • Guides manual launch without inventing intents"
        )
    }

    override fun launchIso(context: Context, isoUriString: String): LaunchResult {
        return LaunchResult.RequiresManualHandoff(
            reason = "Manual Handoff mode is active because this emulator profile does not declare a documented direct-boot intent.",
            steps = listOf(
                "Copy or note your linked ISO location in DD Launcher.",
                "Open your installed PS2 emulator manually.",
                "Select your Downhill Domination .iso from the emulator's own library."
            )
        )
    }

    override fun openEmulatorApp(context: Context): LaunchResult {
        return LaunchResult.RequiresManualHandoff(
            reason = "No specific package is bound to Generic Manual Handoff.",
            steps = listOf(
                "Switch to your installed PS2 emulator from Android's app drawer.",
                "Or select NetherSX2 / AetherSX2 in Emulator Center if installed."
            )
        )
    }
}

object EmulatorRegistry {
    private val adapters: Map<String, EmulatorAdapter> = listOf(
        AetherNetherSx2Adapter(),
        GenericManualHandoffAdapter()
    ).associateBy { it.emulatorId }

    fun getAdapter(emulatorId: String): EmulatorAdapter =
        adapters[emulatorId] ?: GenericManualHandoffAdapter()

    fun getAllAdapters(): List<EmulatorAdapter> = adapters.values.toList()
}

private fun isPackageInstalled(context: Context, packageName: String): Boolean {
    if (packageName.isBlank()) return false
    return runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                packageName,
                PackageManager.PackageInfoFlags.of(0L)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(packageName, 0)
        }
        true
    }.getOrDefault(false)
}
