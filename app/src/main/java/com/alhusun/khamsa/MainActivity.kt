package com.alhusun.khamsa

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableLongStateOf
import com.alhusun.khamsa.ui.AppRoot

class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_TASK_ID = "taskId"
        const val EXTRA_PROFILE_ID = "profileId"
        const val EXTRA_FORTRESS = "fortress"
    }

    /** Task to open when launched from a reminder notification. */
    private val openTask = mutableLongStateOf(0L)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        container.preloadQuran()
        handle(intent)
        setContent { AppRoot(container, openTask) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        val pid = intent?.getLongExtra(EXTRA_PROFILE_ID, 0L) ?: 0L
        if (pid != 0L && pid != container.prefs.activeProfile) container.prefs.activeProfile = pid
        val task = intent?.getLongExtra(EXTRA_TASK_ID, 0L) ?: 0L
        if (task != 0L) openTask.longValue = task
    }
}
