package com.example.recur

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import com.example.recur.data.AppData
import com.example.recur.data.CreditPool
import com.example.recur.data.Settings
import com.example.recur.data.Store
import com.example.recur.data.Subscription
import com.example.recur.notify.ReminderWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class StoreAndReminderTest {
    private val ctx: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @get:Rule val notifications: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)

    @Test fun storeSurvivesReloadAndKeepsCorruptFiles(): Unit = runBlocking {
        val file = File(ctx.cacheDir, "store_${System.nanoTime()}.json")
        val scope = CoroutineScope(SupervisorJob())
        val a = Store(file, scope)
        a.loaded.first { it }
        a.update { it.copy(subscriptions = listOf(Subscription(1, "Claude Pro", 20.0, startEpochDay = 20_000))) }
        a.update { it.copy(pools = listOf(CreditPool(2, "API", "USD", 50.0, 10.0))) }
        a.flush()

        val b = Store(file, scope)
        b.loaded.first { it }
        assertEquals(a.data.value, b.data.value)

        file.writeText("{ not json")
        val c = Store(file, scope)
        c.loaded.first { it }
        assertTrue(c.data.value.subscriptions.isEmpty())
        assertTrue(file.parentFile!!.listFiles()!!.any { it.name.startsWith(file.name + ".corrupt-") })
        scope.cancel()
    }

    @Test fun workerPostsRenewalNotificationOnce(): Unit = runBlocking {
        val today = LocalDate.now()
        val data = AppData(
            subscriptions = listOf(
                // Started a month ago tomorrow, so it renews tomorrow.
                Subscription(77, "Test Plan ${System.nanoTime()}", 20.0, startEpochDay = today.plusDays(1).minusMonths(1).toEpochDay(), remindDaysBefore = 3),
            ),
            settings = Settings(mainCurrency = "USD"),
        )
        File(ctx.filesDir, Store.FILE_NAME).writeText(Store.json.encodeToString(AppData.serializer(), data))
        ctx.getSharedPreferences("reminders", Context.MODE_PRIVATE).edit().clear().commit()
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.cancelAll()

        val worker = TestListenableWorkerBuilder<ReminderWorker>(ctx).build()
        assertTrue(worker.doWork() is ListenableWorker.Result.Success)
        val title = "${data.subscriptions[0].name} renews tomorrow"
        val posted = nm.activeNotifications.map { it.notification.extras.getString("android.title") }
        assertTrue("posted: $posted", title in posted)

        nm.cancelAll()
        TestListenableWorkerBuilder<ReminderWorker>(ctx).build().doWork()
        assertTrue("should not repeat", nm.activeNotifications.isEmpty())
        File(ctx.filesDir, Store.FILE_NAME).delete()
    }
}
