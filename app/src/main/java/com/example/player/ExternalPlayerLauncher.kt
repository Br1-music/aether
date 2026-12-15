package com.example.player

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.domain.model.ExternalPlayerOption

object ExternalPlayerLauncher {

    fun launchSystemChooser(
        context: Context,
        streamUrl: String,
        title: String,
        userAgent: String = ""
    ): Boolean {
        val baseIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse(streamUrl), "video/*")
            putExtra("title", title)
            if (userAgent.isNotBlank()) {
                putExtra("headers", arrayOf("User-Agent", userAgent))
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            val chooser = Intent.createChooser(baseIntent, "Apri con player esterno").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    fun launch(
        context: Context,
        streamUrl: String,
        title: String,
        option: ExternalPlayerOption,
        userAgent: String = ""
    ): Boolean {
        val pkg = option.packageName
        if (!pkg.isNullOrBlank()) {
            val targeted = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(Uri.parse(streamUrl), "video/*")
                putExtra("title", title)
                if (userAgent.isNotBlank()) {
                    putExtra("headers", arrayOf("User-Agent", userAgent))
                }
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                setPackage(pkg)
            }
            if (runCatching { targeted.resolveActivity(context.packageManager) != null }.getOrDefault(false)) {
                if (runCatching { context.startActivity(targeted); true }.getOrDefault(false)) {
                    return true
                }
            }
        }
        return launchSystemChooser(context, streamUrl, title, userAgent)
    }
}
