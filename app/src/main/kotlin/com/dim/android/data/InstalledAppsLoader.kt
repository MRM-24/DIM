package com.dim.android.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class InstalledAppItem(
  val packageName: String,
  val label: String,
  val isGame: Boolean,
)

object InstalledAppsLoader {
  private val knownGamePrefixes =
    listOf(
      "com.tencent.ig",
      "com.pubg.",
      "com.rekoo.pubgm",
      "com.vng.pubgmobile",
      "com.dts.freefire",
      "com.activision.callofduty",
      "com.garena.game",
      "com.mobile.legends",
      "com.mihoyo.",
      "com.hoyoverse.",
      "com.roblox.",
      "com.supercell.",
      "com.riotgames.",
      "com.epicgames.",
    )

  fun looksLikeGame(packageName: String, appInfo: ApplicationInfo?): Boolean {
    if (appInfo != null) {
      if (appInfo.category == ApplicationInfo.CATEGORY_GAME) return true
    }
    @Suppress("DEPRECATION")
    if (appInfo != null && (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0) {
      return true
    }
    val lower = packageName.lowercase()
    return knownGamePrefixes.any { lower.startsWith(it) }
  }

  suspend fun loadLaunchableApps(context: Context): List<InstalledAppItem> =
    withContext(Dispatchers.IO) {
      val pm = context.packageManager
      val selfPkg = context.packageName
      val mainIntent =
        Intent(Intent.ACTION_MAIN).apply {
          addCategory(Intent.CATEGORY_LAUNCHER)
        }
      val resolved =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
          @Suppress("DEPRECATION")
          pm.queryIntentActivities(mainIntent, 0)
        }

      val byPkg = LinkedHashMap<String, InstalledAppItem>()
      for (ri in resolved) {
        val ai = ri.activityInfo?.applicationInfo ?: continue
        val pkg = ai.packageName ?: continue
        if (pkg == selfPkg || byPkg.containsKey(pkg)) continue
        val label = ri.loadLabel(pm).toString().trim().ifEmpty { pkg }
        byPkg[pkg] =
          InstalledAppItem(
            packageName = pkg,
            label = label,
            isGame = looksLikeGame(pkg, ai),
          )
      }

      byPkg.values.sortedWith(compareByDescending<InstalledAppItem> { it.isGame }.thenBy { it.label.lowercase() })
    }
}
