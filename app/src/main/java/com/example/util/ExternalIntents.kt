package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

object ExternalIntents {
    private val EZYGO_PACKAGES = listOf("app.ezygo.app", "com.ezygo.app")
    private const val EZYGO_WEB_URL = "https://app.ezygo.app"

    fun openUrl(context: Context, rawUrl: String) {
        val url = rawUrl.trim()
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            Toast.makeText(context, "Invalid link URL", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "No browser available to open link", Toast.LENGTH_SHORT).show()
        }
    }

    fun openEzyGoApp(context: Context): Boolean {
        val pm = context.packageManager
        for (pkg in EZYGO_PACKAGES) {
            val launchIntent = pm.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                return true
            }
        }
        openUrl(context, EZYGO_WEB_URL)
        return false
    }
}
