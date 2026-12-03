package com.example.recur

import android.app.Application
import com.example.recur.notify.ReminderWorker

class RecurApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ReminderWorker.createChannel(this)
        ReminderWorker.scheduleDaily(this)
    }
}
