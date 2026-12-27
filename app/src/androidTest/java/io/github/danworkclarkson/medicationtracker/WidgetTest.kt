package io.github.danworkclarkson.medicationtracker

import android.app.NotificationManager
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Hosts the real widget, as a launcher does, and taps it. Needs `appwidget grantbind`. */
@RunWith(AndroidJUnit4::class)
class WidgetTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val context: Context = inst.targetContext
    private val store = DoseStore.get(context)

    @Before fun clear() = store.all().forEach { store.remove(it.day) }

    @Test fun oneTapRecordsExactlyOnePill() {
        store.set(LocalDate.now().minusDays(1), OffsetDateTime.now().minusDays(1))
        val host = AppWidgetHost(context, 1)
        val manager = AppWidgetManager.getInstance(context)
        val id = host.allocateAppWidgetId()
        assertTrue(manager.bindAppWidgetIdIfAllowed(id, ComponentName(context, PillWidget::class.java)))

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            lateinit var view: AppWidgetHostView
            scenario.onActivity { a ->
                host.startListening()
                view = host.createView(a, id, manager.getAppWidgetInfo(id))
                val px = a.resources.displayMetrics.density
                a.setContentView(FrameLayout(a).apply {
                    addView(view, FrameLayout.LayoutParams((250 * px).toInt(), (90 * px).toInt(), Gravity.CENTER))
                })
            }
            waitFor("due widget") { text(view, R.id.widget_subtitle).startsWith("Last:") }
            shot("widget-due")

            inst.runOnMainSync {
                val root = view.findViewById<View>(R.id.widget_root)
                root.performClick(); root.performClick()
            }
            waitFor("taken widget") { text(view, R.id.widget_title).startsWith("Taken at") }
            shot("widget-taken")
            assertEquals(2, store.all().size) // yesterday and one for today
            val first = store.on(LocalDate.now())!!
            assertEquals(LocalDate.now(), first.takenAt.toLocalDate())

            assertFalse(store.takeNow(OffsetDateTime.now().plusSeconds(5)))
            assertEquals(first, store.on(LocalDate.now()))
            assertNotNull("midnight reset scheduled", pendingMidnight())

            store.remove(LocalDate.now())
            waitFor("due again") { text(view, R.id.widget_title) == context.getString(R.string.widget_due) }
        }
        host.deleteHost()
    }

    /** Waits for the real alarm, then uses the button on the real notification. */
    @Test fun reminderFiresAndItsButtonRecordsThePill() {
        val manager = context.getSystemService(NotificationManager::class.java)
        fun shown() = manager.activeNotifications.firstOrNull { it.id == Reminder.ID }?.notification
        val reminder = Reminder(context)
        reminder.set(true, LocalTime.now().plusMinutes(1))
        try {
            assertNull("too early", shown())
            waitFor("reminder", 90_000) { shown() != null }
            shot("reminder-popup")
            Thread.sleep(8_000) // let the pop-up finish before opening the shade
            inst.uiAutomation.executeShellCommand("cmd statusbar expand-notifications").close()
            shot("reminder")
            waitFor("reminder visible in the shade") {
                inst.uiAutomation.rootInActiveWindow
                    ?.findAccessibilityNodeInfosByText(context.getString(R.string.reminder_title))
                    ?.any { it.isVisibleToUser } == true
            }
            inst.uiAutomation.executeShellCommand("cmd statusbar collapse").close()

            shown()!!.actions.single().actionIntent.send()
            waitFor("pill recorded") { store.on(LocalDate.now()) != null }
            waitFor("reminder cleared") { shown() == null }
        } finally { reminder.set(false) }
    }

    @Test fun noReminderOnceTaken() {
        assertTrue(store.takeNow())
        val reminder = Reminder(context)
        reminder.set(true, LocalTime.now().plusMinutes(1))
        try {
            Thread.sleep(65_000)
            assertEquals(0, context.getSystemService(NotificationManager::class.java).activeNotifications.count { it.id == Reminder.ID })
        } finally { reminder.set(false) }
    }

    @Test fun calendarScreenshots() {
        Reminder(context).set(true, LocalTime.of(20, 0))
        val now = OffsetDateTime.now()
        (1L..20L).filter { it != 4L && it != 11L }.forEach {
            val t = now.minusDays(it).withHour(8).withMinute(((it * 7) % 60).toInt())
            store.set(t.toLocalDate(), t)
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            shot("app-due")
            assertTrue(store.takeNow())
            shot("app-taken")
        }
    }

    private fun pendingMidnight(): String? {
        val dump = inst.uiAutomation.executeShellCommand("dumpsys alarm")
        return android.os.ParcelFileDescriptor.AutoCloseInputStream(dump).bufferedReader()
            .readLines().firstOrNull { "DayChangeReceiver" in it }
    }

    private fun text(v: View, id: Int): String {
        var s = ""
        inst.runOnMainSync { s = v.findViewById<TextView>(id)?.text?.toString().orEmpty() }
        return s
    }

    private fun waitFor(what: String, millis: Long = 15_000, check: () -> Boolean) {
        val end = System.currentTimeMillis() + millis
        while (!check()) {
            assertTrue("timed out waiting for $what", System.currentTimeMillis() < end)
            Thread.sleep(100)
        }
    }

    private fun shot(name: String) {
        inst.waitForIdleSync(); Thread.sleep(1500)
        File(context.getExternalFilesDir(null), "$name.png").outputStream().use {
            inst.uiAutomation.takeScreenshot().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
