package com.bestrong.core

import com.bestrong.core.io.CsvFormat
import com.bestrong.core.io.WorkoutCsv
import com.bestrong.core.library.ExerciseLibrary
import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

/** Propuesta #12: el CSV de Hevy con las fechas en el idioma de la cuenta. */
class Propuesta12Test {
    private val utc = ZoneOffset.UTC

    private fun hevy(start: String, end: String) = """
        "title","start_time","end_time","description","exercise_title","superset_id","exercise_notes","set_index","set_type","weight_kg","reps","distance_km","duration_seconds","rpe"
        "Push","$start","$end","","Bench Press (Barbell)",,"",0,"normal",80,8,,,
    """.trimIndent()

    private fun startOf(start: String, end: String): LocalDateTime {
        val r = WorkoutCsv.import(hevy(start, end), ExerciseLibrary.all, utc)
        assertEquals(CsvFormat.HEVY, r.format)
        assertEquals(0, r.skippedRows)
        return LocalDateTime.ofEpochSecond(r.workouts.single().startedAtEpochMs / 1000, 0, utc)
    }

    @Test fun monthsInOtherLanguages() {
        val expected = LocalDateTime.of(2024, 11, 26, 18, 5)
        listOf(
            "26 nov 2024, 18:05", "26 nov. 2024, 18:05", "26 de nov. de 2024, 18:05", "26. Nov. 2024, 18:05",
            "26 de novembro de 2024, 18:05", "26 novembre 2024 à 18:05", "Nov 26, 2024, 6:05 PM", "Nov 26, 2024, 6:05 p. m.",
        ).forEach { assertEquals(it, expected, startOf(it, it)) }
    }

    @Test fun ambiguousMonthPrefixes() {
        assertEquals(3, startOf("3 mars 2025, 10:00", "3 mars 2025, 11:00").monthValue)
        assertEquals(5, startOf("3 mai 2025, 10:00", "3 mai 2025, 11:00").monthValue)
        assertEquals(5, startOf("3 maig 2025, 10:00", "3 maig 2025, 11:00").monthValue)
        assertEquals(6, startOf("3 juin 2025, 10:00", "3 juin 2025, 11:00").monthValue)
        assertEquals(7, startOf("3 juil. 2025, 10:00", "3 juil. 2025, 11:00").monthValue)
        assertEquals(9, startOf("3 sept 2025, 10:00", "3 sept 2025, 11:00").monthValue)
        assertEquals(12, startOf("3 Dez. 2025, 10:00", "3 Dez. 2025, 11:00").monthValue)
        assertEquals(0, startOf("Jan 3, 2025, 12:30 AM", "Jan 3, 2025, 1:30 AM").hour)
    }

    @Test fun isoDatesStillWork() {
        assertEquals(LocalDateTime.of(2024, 11, 26, 18, 5), startOf("2024-11-26 18:05:00", "2024-11-26 19:05:00"))
        assertEquals(LocalDateTime.of(2024, 11, 26, 18, 5), startOf("2024-11-26T18:05:00Z", "2024-11-26T19:05:00Z"))
    }
}
