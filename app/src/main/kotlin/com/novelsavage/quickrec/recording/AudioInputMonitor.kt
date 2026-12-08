package com.novelsavage.quickrec.recording

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.novelsavage.quickrec.data.AudioInputOption
import com.novelsavage.quickrec.data.MicPreference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object AudioInputMonitor {

    private val defaultBuiltin = AudioInputOption(
        deviceId = 0,
        name = "本体マイク",
        preference = MicPreference.BUILTIN,
        deviceType = AudioDeviceInfo.TYPE_BUILTIN_MIC,
        isExternal = false,
    )

    private val _availableInputs = MutableStateFlow(listOf(defaultBuiltin))
    val availableInputs: StateFlow<List<AudioInputOption>> = _availableInputs.asStateFlow()

    private val lock = Any()

    @Volatile
    private var registered = false
    private var appContext: Context? = null
    private var callback: AudioDeviceCallback? = null

    fun start(context: Context) {
        val ctx = context.applicationContext
        synchronized(lock) {
            appContext = ctx
            refresh(ctx)
            if (registered) return
            val am = ctx.getSystemService(AudioManager::class.java) ?: return
            val cb = object : AudioDeviceCallback() {
                override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
                    appContext?.let { refresh(it) }
                }

                override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
                    appContext?.let { refresh(it) }
                }
            }
            callback = cb
            am.registerAudioDeviceCallback(cb, Handler(Looper.getMainLooper()))
            registered = true
        }
    }

    fun stop(context: Context) {
        synchronized(lock) {
            if (!registered) return
            val am = context.applicationContext.getSystemService(AudioManager::class.java)
            callback?.let { cb ->
                runCatching { am?.unregisterAudioDeviceCallback(cb) }
            }
            callback = null
            registered = false
        }
    }

    fun refresh(context: Context) {
        val am = context.applicationContext.getSystemService(AudioManager::class.java) ?: return
        val inputs = am.getDevices(AudioManager.GET_DEVICES_INPUTS)
        val builtList = mutableListOf<AudioInputOption>()
        var hasBuiltin = false

        for (device in inputs) {
            if (device.type == AudioDeviceInfo.TYPE_BUILTIN_MIC) {
                if (!hasBuiltin) {
                    hasBuiltin = true
                    builtList.add(
                        AudioInputOption(
                            deviceId = device.id,
                            name = "本体マイク",
                            preference = MicPreference.BUILTIN,
                            deviceType = device.type,
                            isExternal = false,
                        ),
                    )
                }
                continue
            }

            if (isBluetoothInputType(device.type)) {
                val product = safeProductName(device).ifEmpty { "Bluetooth マイク" }
                if (builtList.none { it.preference == MicPreference.BLUETOOTH && it.name == product }) {
                    builtList.add(
                        AudioInputOption(
                            deviceId = device.id,
                            name = product,
                            preference = MicPreference.BLUETOOTH,
                            deviceType = device.type,
                            isExternal = true,
                        ),
                    )
                }
                continue
            }

            if (isExternalWiredOrUsbType(device.type)) {
                val product = safeProductName(device).ifEmpty { "外部マイク" }
                if (builtList.none { it.preference == MicPreference.EXTERNAL && it.name == product }) {
                    builtList.add(
                        AudioInputOption(
                            deviceId = device.id,
                            name = product,
                            preference = MicPreference.EXTERNAL,
                            deviceType = device.type,
                            isExternal = true,
                        ),
                    )
                }
            }
        }

        if (!hasBuiltin) {
            builtList.add(0, defaultBuiltin)
        }
        _availableInputs.value = builtList
    }

    fun resolveDisplayOption(
        options: List<AudioInputOption>,
        preference: MicPreference,
    ): AudioInputOption {
        val list = if (options.isEmpty()) listOf(defaultBuiltin) else options
        val builtin = list.firstOrNull { it.preference == MicPreference.BUILTIN }
        val bluetooth = list.firstOrNull { it.preference == MicPreference.BLUETOOTH }
        val external = list.firstOrNull { it.preference == MicPreference.EXTERNAL }

        return when (preference) {
            MicPreference.AUTO -> external ?: bluetooth ?: builtin ?: list.first()
            MicPreference.BUILTIN -> builtin ?: list.first()
            MicPreference.BLUETOOTH -> bluetooth ?: builtin ?: list.first()
            MicPreference.EXTERNAL -> external ?: builtin ?: list.first()
        }
    }

    fun findAudioDeviceInfo(
        context: Context,
        preference: MicPreference,
    ): AudioDeviceInfo? {
        val am = context.applicationContext.getSystemService(AudioManager::class.java) ?: return null
        val devices = am.getDevices(AudioManager.GET_DEVICES_INPUTS)
        val builtin = devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_MIC }
        val bluetooth = devices.firstOrNull { isBluetoothInputType(it.type) }
        val external = devices.firstOrNull { isExternalWiredOrUsbType(it.type) }

        return when (preference) {
            MicPreference.AUTO -> external ?: bluetooth ?: builtin
            MicPreference.BUILTIN -> builtin
            MicPreference.BLUETOOTH -> bluetooth ?: builtin
            MicPreference.EXTERNAL -> external ?: builtin
        }
    }

    fun describeAudioDevice(device: AudioDeviceInfo?): Pair<String, Boolean> {
        if (device == null || device.type == AudioDeviceInfo.TYPE_BUILTIN_MIC) {
            return "本体マイク" to false
        }
        if (isBluetoothInputType(device.type)) {
            val name = safeProductName(device).ifEmpty { "Bluetooth マイク" }
            return name to true
        }
        if (isExternalWiredOrUsbType(device.type)) {
            val name = safeProductName(device).ifEmpty { "外部マイク" }
            return name to true
        }
        val fallback = safeProductName(device).ifEmpty { "本体マイク" }
        return fallback to false
    }

    fun isBluetoothInputType(type: Int): Boolean {
        if (type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO) return true
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            type == AudioDeviceInfo.TYPE_BLE_HEADSET
    }

    fun isExternalWiredOrUsbType(type: Int): Boolean {
        return type == AudioDeviceInfo.TYPE_USB_HEADSET ||
            type == AudioDeviceInfo.TYPE_USB_DEVICE ||
            type == AudioDeviceInfo.TYPE_WIRED_HEADSET
    }

    private fun safeProductName(device: AudioDeviceInfo): String {
        return runCatching { device.productName?.toString()?.trim().orEmpty() }
            .getOrDefault("")
    }
}
