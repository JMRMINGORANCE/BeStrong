package com.bestrong.mobile.ui.workout

import com.bestrong.core.session.WorkoutEditor

/** Lo que necesita la hora de fin además del entreno: descanso en marcha y descanso tras calentar. */
internal data class EtaInputs(
    val restEndsAtEpochMs: Long? = null,
    val warmupRestSeconds: Int = WorkoutEditor.WARMUP_REST_SECONDS,
)
