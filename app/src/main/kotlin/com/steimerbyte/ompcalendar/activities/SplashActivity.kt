package com.steimerbyte.ompcalendar.activities

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.steimerbyte.ompcalendar.extensions.getNewEventTimestampFromCode
import com.steimerbyte.ompcalendar.helpers.*
import com.steimerbyte.ompcalendar.ompweb.OmpSession
import org.fossify.commons.extensions.syncGlobalConfig
import org.joda.time.DateTime

class SplashActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        syncGlobalConfig { initActivity() }
    }

    private fun initActivity() {
        val configured = OmpSession.isConfigured(this)
        val mainTarget = if (configured) MainActivity::class.java else LoginActivity::class.java
        when {
            intent.extras?.containsKey(DAY_CODE) == true -> Intent(this, mainTarget).apply {
                putExtra(DAY_CODE, intent.getStringExtra(DAY_CODE))
                putExtra(VIEW_TO_OPEN, intent.getIntExtra(VIEW_TO_OPEN, LAST_VIEW))
                startActivity(this)
            }

            intent.extras?.containsKey(EVENT_ID) == true -> Intent(this, mainTarget).apply {
                putExtra(EVENT_ID, intent.getLongExtra(EVENT_ID, 0L))
                putExtra(EVENT_OCCURRENCE_TS, intent.getLongExtra(EVENT_OCCURRENCE_TS, 0L))
                putExtra(IS_TASK, intent.getBooleanExtra(IS_TASK, false))
                startActivity(this)
            }

            intent.action == SHORTCUT_NEW_EVENT && configured -> {
                val dayCode = Formatter.getDayCodeFromDateTime(DateTime())
                Intent(this, EventActivity::class.java).apply {
                    putExtra(NEW_EVENT_START_TS, getNewEventTimestampFromCode(dayCode))
                    startActivity(this)
                }
            }

            else -> startActivity(Intent(this, mainTarget))
        }
        finish()
    }
}
