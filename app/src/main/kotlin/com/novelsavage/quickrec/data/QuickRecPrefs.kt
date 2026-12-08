package com.novelsavage.quickrec.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object QuickRecPrefs {
    private const val PREFS_NAME = "quickrec_prefs"
    private const val KEY_POST_ACTION = "post_action"
    private const val KEY_MIC_PREFERENCE = "mic_preference"
    private const val KEY_STT_ENGINE = "stt_engine"
    private const val KEY_AUTO_COPY_TRANSCRIPT = "auto_copy_transcript"
    private const val KEY_WEBHOOK_URL = "webhook_url"
    private const val KEY_WEBHOOK_AUTH_TOKEN = "webhook_auth_token"
    private const val KEY_WEBHOOK_FIELD_NAME = "webhook_field_name"
    private const val KEY_HAS_BINDING = "has_key_binding"
    private const val KEY_BINDING_KEYCODE = "binding_keycode"
    private const val KEY_BINDING_SCANCODE = "binding_scancode"
    private const val KEY_BINDING_LABEL = "binding_label"

    private val _settings = MutableStateFlow(QuickRecSettings())
    val settings: StateFlow<QuickRecSettings> = _settings.asStateFlow()

    @Volatile
    private var initialized = false

    private fun prefs(context: Context): SharedPreferences {
        return context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun ensureLoaded(context: Context): QuickRecSettings {
        if (!initialized) {
            synchronized(this) {
                if (!initialized) {
                    _settings.value = readFromPrefs(prefs(context))
                    initialized = true
                }
            }
        }
        return _settings.value
    }

    fun getSettings(context: Context): QuickRecSettings {
        return ensureLoaded(context)
    }

    fun getKeyBinding(context: Context): KeyBinding? {
        return ensureLoaded(context).keyBinding
    }

    fun savePostAction(context: Context, action: PostRecordAction) {
        ensureLoaded(context)
        prefs(context).edit().putString(KEY_POST_ACTION, action.id).apply()
        _settings.value = _settings.value.copy(postAction = action)
    }

    fun saveMicPreference(context: Context, pref: MicPreference) {
        ensureLoaded(context)
        prefs(context).edit().putString(KEY_MIC_PREFERENCE, pref.id).apply()
        _settings.value = _settings.value.copy(micPreference = pref)
    }

    fun saveSttEngine(context: Context, engine: SttEngine) {
        ensureLoaded(context)
        prefs(context).edit().putString(KEY_STT_ENGINE, engine.id).apply()
        _settings.value = _settings.value.copy(sttEngine = engine)
    }

    fun saveAutoCopyTranscript(context: Context, enabled: Boolean) {
        ensureLoaded(context)
        prefs(context).edit().putBoolean(KEY_AUTO_COPY_TRANSCRIPT, enabled).apply()
        _settings.value = _settings.value.copy(autoCopyTranscript = enabled)
    }

    fun saveWebhookConfig(
        context: Context,
        url: String,
        authToken: String,
        fieldName: String = "file",
    ) {
        ensureLoaded(context)
        val cleanUrl = url.trim()
        val cleanToken = authToken.trim()
        val cleanField = fieldName.trim().ifEmpty { "file" }
        prefs(context).edit()
            .putString(KEY_WEBHOOK_URL, cleanUrl)
            .putString(KEY_WEBHOOK_AUTH_TOKEN, cleanToken)
            .putString(KEY_WEBHOOK_FIELD_NAME, cleanField)
            .apply()
        _settings.value = _settings.value.copy(
            webhookUrl = cleanUrl,
            webhookAuthToken = cleanToken,
            webhookFieldName = cleanField,
        )
    }

    fun saveKeyBinding(context: Context, binding: KeyBinding) {
        ensureLoaded(context)
        prefs(context).edit()
            .putBoolean(KEY_HAS_BINDING, true)
            .putInt(KEY_BINDING_KEYCODE, binding.keyCode)
            .putInt(KEY_BINDING_SCANCODE, binding.scanCode)
            .putString(KEY_BINDING_LABEL, binding.label)
            .apply()
        _settings.value = _settings.value.copy(keyBinding = binding)
    }

    fun clearKeyBinding(context: Context) {
        ensureLoaded(context)
        prefs(context).edit()
            .putBoolean(KEY_HAS_BINDING, false)
            .remove(KEY_BINDING_KEYCODE)
            .remove(KEY_BINDING_SCANCODE)
            .remove(KEY_BINDING_LABEL)
            .apply()
        _settings.value = _settings.value.copy(keyBinding = null)
    }

    private fun readFromPrefs(sp: SharedPreferences): QuickRecSettings {
        val postAction = PostRecordAction.fromId(sp.getString(KEY_POST_ACTION, null))
        val micPref = MicPreference.fromId(sp.getString(KEY_MIC_PREFERENCE, null))
        val sttEngine = SttEngine.fromId(sp.getString(KEY_STT_ENGINE, null))
        val autoCopy = sp.getBoolean(KEY_AUTO_COPY_TRANSCRIPT, true)
        val url = sp.getString(KEY_WEBHOOK_URL, "") ?: ""
        val token = sp.getString(KEY_WEBHOOK_AUTH_TOKEN, "") ?: ""
        val fieldName = (sp.getString(KEY_WEBHOOK_FIELD_NAME, "file") ?: "file").ifEmpty { "file" }
        val hasBinding = sp.getBoolean(KEY_HAS_BINDING, false)
        val binding = if (hasBinding) {
            KeyBinding(
                keyCode = sp.getInt(KEY_BINDING_KEYCODE, 0),
                scanCode = sp.getInt(KEY_BINDING_SCANCODE, 0),
                label = sp.getString(KEY_BINDING_LABEL, "登録済み物理キー") ?: "登録済み物理キー",
            )
        } else {
            null
        }
        return QuickRecSettings(
            postAction = postAction,
            micPreference = micPref,
            sttEngine = sttEngine,
            autoCopyTranscript = autoCopy,
            webhookUrl = url,
            webhookAuthToken = token,
            webhookFieldName = fieldName,
            keyBinding = binding,
        )
    }
}
