package org.fossify.calendar

import org.fossify.calendar.ompweb.OmpLocalCalendar
import org.fossify.commons.FossifyApp

class App : FossifyApp() {
    override fun onCreate() {
        super.onCreate()
        OmpLocalCalendar.ensureConfig(this)
    }
}
