package com.steimerbyte.ompcalendar

import android.app.Application
import android.content.Context
import com.steimerbyte.ompcalendar.ompweb.OmpLocalCalendar

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        migrateBrandColors()
        OmpLocalCalendar.ensureConfig(this)
    }

    private fun migrateBrandColors() {
        val prefs = getSharedPreferences("Prefs", Context.MODE_PRIVATE)
        if (prefs.getBoolean("omp_brand_migration_done", false)) {
            return
        }
        prefs.edit()
            .remove("primary_color_2")
            .remove("accent_color")
            .remove("app_icon_color")
            .putBoolean("omp_brand_migration_done", true)
            .apply()
    }
}
