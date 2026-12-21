package com.example.sonicdialer.telecom

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings

data class InstalledAppInfo(
  val packageName: String,
  val label: String,
  val icon: Drawable? = null
)

/**
 * Low-RAM, zero-polling foreground app resolver.
 * Queries Android's UsageStatsManager strictly on-demand when an incoming cellular call arrives.
 */
object ForegroundAppDetector {
  private const val RECENT_EVENTS_WINDOW_MS = 120_000L
  private const val FALLBACK_USAGE_WINDOW_MS = 24L * 60L * 60L * 1000L

  fun hasUsageAccessPermission(context: Context): Boolean {
    return runCatching {
      val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
      val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        appOps.unsafeCheckOpNoThrow(
          AppOpsManager.OPSTR_GET_USAGE_STATS,
          Process.myUid(),
          context.packageName
        )
      } else {
        @Suppress("DEPRECATION")
        appOps.checkOpNoThrow(
          AppOpsManager.OPSTR_GET_USAGE_STATS,
          Process.myUid(),
          context.packageName
        )
      }
      mode == AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)
  }

  fun openUsageAccessSettings(context: Context): Boolean {
    val pkgIntent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
      data = Uri.parse("package:${context.packageName}")
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val genericIntent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return runCatching {
      context.startActivity(pkgIntent)
      true
    }.getOrElse {
      runCatching {
        context.startActivity(genericIntent)
        true
      }.getOrDefault(false)
    }
  }

  /**
   * Detects the current foreground app package on-demand without running any background service.
   * Returns null gracefully when Usage Access is not granted or unavailable.
   */
  fun detectForegroundPackage(context: Context, nowMillis: Long = System.currentTimeMillis()): String? {
    if (!hasUsageAccessPermission(context)) return null
    val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null

    // 1. Fast path: inspect recent ACTIVITY_RESUMED / MOVE_TO_FOREGROUND events
    val fromEvents = runCatching {
      val events = usm.queryEvents((nowMillis - RECENT_EVENTS_WINDOW_MS).coerceAtLeast(0L), nowMillis)
      val event = UsageEvents.Event()
      var latestPkg: String? = null
      var latestTs = -1L
      while (events.hasNextEvent()) {
        events.getNextEvent(event)
        val isForegroundEvent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
        } else {
          @Suppress("DEPRECATION")
          event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
        }
        val pkg = event.packageName
        if (isForegroundEvent && !pkg.isNullOrBlank() && pkg != "android" && pkg != "com.android.systemui") {
          if (event.timeStamp >= latestTs) {
            latestTs = event.timeStamp
            latestPkg = pkg
          }
        }
      }
      latestPkg
    }.getOrNull()

    if (!fromEvents.isNullOrBlank()) return fromEvents

    // 2. Fallback for long gaming/video sessions (e.g. Free Fire open >2 min with no new resume event)
    return runCatching {
      val stats = usm.queryUsageStats(
        UsageStatsManager.INTERVAL_DAILY,
        (nowMillis - FALLBACK_USAGE_WINDOW_MS).coerceAtLeast(0L),
        nowMillis
      )
      stats
        .filter { !it.packageName.isNullOrBlank() && it.packageName != "android" && it.packageName != "com.android.systemui" }
        .maxByOrNull { it.lastTimeUsed }
        ?.packageName
    }.getOrNull()
  }

  /**
   * Lists user-launchable installed apps using Play-compliant ACTION_MAIN/CATEGORY_LAUNCHER queries
   * (no QUERY_ALL_PACKAGES permission required).
   */
  fun loadLaunchableApps(context: Context): List<InstalledAppInfo> {
    val pm = context.packageManager
    val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val resolved = runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
      } else {
        @Suppress("DEPRECATION")
        pm.queryIntentActivities(launcherIntent, 0)
      }
    }.getOrDefault(emptyList())

    val selfPkg = context.packageName
    return resolved
      .mapNotNull { info ->
        val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
        if (pkg == selfPkg) return@mapNotNull null
        val label = runCatching { info.loadLabel(pm).toString() }.getOrDefault(pkg).ifBlank { pkg }
        val icon = runCatching { info.loadIcon(pm) }.getOrNull()
        InstalledAppInfo(packageName = pkg, label = label, icon = icon)
      }
      .distinctBy { it.packageName }
      .sortedBy { it.label.lowercase() }
  }
}
