package com.salatiplus.app.alarms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.time.LocalDate

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            AlarmScheduler.createChannel(context)
            val prefs = context.getSharedPreferences("salati_settings", Context.MODE_PRIVATE)
            val lat = prefs.getFloat("latitude", 30.0444f).toDouble()
            val lon = prefs.getFloat("longitude", 31.2357f).toDouble()
            AlarmScheduler.scheduleDay(context, LocalDate.now(), lat, lon, prefs.getBoolean("pre_alert", true))
            AlarmScheduler.scheduleDay(context, LocalDate.now().plusDays(1), lat, lon, prefs.getBoolean("pre_alert", true))
        }
    }
}
