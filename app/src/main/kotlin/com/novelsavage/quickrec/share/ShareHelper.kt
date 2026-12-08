package com.novelsavage.quickrec.share

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.FileProvider
import com.novelsavage.quickrec.data.SharePayloadMode
import java.io.File

data class AiTargetApp(
    val id: String,
    val label: String,
    val packageName: String?,
)

object ShareHelper {

    private val candidateApps = listOf(
        AiTargetApp(id = "gemini", label = "Gemini", packageName = "com.google.android.apps.bard"),
        AiTargetApp(id = "chatgpt", label = "ChatGPT", packageName = "com.openai.chatgpt"),
        AiTargetApp(id = "claude", label = "Claude", packageName = "com.anthropic.claude"),
        AiTargetApp(
            id = "notebooklm",
            label = "NotebookLM",
            packageName = "com.google.android.apps.labs.language.tailwind",
        ),
        AiTargetApp(id = "slack", label = "Slack", packageName = "com.Slack"),
        AiTargetApp(id = "obsidian", label = "Obsidian", packageName = "md.obsidian"),
        AiTargetApp(id = "keep", label = "Keep", packageName = "com.google.android.keep"),
        AiTargetApp(id = "discord", label = "Discord", packageName = "com.discord"),
    )

    fun getInstalledTargets(context: Context): List<AiTargetApp> {
        val pm = context.packageManager
        return candidateApps.filter { app ->
            val pkg = app.packageName ?: return@filter false
            isPackageInstalled(pm, pkg)
        }
    }

    fun sendToTarget(
        context: Context,
        file: File,
        transcript: String?,
        mode: SharePayloadMode,
        packageName: String?,
    ): Boolean {
        val cleanText = transcript?.trim().orEmpty()
        val effectiveMode = if (mode != SharePayloadMode.AUDIO && cleanText.isEmpty()) {
            SharePayloadMode.AUDIO
        } else {
            mode
        }

        val intent = when (effectiveMode) {
            SharePayloadMode.TEXT -> {
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, cleanText)
                }
            }

            SharePayloadMode.AUDIO,
            SharePayloadMode.BOTH -> {
                if (!file.exists() || file.length() == 0L) return false
                val uri = runCatching {
                    FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        file,
                    )
                }.getOrNull() ?: return false

                Intent(Intent.ACTION_SEND).apply {
                    type = "audio/mp4"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, file.nameWithoutExtension)
                    if (effectiveMode == SharePayloadMode.BOTH && cleanText.isNotEmpty()) {
                        putExtra(Intent.EXTRA_TEXT, cleanText)
                    }
                    clipData = ClipData.newRawUri(file.name, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
        }

        if (packageName != null) {
            val direct = Intent(intent).apply {
                setPackage(packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val directLaunched = runCatching {
                context.startActivity(direct)
                true
            }.getOrDefault(false)
            if (directLaunched) return true
        }

        val chooser = Intent.createChooser(intent, "渡す先を選択").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return runCatching {
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    fun shareAudio(context: Context, file: File): Boolean {
        return sendToTarget(
            context = context,
            file = file,
            transcript = null,
            mode = SharePayloadMode.AUDIO,
            packageName = null,
        )
    }

    fun copyTextToClipboard(context: Context, label: String, text: String) {
        val cm = context.getSystemService(ClipboardManager::class.java) ?: return
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    private fun isPackageInstalled(pm: PackageManager, packageName: String): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, 0)
            }
            true
        }.getOrDefault(false)
    }
}
