package com.novelsavage.quickrec.assist

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService

class QuickRecVoiceInteractionSessionService : VoiceInteractionSessionService() {
    override fun onNewSession(args: Bundle?): VoiceInteractionSession {
        return QuickRecVoiceInteractionSession(this)
    }
}

private class QuickRecVoiceInteractionSession(
    context: Context,
) : VoiceInteractionSession(context) {

    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        val intent = Intent(context, AssistRecordActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP,
            )
            putExtra(AssistRecordActivity.EXTRA_AUTO_START, true)
            putExtra(AssistRecordActivity.EXTRA_TRIGGER_SOURCE, "assist")
        }
        try {
            startAssistantActivity(intent)
        } catch (_: Throwable) {
            runCatching { context.startActivity(intent) }
        }
        hide()
    }
}
