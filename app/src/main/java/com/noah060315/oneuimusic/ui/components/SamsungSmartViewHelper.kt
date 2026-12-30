package com.noah060315.oneuimusic.ui.components

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings

/**
 * Safely opens Samsung Smart View / screen mirroring, falling back gracefully through
 * Samsung Media Output, standard Android Cast settings, and SmartThings.
 */
object SamsungSmartViewHelper {
    private val smartMirroringComponents = listOf(
        ComponentName("com.samsung.android.smartmirroring", "com.samsung.android.smartmirroring.CastingDialog"),
        ComponentName("com.samsung.android.smartmirroring", "com.samsung.android.smartmirroring.SmartViewActivity"),
        ComponentName("com.samsung.android.smartmirroring", "com.samsung.android.smartmirroring.MainActivity"),
    )

    private val quickBoardPackages = listOf(
        "com.samsung.android.smartmirroring",
        "com.samsung.android.mdx.quickboard",
    )

    fun openSmartView(context: Context): Boolean {
        val pm = context.packageManager

        // 1. Direct Samsung Smart View / Smart Mirroring activities
        for (component in smartMirroringComponents) {
            val intent = Intent().apply {
                this.component = component
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { intent.resolveActivity(pm) != null }.getOrDefault(false)) {
                if (runCatching { context.startActivity(intent) }.isSuccess) return true
            }
        }

        // 2. Launch intents for Smart Mirroring or Samsung Media Output
        for (pkg in quickBoardPackages) {
            val launch = runCatching { pm.getLaunchIntentForPackage(pkg) }.getOrNull() ?: continue
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(launch) }.isSuccess) return true
        }

        // 3. Standard Android Cast Settings (launches Smart View / Wireless Display on Galaxy phones)
        val castIntent = Intent(Settings.ACTION_CAST_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { castIntent.resolveActivity(pm) != null }.getOrDefault(false)) {
            if (runCatching { context.startActivity(castIntent) }.isSuccess) return true
        }

        // 4. SmartThings fallback
        val smartThings = runCatching {
            pm.getLaunchIntentForPackage("com.samsung.android.oneconnect")
        }.getOrNull()
        if (smartThings != null) {
            smartThings.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(smartThings) }.isSuccess) return true
        }

        return false
    }
}
