package com.bal1st1k.geminiwidget.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import com.bal1st1k.geminiwidget.R
import java.util.Locale

/**
 * Shared helper for launching standard Android [RecognizerIntent.ACTION_RECOGNIZE_SPEECH].
 */
object VoiceInputHelper {
    const val REQUEST_CODE_VOICE = 2001

    fun launchSpeechRecognizer(activity: Activity, prompt: String? = null): Boolean {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            if (!prompt.isNullOrBlank()) {
                putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
            }
        }
        return try {
            @Suppress("DEPRECATION")
            activity.startActivityForResult(intent, REQUEST_CODE_VOICE)
            true
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(activity, R.string.voice_not_available, Toast.LENGTH_SHORT).show()
            false
        }
    }

    fun extractRecognizedText(resultCode: Int, data: Intent?): String? {
        if (resultCode != Activity.RESULT_OK || data == null) return null
        val results = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        return results?.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() }
    }
}
