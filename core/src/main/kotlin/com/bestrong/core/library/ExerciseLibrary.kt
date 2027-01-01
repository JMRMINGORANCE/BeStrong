package com.bestrong.core.library

import com.bestrong.core.model.Equipment
import com.bestrong.core.model.Equipment.BAND
import com.bestrong.core.model.Equipment.BARBELL
import com.bestrong.core.model.Equipment.BODYWEIGHT
import com.bestrong.core.model.Equipment.CABLE
import com.bestrong.core.model.Equipment.DUMBBELL
import com.bestrong.core.model.Equipment.KETTLEBELL
import com.bestrong.core.model.Equipment.MACHINE
import com.bestrong.core.model.Equipment.OTHER
import com.bestrong.core.model.Equipment.SMITH
import com.bestrong.core.model.Exercise
import com.bestrong.core.model.MuscleGroup
import com.bestrong.core.model.MuscleGroup.ABS
import com.bestrong.core.model.MuscleGroup.BACK
import com.bestrong.core.model.MuscleGroup.BICEPS
import com.bestrong.core.model.MuscleGroup.CALVES
import com.bestrong.core.model.MuscleGroup.CARDIO
import com.bestrong.core.model.MuscleGroup.CHEST
import com.bestrong.core.model.MuscleGroup.FOREARMS
import com.bestrong.core.model.MuscleGroup.FULL_BODY
import com.bestrong.core.model.MuscleGroup.GLUTES
import com.bestrong.core.model.MuscleGroup.HAMSTRINGS
import com.bestrong.core.model.MuscleGroup.QUADRICEPS
import com.bestrong.core.model.MuscleGroup.SHOULDERS
import com.bestrong.core.model.MuscleGroup.TRAPS
import com.bestrong.core.model.MuscleGroup.TRICEPS
import com.bestrong.core.model.TrackingType
import java.text.Normalizer

/** Biblioteca integrada de ejercicios. Los ids son estables: no cambiarlos. */
object ExerciseLibrary {

    private fun ex(
        id: String,
        name: String,
        muscle: MuscleGroup,
        equipment: Equipment,
        vararg secondary: MuscleGroup,
        tracking: TrackingType = TrackingType.WEIGHT_REPS,
    ) = Exercise(id, name, muscle, secondary.toList(), equipment, tracking)

    /** Se registran por lado (izquierdo | derecho). */
    private val UNILATERAL = setOf("bulgarian_split_squat", "lunge", "db_row", "cable_lateral_raise", "glute_kickback", "cable_leg_curl", "bayesian_curl", "shrimp_squat", "pistol_squat", "archer_push_up", "one_arm_push_up")

    /**
     * Familias de variantes: el historial y los récords se pueden ver juntos (p. ej. toda la
     * familia del press banca) o por separado.
     */
    val families: Map<String, List<String>> = mapOf(
        "bench" to listOf("bench_press", "incline_bench_press", "decline_bench_press", "db_bench_press", "db_incline_press", "db_decline_press", "close_grip_bench", "machine_chest_press", "machine_incline_press", "machine_decline_press", "smith_bench_press", "smith_incline_press", "smith_decline_press", "smith_close_grip_bench"),
        "fly" to listOf("db_fly", "db_incline_fly", "db_decline_fly"),
        // Sin la prensa: 250 kg × 10 en prensa no es tu 1RM de sentadilla
        "squat" to listOf("squat", "front_squat", "smith_squat", "goblet_squat", "hack_squat"),
        "deadlift" to listOf("deadlift", "romanian_deadlift"),
        "row" to listOf("barbell_row", "db_row", "pendlay_row", "t_bar_row", "seated_cable_row", "chest_supported_row"),
        "overhead" to listOf("overhead_press", "db_shoulder_press", "arnold_press", "machine_shoulder_press"),
        "pull" to listOf("pull_up", "chin_up", "lat_pulldown", "neutral_grip_pulldown"),
        "curl" to listOf("barbell_curl", "ez_bar_curl", "db_curl", "hammer_curl", "preacher_curl", "machine_preacher_curl", "cable_preacher_curl", "cable_curl", "incline_db_curl", "bayesian_curl"),
        "pushdown" to listOf("triceps_pushdown", "rope_pushdown"),
        "hip_thrust" to listOf("hip_thrust", "machine_hip_thrust"),
    )

    fun familyOf(exerciseId: String): List<String> = families.values.firstOrNull { exerciseId in it } ?: listOf(exerciseId)

    /** Sinónimos y nombres coloquiales (español e inglés) para la búsqueda. */
    private val synonyms: Map<String, List<String>> = mapOf(
        "treadmill" to listOf("cinta", "correr en cinta", "caminar en cinta", "treadmill"),
        "elliptical" to listOf("eliptica", "elliptical", "cross trainer"),
        "stationary_bike" to listOf("spinning", "bici estatica", "ciclo indoor", "bike", "spin"),
        "rowing_machine" to listOf("remo", "concept2", "rower", "erg"),
        "stair_climber" to listOf("escaleras", "stairmaster", "stepper", "step mill"),
        "jump_rope" to listOf("saltar a la comba", "cuerda", "saltar cuerda", "skipping"),
        "overhead_press" to listOf("press de hombro", "press hombro", "militar", "ohp", "shoulder press"),
        "bench_press" to listOf("banca", "press pecho", "bench"),
        "squat" to listOf("sentadilla trasera", "back squat"),
        "deadlift" to listOf("muerto", "dl"),
        "romanian_deadlift" to listOf("rdl", "peso muerto rumano con barra", "piernas rigidas"),
        "pull_up" to listOf("dominadas", "pullup"),
        "chin_up" to listOf("dominadas supinas", "chinup"),
        "lat_pulldown" to listOf("jalon", "polea al pecho", "pulldown"),
        "dips" to listOf("fondos", "paralelas"),
        "hip_thrust" to listOf("puente de gluteo", "empuje de cadera"),
        "triceps_pushdown" to listOf("extension de triceps en polea", "pushdown"),
        "leg_press" to listOf("prensa"),
        "plank" to listOf("plancha", "isometrico abdominal"),
        "machine_crunch" to listOf("crunch maquina", "maquina de abdominales", "abdominales sentado", "ab crunch machine"),
        "kb_swing" to listOf("swing", "kettlebell"),
        "db_row" to listOf("remo a una mano"),
        "chest_supported_row" to listOf("remo en maquina", "remo con apoyo", "remo sentado en maquina", "remo con apoyo de pecho", "seated row machine", "chest supported row"),
        "lateral_raise" to listOf("elevaciones", "vuelos laterales"),
        "hip_abduction" to listOf("abductores", "maquina de abductores", "abrir piernas", "gluteo medio", "abductor machine"),
        "hip_adduction" to listOf("aductores", "maquina de aductores", "cerrar piernas", "adductor machine"),
        "cable_leg_curl" to listOf("curl de piernas en polea", "curl femoral con polea", "curl femoral sentado en polea", "femoral en polea", "cable hamstring curl"),
        "machine_preacher_curl" to listOf("predicador maquina", "banco scott en maquina", "curl scott", "maquina de biceps", "curl de biceps en maquina", "preacher curl machine"),
        "cable_preacher_curl" to listOf("predicador polea", "banco scott en polea", "curl scott", "curl predicador con polea", "preacher curl cable"),
        // Propuesta #21: los que faltaban y otros nombres de los que ya estaban
        "db_bench_press" to listOf("press plano con mancuernas", "press de pecho con mancuernas"),
        "db_incline_press" to listOf("press superior con mancuernas", "press banca inclinado con mancuernas"),
        "db_decline_press" to listOf("press banca declinado con mancuernas", "press inferior con mancuernas"),
        "db_fly" to listOf("aperturas en banco plano con mancuernas", "aperturas planas"),
        "db_incline_fly" to listOf("aperturas en banco inclinado con mancuernas"),
        "db_decline_fly" to listOf("aperturas en banco declinado con mancuernas"),
        "pec_deck" to listOf("aperturas pec deck", "aperturas en maquina", "mariposa", "butterfly"),
        "machine_chest_press" to listOf("press plano en maquina", "press banca en maquina"),
        "machine_incline_press" to listOf("press de pecho inclinado en maquina", "press superior en maquina"),
        "machine_decline_press" to listOf("press de pecho declinado en maquina", "press inferior en maquina"),
        "smith_bench_press" to listOf("press plano en multipower", "press de pecho en multipower", "smith", "maquina smith"),
        "smith_incline_press" to listOf("press banca inclinado en multipower", "smith", "maquina smith"),
        "smith_decline_press" to listOf("press banca declinado en multipower", "smith", "maquina smith"),
        "smith_close_grip_bench" to listOf("press con agarre cerrado en multipower", "press banca agarre cerrado en multipower", "press cerrado en multipower", "press agarre estrecho en multipower", "smith", "maquina smith"),
        "db_shoulder_press" to listOf("press militar sentado con mancuernas", "press de hombros con mancuernas"),
        "machine_shoulder_press" to listOf("press de hombros en maquina", "press militar en maquina"),
        "machine_lateral_raise" to listOf("vuelos laterales en maquina", "elevacion lateral en maquina"),
        "reverse_pec_deck" to listOf("aperturas inversas en maquina", "pajaros en maquina", "contractor inverso", "deltoides posterior en maquina", "reverse fly machine"),
        "neutral_grip_pulldown" to listOf("jalon agarre neutro", "jalon agarre estrecho", "jalon con triangulo", "close grip pulldown"),
        "ez_bar_curl" to listOf("curl de biceps con barra z", "curl barra ez", "curl barra w"),
        "incline_db_curl" to listOf("curl de biceps inclinado con mancuernas"),
        "bayesian_curl" to listOf("curl bayesiano", "bayesian curl", "curl de biceps de espaldas a la polea", "curl en polea por detras", "curl de biceps en polea baja a una mano", "behind the back cable curl"),
        "rope_pushdown" to listOf("extension de triceps en polea con cuerda", "jalon de triceps con cuerda", "pushdown"),
        "cable_overhead_triceps_ext" to listOf("extension de triceps por encima de la cabeza en polea", "triceps trasnuca en polea", "extension de triceps con cuerda sobre la cabeza"),
        "bulgarian_split_squat" to listOf("sentadilla bulgara con mancuernas", "zancada bulgara"),
        "machine_hip_thrust" to listOf("maquina de hip thrust", "empuje de cadera en maquina", "puente de gluteo en maquina"),
        "standing_calf_raise" to listOf("gemelos de pie en maquina"),
        "cable_crunch" to listOf("crunch abdominal en polea"),
        "hanging_leg_raise" to listOf("elevaciones de piernas"),
        "lying_leg_raise" to listOf("elevaciones de piernas tumbado", "elevacion de piernas en el suelo", "leg raise"),
    )

    val all: List<Exercise> = listOf(
        // Pecho
        ex("bench_press", "Press banca", CHEST, BARBELL, TRICEPS, SHOULDERS),
        ex("incline_bench_press", "Press banca inclinado", CHEST, BARBELL, SHOULDERS, TRICEPS),
        ex("decline_bench_press", "Press banca declinado", CHEST, BARBELL, TRICEPS),
        ex("db_bench_press", "Press banca con mancuernas", CHEST, DUMBBELL, TRICEPS, SHOULDERS),
        ex("db_incline_press", "Press inclinado con mancuernas", CHEST, DUMBBELL, SHOULDERS),
        ex("db_decline_press", "Press declinado con mancuernas", CHEST, DUMBBELL, TRICEPS),
        ex("db_fly", "Aperturas con mancuernas", CHEST, DUMBBELL),
        ex("db_incline_fly", "Aperturas inclinadas con mancuernas", CHEST, DUMBBELL),
        ex("db_decline_fly", "Aperturas declinadas con mancuernas", CHEST, DUMBBELL),
        ex("cable_crossover", "Cruce de poleas", CHEST, CABLE),
        ex("pec_deck", "Contractor de pecho (pec deck)", CHEST, MACHINE),
        ex("machine_chest_press", "Press de pecho en máquina", CHEST, MACHINE, TRICEPS),
        ex("machine_incline_press", "Press inclinado en máquina", CHEST, MACHINE, SHOULDERS, TRICEPS),
        ex("machine_decline_press", "Press declinado en máquina", CHEST, MACHINE, TRICEPS),
        ex("smith_bench_press", "Press banca en multipower", CHEST, SMITH, TRICEPS, SHOULDERS),
        ex("smith_incline_press", "Press inclinado en multipower", CHEST, SMITH, SHOULDERS, TRICEPS),
        ex("smith_decline_press", "Press declinado en multipower", CHEST, SMITH, TRICEPS),
        ex("push_up", "Flexiones", CHEST, BODYWEIGHT, TRICEPS, SHOULDERS, tracking = TrackingType.REPS_ONLY),
        ex("dips", "Fondos en paralelas", CHEST, BODYWEIGHT, TRICEPS, tracking = TrackingType.REPS_ONLY),
        // Espalda
        ex("deadlift", "Peso muerto", BACK, BARBELL, HAMSTRINGS, GLUTES, TRAPS),
        ex("barbell_row", "Remo con barra", BACK, BARBELL, BICEPS),
        ex("db_row", "Remo con mancuerna", BACK, DUMBBELL, BICEPS),
        ex("pendlay_row", "Remo Pendlay", BACK, BARBELL, BICEPS),
        ex("t_bar_row", "Remo en T", BACK, BARBELL, BICEPS),
        ex("seated_cable_row", "Remo sentado en polea", BACK, CABLE, BICEPS),
        ex("chest_supported_row", "Remo en máquina con apoyo de pecho", BACK, MACHINE, BICEPS, SHOULDERS),
        ex("lat_pulldown", "Jalón al pecho", BACK, CABLE, BICEPS),
        ex("neutral_grip_pulldown", "Jalón al pecho con agarre neutro", BACK, CABLE, BICEPS),
        ex("pull_up", "Dominadas", BACK, BODYWEIGHT, BICEPS, tracking = TrackingType.REPS_ONLY),
        ex("chin_up", "Dominadas supinas", BACK, BODYWEIGHT, BICEPS, tracking = TrackingType.REPS_ONLY),
        ex("straight_arm_pulldown", "Pullover en polea", BACK, CABLE),
        ex("hyperextension", "Hiperextensiones", BACK, BODYWEIGHT, GLUTES, HAMSTRINGS),
        // Hombros
        ex("overhead_press", "Press militar", SHOULDERS, BARBELL, TRICEPS),
        ex("db_shoulder_press", "Press de hombro con mancuernas", SHOULDERS, DUMBBELL, TRICEPS),
        ex("arnold_press", "Press Arnold", SHOULDERS, DUMBBELL, TRICEPS),
        ex("machine_shoulder_press", "Press de hombro en máquina", SHOULDERS, MACHINE, TRICEPS),
        ex("lateral_raise", "Elevaciones laterales", SHOULDERS, DUMBBELL),
        ex("cable_lateral_raise", "Elevaciones laterales en polea", SHOULDERS, CABLE),
        ex("machine_lateral_raise", "Elevaciones laterales en máquina", SHOULDERS, MACHINE),
        ex("front_raise", "Elevaciones frontales", SHOULDERS, DUMBBELL),
        ex("rear_delt_fly", "Pájaros (deltoides posterior)", SHOULDERS, DUMBBELL, BACK),
        ex("reverse_pec_deck", "Aperturas inversas (pec deck)", SHOULDERS, MACHINE, BACK),
        ex("face_pull", "Face pull", SHOULDERS, CABLE, TRAPS),
        ex("upright_row", "Remo al mentón", SHOULDERS, BARBELL, TRAPS),
        ex("shrug", "Encogimientos", TRAPS, DUMBBELL),
        // Brazos
        ex("barbell_curl", "Curl con barra", BICEPS, BARBELL, FOREARMS),
        ex("ez_bar_curl", "Curl con barra Z", BICEPS, BARBELL, FOREARMS),
        ex("db_curl", "Curl con mancuernas", BICEPS, DUMBBELL, FOREARMS),
        ex("hammer_curl", "Curl martillo", BICEPS, DUMBBELL, FOREARMS),
        ex("preacher_curl", "Curl predicador", BICEPS, BARBELL),
        ex("machine_preacher_curl", "Curl predicador en máquina", BICEPS, MACHINE),
        ex("cable_preacher_curl", "Curl predicador en polea", BICEPS, CABLE),
        ex("cable_curl", "Curl en polea", BICEPS, CABLE),
        ex("incline_db_curl", "Curl inclinado con mancuernas", BICEPS, DUMBBELL),
        ex("bayesian_curl", "Curl Bayesian en polea", BICEPS, CABLE),
        ex("close_grip_bench", "Press banca agarre cerrado", TRICEPS, BARBELL, CHEST),
        ex("smith_close_grip_bench", "Press agarre cerrado en multipower", TRICEPS, SMITH, CHEST),
        ex("skull_crusher", "Press francés", TRICEPS, BARBELL),
        ex("triceps_pushdown", "Extensión de tríceps en polea", TRICEPS, CABLE),
        ex("rope_pushdown", "Extensión de tríceps con cuerda", TRICEPS, CABLE),
        ex("overhead_triceps_ext", "Extensión de tríceps sobre la cabeza", TRICEPS, DUMBBELL),
        ex("cable_overhead_triceps_ext", "Extensión de tríceps sobre la cabeza en polea", TRICEPS, CABLE),
        ex("wrist_curl", "Curl de muñeca", FOREARMS, DUMBBELL),
        // Piernas
        ex("squat", "Sentadilla", QUADRICEPS, BARBELL, GLUTES, HAMSTRINGS),
        ex("front_squat", "Sentadilla frontal", QUADRICEPS, BARBELL, GLUTES, ABS),
        ex("smith_squat", "Sentadilla en multipower", QUADRICEPS, SMITH, GLUTES),
        ex("goblet_squat", "Sentadilla goblet", QUADRICEPS, DUMBBELL, GLUTES),
        ex("hack_squat", "Sentadilla hack", QUADRICEPS, MACHINE, GLUTES),
        ex("leg_press", "Prensa de piernas", QUADRICEPS, MACHINE, GLUTES),
        ex("bulgarian_split_squat", "Sentadilla búlgara", QUADRICEPS, DUMBBELL, GLUTES),
        ex("lunge", "Zancadas", QUADRICEPS, DUMBBELL, GLUTES),
        ex("leg_extension", "Extensión de cuádriceps", QUADRICEPS, MACHINE),
        ex("romanian_deadlift", "Peso muerto rumano", HAMSTRINGS, BARBELL, GLUTES, BACK),
        ex("leg_curl", "Curl femoral tumbado", HAMSTRINGS, MACHINE),
        ex("seated_leg_curl", "Curl femoral sentado", HAMSTRINGS, MACHINE),
        ex("cable_leg_curl", "Curl femoral en polea", HAMSTRINGS, CABLE),
        ex("hip_thrust", "Hip thrust", GLUTES, BARBELL, HAMSTRINGS),
        ex("machine_hip_thrust", "Hip thrust en máquina", GLUTES, MACHINE, HAMSTRINGS),
        ex("glute_kickback", "Patada de glúteo en polea", GLUTES, CABLE),
        ex("hip_abduction", "Abducción de cadera", GLUTES, MACHINE),
        // Aductores (cara interna del muslo): el aductor mayor también extiende la cadera, como los isquios
        ex("hip_adduction", "Aducción de cadera", HAMSTRINGS, MACHINE),
        ex("standing_calf_raise", "Elevación de gemelos de pie", CALVES, MACHINE),
        ex("seated_calf_raise", "Elevación de gemelos sentado", CALVES, MACHINE),
        // Core
        ex("plank", "Plancha", ABS, BODYWEIGHT, tracking = TrackingType.DURATION),
        ex("crunch", "Crunch abdominal", ABS, BODYWEIGHT, tracking = TrackingType.REPS_ONLY),
        ex("hanging_leg_raise", "Elevación de piernas colgado", ABS, BODYWEIGHT, tracking = TrackingType.REPS_ONLY),
        ex("lying_leg_raise", "Elevación de piernas tumbado", ABS, BODYWEIGHT, tracking = TrackingType.REPS_ONLY),
        ex("cable_crunch", "Crunch en polea", ABS, CABLE),
        ex("machine_crunch", "Crunch en máquina (sentado)", ABS, MACHINE),
        ex("ab_wheel", "Rueda abdominal", ABS, BODYWEIGHT, tracking = TrackingType.REPS_ONLY),
        ex("russian_twist", "Giros rusos", ABS, BODYWEIGHT, tracking = TrackingType.REPS_ONLY),
        // Cuerpo completo
        ex("kb_swing", "Swing con kettlebell", FULL_BODY, KETTLEBELL, GLUTES, HAMSTRINGS),
        ex("clean_and_press", "Cargada y press", FULL_BODY, BARBELL, SHOULDERS),
        ex("farmers_walk", "Paseo del granjero", FULL_BODY, DUMBBELL, FOREARMS, TRAPS, tracking = TrackingType.DISTANCE),
        ex("burpee", "Burpees", FULL_BODY, BODYWEIGHT, tracking = TrackingType.REPS_ONLY),
        // Calistenia e isométricos (progresiones)
        ex("wall_push_up", "Flexiones en pared", CHEST, BODYWEIGHT, TRICEPS, tracking = TrackingType.REPS_ONLY),
        ex("incline_push_up", "Flexiones inclinadas", CHEST, BODYWEIGHT, TRICEPS, tracking = TrackingType.REPS_ONLY),
        ex("knee_push_up", "Flexiones de rodillas", CHEST, BODYWEIGHT, TRICEPS, tracking = TrackingType.REPS_ONLY),
        ex("diamond_push_up", "Flexiones diamante", TRICEPS, BODYWEIGHT, CHEST, tracking = TrackingType.REPS_ONLY),
        // El generador de rutinas la usa para el hombro sin material (sin ella, ese hueco quedaba vacío)
        ex("pike_push_up", "Flexiones pica", SHOULDERS, BODYWEIGHT, TRICEPS, tracking = TrackingType.REPS_ONLY),
        ex("archer_push_up", "Flexiones arquero", CHEST, BODYWEIGHT, TRICEPS, tracking = TrackingType.REPS_ONLY),
        ex("one_arm_push_up", "Flexión a una mano", CHEST, BODYWEIGHT, TRICEPS, ABS, tracking = TrackingType.REPS_ONLY),
        ex("dead_hang", "Colgarse de la barra", BACK, BODYWEIGHT, FOREARMS, tracking = TrackingType.DURATION),
        ex("scapular_pull_up", "Dominadas escapulares", BACK, BODYWEIGHT, TRAPS, tracking = TrackingType.REPS_ONLY),
        ex("negative_pull_up", "Dominadas negativas", BACK, BODYWEIGHT, BICEPS, tracking = TrackingType.REPS_ONLY),
        ex("band_pull_up", "Dominadas con banda", BACK, BAND, BICEPS, tracking = TrackingType.REPS_ONLY),
        ex("chest_to_bar", "Dominadas al pecho", BACK, BODYWEIGHT, BICEPS, tracking = TrackingType.REPS_ONLY),
        ex("muscle_up", "Muscle-up", BACK, BODYWEIGHT, CHEST, TRICEPS, tracking = TrackingType.REPS_ONLY),
        ex("assisted_squat", "Sentadilla asistida", QUADRICEPS, BODYWEIGHT, GLUTES, tracking = TrackingType.REPS_ONLY),
        ex("air_squat", "Sentadilla sin peso", QUADRICEPS, BODYWEIGHT, GLUTES, tracking = TrackingType.REPS_ONLY),
        ex("shrimp_squat", "Sentadilla shrimp", QUADRICEPS, BODYWEIGHT, GLUTES, tracking = TrackingType.REPS_ONLY),
        ex("pistol_squat", "Sentadilla pistol", QUADRICEPS, BODYWEIGHT, GLUTES, ABS, tracking = TrackingType.REPS_ONLY),
        ex("hollow_hold", "Hollow hold", ABS, BODYWEIGHT, tracking = TrackingType.DURATION),
        ex("side_plank", "Plancha lateral", ABS, BODYWEIGHT, GLUTES, tracking = TrackingType.DURATION),
        ex("l_sit", "L-sit", ABS, BODYWEIGHT, TRICEPS, tracking = TrackingType.DURATION),
        ex("wall_sit", "Sentadilla isométrica en pared", QUADRICEPS, BODYWEIGHT, GLUTES, tracking = TrackingType.DURATION),
        // Cardio: al aire libre (sesión con GPS en el reloj) y máquinas del gimnasio
        ex("running", "Carrera", CARDIO, OTHER, tracking = TrackingType.CARDIO),
        ex("walking", "Caminar", CARDIO, OTHER, tracking = TrackingType.CARDIO),
        ex("cycling", "Bicicleta", CARDIO, OTHER, tracking = TrackingType.CARDIO),
        ex("treadmill", "Cinta de correr", CARDIO, MACHINE, tracking = TrackingType.CARDIO),
        ex("elliptical", "Elíptica", CARDIO, MACHINE, tracking = TrackingType.CARDIO),
        ex("stationary_bike", "Bicicleta estática", CARDIO, MACHINE, tracking = TrackingType.CARDIO),
        ex("rowing_machine", "Remo ergómetro", CARDIO, MACHINE, BACK, tracking = TrackingType.CARDIO),
        ex("stair_climber", "Escaladora", CARDIO, MACHINE, GLUTES, tracking = TrackingType.CARDIO),
        ex("jump_rope", "Comba", CARDIO, OTHER, CALVES, tracking = TrackingType.CARDIO),
    ).map { if (it.id in UNILATERAL) it.copy(unilateral = true) else it }

    private val byId = all.associateBy { it.id }

    /** Nombres en inglés (Hevy/Strong) → id de la biblioteca, para importar CSV. */
    val englishAliases: Map<String, String> = mapOf(
        "Bench Press" to "bench_press", "Bench Press (Barbell)" to "bench_press",
        "Incline Bench Press" to "incline_bench_press", "Incline Bench Press (Barbell)" to "incline_bench_press",
        "Decline Bench Press" to "decline_bench_press", "Decline Bench Press (Barbell)" to "decline_bench_press",
        "Bench Press (Dumbbell)" to "db_bench_press", "Incline Bench Press (Dumbbell)" to "db_incline_press",
        "Chest Fly (Dumbbell)" to "db_fly", "Dumbbell Fly" to "db_fly", "Cable Crossover" to "cable_crossover", "Cable Fly Crossovers" to "cable_crossover",
        "Butterfly (Pec Deck)" to "pec_deck", "Pec Deck" to "pec_deck", "Chest Press (Machine)" to "machine_chest_press",
        "Push Up" to "push_up", "Push Ups" to "push_up", "Chest Dip" to "dips", "Dip" to "dips", "Triceps Dip" to "dips",
        "Deadlift" to "deadlift", "Deadlift (Barbell)" to "deadlift", "Bent Over Row" to "barbell_row", "Bent Over Row (Barbell)" to "barbell_row",
        "Dumbbell Row" to "db_row", "Bent Over One Arm Row (Dumbbell)" to "db_row", "Pendlay Row (Barbell)" to "pendlay_row",
        "T Bar Row" to "t_bar_row", "Seated Cable Row" to "seated_cable_row", "Seated Row (Cable)" to "seated_cable_row",
        "Seated Row (Machine)" to "chest_supported_row", "Chest Supported Row (Machine)" to "chest_supported_row", "Iso-Lateral Row (Machine)" to "chest_supported_row",
        "Lat Pulldown" to "lat_pulldown", "Lat Pulldown (Cable)" to "lat_pulldown", "Pull Up" to "pull_up", "Chin Up" to "chin_up",
        "Straight Arm Pulldown" to "straight_arm_pulldown", "Back Extension" to "hyperextension", "Hyperextension" to "hyperextension",
        "Overhead Press" to "overhead_press", "Overhead Press (Barbell)" to "overhead_press", "Strict Military Press (Barbell)" to "overhead_press",
        "Shoulder Press (Dumbbell)" to "db_shoulder_press", "Seated Overhead Press (Dumbbell)" to "db_shoulder_press", "Arnold Press (Dumbbell)" to "arnold_press",
        "Lateral Raise" to "lateral_raise", "Lateral Raise (Dumbbell)" to "lateral_raise", "Lateral Raise (Cable)" to "cable_lateral_raise",
        "Front Raise (Dumbbell)" to "front_raise", "Rear Delt Reverse Fly (Dumbbell)" to "rear_delt_fly", "Reverse Fly (Dumbbell)" to "rear_delt_fly",
        "Face Pull" to "face_pull", "Face Pull (Cable)" to "face_pull", "Upright Row (Barbell)" to "upright_row",
        // «Shrug (Barbell)» no: el de la biblioteca es con mancuernas (se importaría como el peso de cada una)
        "Shrug (Dumbbell)" to "shrug",
        "Bicep Curl (Barbell)" to "barbell_curl", "Curl (Barbell)" to "barbell_curl", "Bicep Curl (Dumbbell)" to "db_curl", "Curl (Dumbbell)" to "db_curl",
        "Hammer Curl (Dumbbell)" to "hammer_curl", "Preacher Curl (Barbell)" to "preacher_curl", "Preacher Curl (Machine)" to "machine_preacher_curl", "Preacher Curl (Cable)" to "cable_preacher_curl", "Bicep Curl (Cable)" to "cable_curl",
        "Incline Curl (Dumbbell)" to "incline_db_curl", "Bench Press - Close Grip (Barbell)" to "close_grip_bench", "Close Grip Bench Press" to "close_grip_bench",
        "Skullcrusher (Barbell)" to "skull_crusher", "Lying Triceps Extension (Barbell)" to "skull_crusher",
        "Triceps Pushdown" to "triceps_pushdown", "Triceps Pushdown (Cable - Straight Bar)" to "triceps_pushdown", "Triceps Rope Pushdown" to "rope_pushdown",
        "Overhead Triceps Extension (Dumbbell)" to "overhead_triceps_ext", "Triceps Extension (Dumbbell)" to "overhead_triceps_ext", "Wrist Curl (Dumbbell)" to "wrist_curl",
        "Squat" to "squat", "Squat (Barbell)" to "squat", "Full Squat" to "squat", "Front Squat" to "front_squat", "Front Squat (Barbell)" to "front_squat",
        "Squat (Smith Machine)" to "smith_squat", "Goblet Squat" to "goblet_squat", "Goblet Squat (Kettlebell)" to "goblet_squat",
        "Hack Squat" to "hack_squat", "Hack Squat (Machine)" to "hack_squat", "Leg Press" to "leg_press", "Leg Press (Machine)" to "leg_press",
        "Bulgarian Split Squat" to "bulgarian_split_squat", "Lunge (Dumbbell)" to "lunge", "Lunge" to "lunge", "Walking Lunge (Dumbbell)" to "lunge",
        "Leg Extension (Machine)" to "leg_extension", "Leg Extension" to "leg_extension",
        "Romanian Deadlift" to "romanian_deadlift", "Romanian Deadlift (Barbell)" to "romanian_deadlift",
        "Lying Leg Curl (Machine)" to "leg_curl", "Leg Curl" to "leg_curl", "Seated Leg Curl (Machine)" to "seated_leg_curl", "Leg Curl (Cable)" to "cable_leg_curl", "Cable Leg Curl" to "cable_leg_curl",
        "Hip Thrust" to "hip_thrust", "Hip Thrust (Barbell)" to "hip_thrust", "Glute Kickback (Cable)" to "glute_kickback",
        "Hip Abduction (Machine)" to "hip_abduction", "Hip Adduction (Machine)" to "hip_adduction", "Standing Calf Raise" to "standing_calf_raise", "Standing Calf Raise (Machine)" to "standing_calf_raise",
        "Seated Calf Raise" to "seated_calf_raise", "Seated Calf Raise (Machine)" to "seated_calf_raise",
        "Plank" to "plank", "Crunch" to "crunch", "Hanging Leg Raise" to "hanging_leg_raise", "Cable Crunch" to "cable_crunch",
        "Crunch (Machine)" to "machine_crunch", "Seated Crunch (Machine)" to "machine_crunch", "Ab Crunch Machine" to "machine_crunch",
        "Ab Wheel" to "ab_wheel", "Russian Twist" to "russian_twist", "Kettlebell Swing" to "kb_swing",
        "Clean and Press" to "clean_and_press", "Farmers Walk" to "farmers_walk", "Burpee" to "burpee",
        "Running" to "running", "Walking" to "walking", "Cycling" to "cycling",
        "Treadmill" to "treadmill", "Elliptical Trainer" to "elliptical", "Elliptical" to "elliptical",
        "Spinning" to "stationary_bike", "Cycling (Indoor)" to "stationary_bike", "Stationary Bike" to "stationary_bike",
        "Rowing Machine" to "rowing_machine", "Rowing (Machine)" to "rowing_machine", "Stair Machine" to "stair_climber",
        "Stair Climber" to "stair_climber", "Jump Rope" to "jump_rope",
        "Decline Bench Press (Dumbbell)" to "db_decline_press", "Incline Chest Fly (Dumbbell)" to "db_incline_fly", "Decline Chest Fly (Dumbbell)" to "db_decline_fly",
        "Incline Chest Press (Machine)" to "machine_incline_press", "Decline Chest Press (Machine)" to "machine_decline_press",
        "Bench Press (Smith Machine)" to "smith_bench_press", "Incline Bench Press (Smith Machine)" to "smith_incline_press", "Decline Bench Press (Smith Machine)" to "smith_decline_press",
        "Behind the Back Curl (Cable)" to "bayesian_curl", "Bayesian Curl (Cable)" to "bayesian_curl",
        "Bench Press - Close Grip (Smith Machine)" to "smith_close_grip_bench", "Close Grip Bench Press (Smith Machine)" to "smith_close_grip_bench",
        "Shoulder Press (Machine)" to "machine_shoulder_press", "Seated Shoulder Press (Machine)" to "machine_shoulder_press", "Lateral Raise (Machine)" to "machine_lateral_raise",
        "Rear Delt Reverse Fly (Machine)" to "reverse_pec_deck", "Reverse Fly (Machine)" to "reverse_pec_deck",
        "EZ Bar Biceps Curl" to "ez_bar_curl", "Triceps Pushdown (Cable - Rope)" to "rope_pushdown", "Overhead Triceps Extension (Cable)" to "cable_overhead_triceps_ext",
        "Hip Thrust (Machine)" to "machine_hip_thrust", "Lying Leg Raise" to "lying_leg_raise",
    )

    fun byId(id: String): Exercise? = byId[id]

    /** Nombre para mostrar según el idioma ("en" o cualquier otro = español). Los personalizados no se traducen. */
    fun displayName(exercise: Exercise, language: String): String =
        if (language == "en" && !exercise.isCustom) englishNames[exercise.id] ?: exercise.name else exercise.name

    /** Búsqueda sin tildes ni mayúsculas, filtrando por músculo y equipo. */
    fun search(
        exercises: List<Exercise>,
        query: String,
        muscle: MuscleGroup? = null,
        equipment: Equipment? = null,
        nameOf: (Exercise) -> String = { it.name },
    ): List<Exercise> {
        val q = query.normalized()
        return exercises
            .filter { muscle == null || it.primaryMuscle == muscle || muscle in it.secondaryMuscles }
            .filter { equipment == null || it.equipment == equipment }
            .filter { ex ->
                // Cualquiera de sus nombres (el de la app, el guardado y en inglés y español): lo que no se encuentra
                // tampoco se puede crear con ese nombre
                val names by lazy { listOf(nameOf(ex), ex.name, displayName(ex, "en"), displayName(ex, "es")).map { it.normalized() }.distinct() }
                q.isBlank() ||
                    q.split(' ').all { token -> names.any { it.contains(token) } } ||
                    // Un sinónimo vale si contiene lo buscado o todas sus palabras («remo con barra» ya no saca el
                    // remo ergómetro por «remo»)
                    // y «rdl mancuernas» sí saca el peso muerto rumano con mancuernas: cada palabra en el nombre o el sinónimo)
                    synonyms[ex.id].orEmpty().any { syn ->
                        syn.normalized().let { s -> s.contains(q) || q.split(' ').all { token -> s.contains(token) || nameOf(ex).normalized().contains(token) } }
                    }
            }
            .sortedWith(compareBy({ !nameOf(it).normalized().startsWith(q) }, { nameOf(it) }))
    }

    internal fun String.normalized(): String =
        Normalizer.normalize(lowercase().trim(), Normalizer.Form.NFD).replace(MARKS, "")

    /** Compilada una vez: la búsqueda la usa por cada ejercicio, palabra y sinónimo. */
    private val MARKS = Regex("\\p{Mn}+")
}
