package com.adshield.mini

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings

/** Watches the Private DNS settings. Register only while a UI is visible; unregister after. */
class DnsSettingsObserver(context: Context, private val onChanged: () -> Unit) {

    private val resolver = context.applicationContext.contentResolver
    private var registered = false

    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = onChanged()
    }

    fun start() {
        if (registered) return
        resolver.registerContentObserver(Settings.Global.getUriFor(DnsSettingKeys.MODE), false, observer)
        resolver.registerContentObserver(Settings.Global.getUriFor(DnsSettingKeys.SPECIFIER), false, observer)
        registered = true
    }

    fun stop() {
        if (!registered) return
        resolver.unregisterContentObserver(observer)
        registered = false
    }
}
