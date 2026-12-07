package com.akapower.monitor.data

import android.Manifest
import android.app.AppOpsManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings

/** Checks and requests the "Usage access" special permission. */
object UsageAccess {

    fun isGranted(context: Context): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName,
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName,
            )
        }
        return if (mode == AppOpsManager.MODE_DEFAULT) {
            context.checkCallingOrSelfPermission(Manifest.permission.PACKAGE_USAGE_STATS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            mode == AppOpsManager.MODE_ALLOWED
        }
    }

    enum class Opened { APP_PAGE, LIST, GENERAL_SETTINGS, NOTHING }

    /**
     * Opens the most specific Usage Access screen this phone supports. Some builds
     * (including some OEM skins) ignore or reject the per-app page, so we fall back
     * to the list, then to the Settings home screen.
     */
    fun openSettings(context: Context): Opened {
        val flags = if (context is android.app.Activity) 0 else Intent.FLAG_ACTIVITY_NEW_TASK
        val attempts = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(
                    Opened.APP_PAGE to Intent(
                        Settings.ACTION_USAGE_ACCESS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null),
                    ),
                )
            }
            add(Opened.LIST to Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            add(Opened.GENERAL_SETTINGS to Intent(Settings.ACTION_SETTINGS))
        }
        for ((kind, intent) in attempts) {
            try {
                context.startActivity(intent.addFlags(flags))
                return kind
            } catch (_: ActivityNotFoundException) {
            } catch (_: SecurityException) {
            }
        }
        return Opened.NOTHING
    }
}
