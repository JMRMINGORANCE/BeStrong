package com.bestrong.core.training

/**
 * Vuelta tras un parón o una lesión (propuesta #10): un programa de adaptación para unas [WEEKS] semanas. Sigue las
 * recomendaciones de progresión del ACSM y la NSCA y lo que se sabe del desentrenamiento (la fuerza vuelve rápido,
 * tendones y articulaciones más despacio): menos series, más repeticiones con cargas moderadas (3-4 en reserva),
 * descansos de 60 a 120 s, sin superseries ni remates, cardio suave y corto, y sin los ejercicios de técnica más
 * exigente, impacto o carga axial muy alta (cada uno tiene alternativas más controladas en el generador).
 */
object Comeback {
    const val WEEKS = 4
    const val MIN_SETS = 2
    const val MAX_SETS = 3
    const val MIN_MAIN_REPS = 8
    const val MIN_ACCESSORY_REPS = 10
    const val MIN_REST = 60
    const val MAX_REST = 120

    /** Minutos de cardio como mucho (y solo de bajo impacto). */
    const val MAX_CARDIO = 15

    /** Fuera durante la adaptación. */
    val EXCLUDED = setOf(
        "deadlift", "front_squat", "good_morning", "pendlay_row", "clean_and_press", "kb_swing", "burpee", "jump_rope", "running",
        "pistol_squat", "shrimp_squat", "archer_push_up", "one_arm_push_up", "muscle_up", "chest_to_bar", "l_sit", "dips", "upright_row", "ab_wheel",
    )

    /** La prescripción de adaptación a partir de la normal (ya con el nivel aplicado). */
    fun adapt(p: Prescription, main: Boolean): Prescription = Prescription(
        sets = (p.sets - 1).coerceIn(MIN_SETS, MAX_SETS),
        reps = p.reps.coerceAtLeast(if (main) MIN_MAIN_REPS else MIN_ACCESSORY_REPS),
        restSeconds = p.restSeconds.coerceIn(MIN_REST, MAX_REST),
    )
}
