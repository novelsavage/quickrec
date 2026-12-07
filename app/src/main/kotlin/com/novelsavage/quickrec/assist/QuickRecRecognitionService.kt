package com.novelsavage.quickrec.assist

import android.content.Intent
import android.speech.RecognitionService
import android.speech.SpeechRecognizer

class QuickRecRecognitionService : RecognitionService() {
    override fun onStartListening(recognizerIntent: Intent?, listener: Callback?) {
        listener?.error(SpeechRecognizer.ERROR_CLIENT)
    }

    override fun onCancel(listener: Callback?) {
        // Minimal implementation so Android recognizes this package as a full digital assistant
    }

    override fun onStopListening(listener: Callback?) {
        listener?.error(SpeechRecognizer.ERROR_CLIENT)
    }
}
