package dev.lockemon.game

import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

internal data class EmulatorApp(val packageName: String, val label: String, val opensRom: Boolean)

/** Descubre destinos de Android y entrega únicamente la ROM elegida, con permiso temporal de lectura. */
internal class ExternalEmulators(private val context: Context) {
    private val packages = context.packageManager
    private val launchQuery get() = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    private val romTypes = listOf("application/x-gba-rom", "application/x-gba", "application/octet-stream")
    private val probeUri = Uri.parse("content://${context.packageName}.roms/roms/probe.gba")

    data class Target(val component: ComponentName, val romType: String? = null) {
        val opensRom: Boolean get() = romType != null
    }

    private fun types(document: Uri?): List<String> {
        if (document == null) return romTypes
        return listOfNotNull(
            runCatching { context.contentResolver.getType(document) }.getOrNull(),
            "application/octet-stream", "",
        ).distinct()
    }

    fun installed(document: Uri? = null): List<EmulatorApp> {
        val apps = linkedMapOf<String, EmulatorApp>()
        for (type in types(document)) {
            for (info in handlers(romQuery(document ?: probeUri, type), PackageManager.MATCH_DEFAULT_ONLY)) {
                val name = info.activityInfo.packageName
                if (name !in apps) apps[name] = EmulatorApp(name, info.appLabel(), opensRom = true)
            }
        }
        for (info in handlers(launchQuery)) {
            val name = info.activityInfo.packageName
            if (name !in apps) apps[name] = EmulatorApp(name, info.appLabel(), opensRom = false)
        }
        return apps.values.sortedBy { it.label.lowercase() }
    }

    fun target(packageName: String, document: Uri? = null): Target? {
        for (type in types(document)) {
            val query = romQuery(document ?: probeUri, type).setPackage(packageName)
            handlers(query, PackageManager.MATCH_DEFAULT_ONLY).firstOrNull()?.let {
                return Target(it.component(), type)
            }
        }
        return handlers(launchQuery.setPackage(packageName)).firstOrNull()?.let { Target(it.component()) }
    }

    fun documentIntent(target: Target, uri: Uri): Intent {
        require(uri.scheme == "content" && uri.authority != "${context.packageName}.roms")
        val type = target.romType ?: return intent(target)
        return romQuery(uri, type).apply {
            component = target.component
            clipData = ClipData.newRawUri("Documento", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun intent(target: Target, rom: File? = null): Intent {
        val type = target.romType
        val intent = if (type == null) {
            Intent.makeMainActivity(target.component)
        } else {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.roms", requireNotNull(rom))
            romQuery(uri, type).apply {
                component = target.component
                clipData = ClipData.newRawUri("ROM de GBA", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        return intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    @Suppress("DEPRECATION")
    private fun handlers(query: Intent, flags: Int = 0): List<ResolveInfo> =
        packages.queryIntentActivities(query, flags).filter {
            val activity = it.activityInfo
            activity.exported && activity.enabled && activity.packageName != context.packageName
        }

    private fun romQuery(uri: Uri, type: String) = Intent(Intent.ACTION_VIEW).setDataAndType(uri, type.ifEmpty { null })
    private fun ResolveInfo.component() = ComponentName(activityInfo.packageName, activityInfo.name)
    private fun ResolveInfo.appLabel() = activityInfo.applicationInfo.loadLabel(packages).toString()
}
