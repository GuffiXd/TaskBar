package com.taskbar.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.taskbar.app.TaskBarApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }

        val app = context.applicationContext as? TaskBarApplication ?: return
        val pendingResult = goAsync()

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                app.taskRepository.rescheduleActiveRemindersAfterBoot()
            } finally {
                pendingResult.finish()
            }
        }
    }
}
