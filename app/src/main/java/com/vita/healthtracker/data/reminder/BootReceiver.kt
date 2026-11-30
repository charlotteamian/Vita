package com.vita.healthtracker.data.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.vita.healthtracker.VitaApplication
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Rebuilds daily mood check-in alarms after device reboot (AlarmManager alarms do not survive reboot). */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        val container = (context.applicationContext as? VitaApplication)?.container
        if (container == null) {
            pending.finish()
            return
        }
        val exceptionHandler = CoroutineExceptionHandler { _, _ -> }
        CoroutineScope(SupervisorJob() + Dispatchers.Default + exceptionHandler).launch {
            try {
                runCatching {
                    container.reminderScheduler.reschedule()
                }.onFailure { error ->
                    if (error is CancellationException) throw error
                }
            } finally {
                pending.finish()
            }
        }
    }
}
