package io.github.danworkclarkson.medicationtracker

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.flow.MutableStateFlow

data class Dose(val day: LocalDate, val takenAt: OffsetDateTime)

/**
 * The day is the primary key, so the database itself cannot hold two pills for one day,
 * however many times or from wherever the button is tapped.
 */
class DoseStore private constructor(private val context: Context) :
    SQLiteOpenHelper(context, "doses.db", null, 1) {

    /** Bumped on every change so that an open screen re-reads. */
    val revision = MutableStateFlow(0)

    override fun onCreate(db: SQLiteDatabase) =
        db.execSQL("CREATE TABLE doses (day TEXT PRIMARY KEY NOT NULL, taken_at TEXT NOT NULL)")

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    /** Records a pill now. Returns false, keeping the original time, if today already has one. */
    fun takeNow(now: OffsetDateTime = OffsetDateTime.now()): Boolean {
        val id = writableDatabase.insertWithOnConflict(
            "doses", null, row(now.toLocalDate(), now), SQLiteDatabase.CONFLICT_IGNORE
        )
        changed()
        return id != -1L
    }

    /** A manual correction from the calendar: adds a day or changes its time. */
    fun set(day: LocalDate, takenAt: OffsetDateTime) {
        writableDatabase.insertWithOnConflict(
            "doses", null, row(day, takenAt), SQLiteDatabase.CONFLICT_REPLACE
        )
        changed()
    }

    fun remove(day: LocalDate) {
        writableDatabase.delete("doses", "day = ?", arrayOf(day.toString()))
        changed()
    }

    fun on(day: LocalDate): Dose? = query("WHERE day = ?", arrayOf(day.toString())).firstOrNull()

    fun latest(): Dose? = query("ORDER BY day DESC LIMIT 1").firstOrNull()

    fun all(): List<Dose> = query("ORDER BY day")

    private fun row(day: LocalDate, at: OffsetDateTime) = ContentValues().apply {
        put("day", day.toString())
        put("taken_at", at.truncatedTo(ChronoUnit.SECONDS).toString())
    }

    private fun query(clause: String, args: Array<String>? = null): List<Dose> =
        readableDatabase.rawQuery("SELECT day, taken_at FROM doses $clause", args).use { c: Cursor ->
            buildList {
                while (c.moveToNext()) {
                    add(Dose(LocalDate.parse(c.getString(0)), OffsetDateTime.parse(c.getString(1))))
                }
            }
        }

    private fun changed() {
        revision.value++
        PillWidget.refresh(context)
    }

    companion object {
        @Volatile private var instance: DoseStore? = null

        fun get(context: Context): DoseStore = instance ?: synchronized(this) {
            instance ?: DoseStore(context.applicationContext).also { instance = it }
        }
    }
}
