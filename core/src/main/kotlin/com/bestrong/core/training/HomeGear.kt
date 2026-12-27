package com.bestrong.core.training

import com.bestrong.core.model.Equipment
import com.bestrong.core.model.Exercise

/**
 * Material concreto de quien entrena en casa (propuesta #9): más fino que [Equipment], porque un banco, un soporte o
 * una barra de dominadas deciden qué ejercicios se pueden hacer aunque el ejercicio sea «con barra» o «peso corporal».
 */
enum class HomeGear { DUMBBELLS, BENCH, BARBELL, EZ_BAR, RACK, PULL_UP_BAR, DIP_BARS, KETTLEBELL, BANDS, CABLE }

object HomeGearRules {
    /** Ejercicios que necesitan un banco (plano o inclinable). */
    val NEEDS_BENCH = setOf(
        "bench_press", "incline_bench_press", "decline_bench_press", "close_grip_bench",
        "db_bench_press", "db_incline_press", "db_decline_press", "db_fly", "db_incline_fly", "db_decline_fly", "incline_db_curl", "hip_thrust", "preacher_curl", "cable_preacher_curl",
    )

    /** Con barra: los que hay que sacar de un soporte (sentadillas, press de banca y press militar). */
    val NEEDS_RACK = setOf(
        "squat", "front_squat", "overhead_press", "bench_press", "incline_bench_press", "decline_bench_press", "close_grip_bench",
    )

    /** Hace falta dónde colgarse. */
    val NEEDS_PULL_UP_BAR = setOf(
        "pull_up", "chin_up", "hanging_leg_raise", "negative_pull_up", "scapular_pull_up", "dead_hang", "chest_to_bar", "muscle_up", "band_pull_up",
    )

    /** Hacen falta paralelas. */
    val NEEDS_DIP_BARS = setOf("dips")

    /** Los de barra que se hacen igual (o mejor) con una barra Z. */
    val EZ_BAR_OK = setOf("barbell_curl", "ez_bar_curl", "skull_crusher", "preacher_curl", "upright_row")

    /** Los que son de barra Z: con una barra recta sería otro ejercicio. */
    val NEEDS_EZ_BAR = setOf("ez_bar_curl")

    /** Sin gimnasio: los que necesitan una barra de dominadas o paralelas. */
    val NEEDS_BARS = NEEDS_PULL_UP_BAR + NEEDS_DIP_BARS

    /** Tipos de material de la biblioteca que da este material (el peso corporal siempre). */
    fun equipment(gear: Set<HomeGear>): Set<Equipment> = buildSet {
        add(Equipment.BODYWEIGHT)
        add(Equipment.OTHER)
        if (HomeGear.DUMBBELLS in gear) add(Equipment.DUMBBELL)
        if (HomeGear.BARBELL in gear || HomeGear.EZ_BAR in gear) add(Equipment.BARBELL)
        if (HomeGear.KETTLEBELL in gear) add(Equipment.KETTLEBELL)
        if (HomeGear.BANDS in gear) add(Equipment.BAND)
        if (HomeGear.CABLE in gear) add(Equipment.CABLE)
    }

    /** Si el ejercicio se puede hacer con este material (además de que su tipo esté en [equipment]). */
    fun allows(exercise: Exercise, gear: Set<HomeGear>): Boolean {
        val id = exercise.id
        val barbellOk = exercise.equipment != Equipment.BARBELL || barFits(id, gear)
        // Con barra, sin soporte no se sacan la sentadilla ni los press; el press de banca necesita también el banco
        val rackOk = exercise.equipment != Equipment.BARBELL || id !in NEEDS_RACK || HomeGear.RACK in gear
        return barbellOk && rackOk &&
            (id !in NEEDS_BENCH || HomeGear.BENCH in gear) &&
            (id !in NEEDS_PULL_UP_BAR || HomeGear.PULL_UP_BAR in gear) &&
            (id !in NEEDS_DIP_BARS || HomeGear.DIP_BARS in gear)
    }

    /** Si alguna de las barras que hay (recta o Z) sirve para el ejercicio. */
    private fun barFits(id: String, gear: Set<HomeGear>): Boolean =
        (HomeGear.EZ_BAR in gear && id in EZ_BAR_OK) || (HomeGear.BARBELL in gear && id !in NEEDS_EZ_BAR)

    /** Material de partida a partir del gimnasio activo (lo que se puede deducir; banco y soporte no se dan por hechos). */
    fun fromEquipment(equipment: Set<Equipment>): Set<HomeGear> = buildSet {
        if (Equipment.DUMBBELL in equipment) add(HomeGear.DUMBBELLS)
        if (Equipment.BARBELL in equipment) add(HomeGear.BARBELL)
        if (Equipment.KETTLEBELL in equipment) add(HomeGear.KETTLEBELL)
        if (Equipment.BAND in equipment) add(HomeGear.BANDS)
        if (Equipment.CABLE in equipment) add(HomeGear.CABLE)
    }
}
