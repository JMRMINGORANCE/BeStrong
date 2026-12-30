package com.bestrong.mobile.ui

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.bestrong.mobile.BuildConfig
import com.bestrong.mobile.LaunchRequest
import com.bestrong.mobile.data.SettingsStore
import com.bestrong.mobile.data.UserSettings
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.AppInfo
import com.bestrong.mobile.ui.components.LocalAppInfo
import com.bestrong.mobile.ui.components.LocalBodyUnit
import com.bestrong.mobile.ui.components.LocalSetColumns
import com.bestrong.mobile.ui.components.LocalWeightUnit
import com.bestrong.mobile.ui.components.SetColumns
import com.bestrong.mobile.ui.exercises.ExerciseDetailScreen
import com.bestrong.mobile.ui.exercises.ExerciseLibraryScreen
import com.bestrong.mobile.ui.exercises.ExercisePickerScreen
import com.bestrong.mobile.ui.exercises.ExercisesViewModel
import com.bestrong.mobile.ui.help.LocalTips
import com.bestrong.mobile.ui.help.Tips
import com.bestrong.mobile.ui.help.TutorialDialog
import com.bestrong.mobile.ui.help.WhatsNewDialog
import com.bestrong.mobile.ui.history.HistoryScreen
import com.bestrong.mobile.ui.history.HistoryViewModel
import com.bestrong.mobile.ui.history.ProgressSegment
import com.bestrong.mobile.ui.home.HomeScreen
import com.bestrong.mobile.ui.home.HomeViewModel
import com.bestrong.mobile.ui.profile.BodySection
import com.bestrong.mobile.ui.profile.MeasurementsScreen
import com.bestrong.mobile.ui.profile.OnboardingPermissionsDialog
import com.bestrong.mobile.ui.profile.ProfileScreen
import com.bestrong.mobile.ui.profile.ProfileViewModel
import com.bestrong.mobile.ui.profile.StrengthSection
import com.bestrong.mobile.ui.routines.RoutineEditorScreen
import com.bestrong.mobile.ui.routines.RoutineEditorViewModel
import com.bestrong.mobile.ui.workout.ActiveWorkoutScreen
import com.bestrong.mobile.ui.workout.ActiveWorkoutViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

enum class TopLevel(val route: String, @StringRes val label: Int, val icon: ImageVector) {
    TRAIN("train", R.string.nav_today, Icons.Default.Bolt),
    HISTORY("history", R.string.nav_progress, Icons.Default.BarChart),

    /** Comida (rediseño Bento): con su sitio en el menú en vez de ir dentro de Progreso. */
    FOOD("food", R.string.propuesta11_segment, Icons.Default.Restaurant),
    EXERCISES("exercises", R.string.nav_library, Icons.Default.Layers),

    /** Ideas: el buzón de propuestas a mano, con un punto si el equipo ha respondido. */
    IDEAS("ideas", R.string.nav_ideas, Icons.Default.Lightbulb),
}

private object Routes {
    const val WORKOUT = "workout"
    const val PICKER = "picker"
    const val ROUTINE = "routine?id={id}"
    const val EXERCISE = "exercise/{id}"
    const val MEASUREMENTS = "measurements"
    const val PICKED = "picked_exercises"
    const val PICKED_SUPERSET = "picked_superset"
    const val EXISTING = "picker_existing"
    const val SEARCH = "search"

    /** Tú (récords, medidas, ajustes y comunidad): se abre desde el avatar de cualquier pestaña. */
    const val PROFILE = "profile"

    /** Compartir tu perfil, Amigos y el perfil de un amigo (también desde un enlace bestrong://profile). */
    const val SOCIAL = "social?page={page}&link={link}"
    fun social(page: String, link: String? = null) = "social?page=$page" + link?.let { "&link=" + android.net.Uri.encode(it) }.orEmpty()
    fun routine(id: String?) = if (id == null) "routine" else "routine?id=$id"
    fun exercise(id: String) = "exercise/$id"
}

/** Estado global de la app que necesita la raíz de la UI (unidad de peso). */
@HiltViewModel
class AppViewModel @Inject constructor(private val settingsStore: SettingsStore) : ViewModel() {
    val settings: StateFlow<UserSettings> = settingsStore.settings
    fun update(block: (UserSettings) -> UserSettings) = settingsStore.update(block)
}

/** En las pruebas de interfaz (Robolectric) no se muestran tutorial ni novedades. */
private val isRobolectric = android.os.Build.FINGERPRINT == "robolectric"

/**
 * NavigationSuiteScaffold muestra barra inferior con el Fold plegado y navigation rail
 * desplegado. Se oculta en pantallas de foco (entrenamiento, editor, selector).
 */
@Composable
fun BeStrongApp(launchRequest: StateFlow<LaunchRequest?>, onLaunchHandled: () -> Unit) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val topLevel = TopLevel.entries.firstOrNull { it.route == route }
    val home: HomeViewModel = hiltViewModel()
    val appVm: AppViewModel = hiltViewModel()
    val settings by appVm.settings.collectAsStateWithLifecycle()
    val request by launchRequest.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    val unreadReplies by remember { com.bestrong.mobile.community.ProposalsInbox.unread(context) }.collectAsStateWithLifecycle()

    // Buzón de ideas, que se puede abrir desde cualquier pantalla (pestaña Ideas, fin del entreno, pantallas vacías…)
    var proposalRequest by remember { mutableStateOf<com.bestrong.mobile.community.ProposalRequest?>(null) }
    proposalRequest?.let { r ->
        com.bestrong.mobile.ui.profile.ProposalsDialog(initialTab = r.tab, initialCategory = r.category, initialTitle = r.title) { proposalRequest = null }
    }

    // Tras la bienvenida del primer arranque, los permisos (notificaciones y Health Connect) en una pantalla
    var askPermissions by rememberSaveable { mutableStateOf(false) }
    // …y después, elegir el estilo visual (se ve al momento; se cambia luego en Ajustes → Apariencia)
    var askStyle by rememberSaveable { mutableStateOf(false) }
    if (askPermissions) OnboardingPermissionsDialog(hiltViewModel<ProfileViewModel>(), onDone = { askPermissions = false; askStyle = true })
    if (askStyle) com.bestrong.mobile.ui.profile.OnboardingStyleDialog(hiltViewModel<ProfileViewModel>(), onDone = { askStyle = false })

    // «Ya tengo copia de seguridad» en la bienvenida: sigue montado hasta acabar aunque la copia ya marque la bienvenida
    // como vista, y al restaurar bien la da por hecha (sin novedades) y sigue con los permisos
    var welcomeRestore by rememberSaveable { mutableStateOf(false) }
    val restoreBackup = if (!isRobolectric && (!settings.tutorialDone || welcomeRestore)) {
        com.bestrong.mobile.ui.profile.rememberOnboardingRestore(hiltViewModel<ProfileViewModel>()) {
            welcomeRestore = false
            appVm.update { it.copy(tutorialDone = true, lastSeenVersion = BuildConfig.VERSION_CODE) }
            askPermissions = true
        }
    } else {
        null
    }

    // Tutorial la primera vez; novedades una vez tras cada actualización
    if (!isRobolectric) {
        if (!settings.tutorialDone) {
            // Los gimnasios de serie se crean con nombre en español: se traducen al terminar la bienvenida
            val gymName = stringResource(R.string.gym_default_gym)
            val homeName = stringResource(R.string.gym_default_home)
            TutorialDialog(
                onDone = {
                    appVm.update { it.copy(tutorialDone = true, lastSeenVersion = BuildConfig.VERSION_CODE) }
                    askPermissions = true
                },
                // En EE. UU. (y Liberia, Myanmar) se entrena en libras: la opción marcada de partida
                unit = if (androidx.compose.ui.platform.LocalConfiguration.current.locales[0].country in POUND_COUNTRIES) com.bestrong.core.util.WeightUnit.LB else settings.unit,
                weeklyGoal = settings.weeklyGoal,
                onSetup = { unit, goal, home, training ->
                    appVm.update { s ->
                        s.copy(unit = unit, weeklyGoal = goal, trainingGoal = training, pendingBuilder = true).trainingAt(home).let { t ->
                            t.copy(
                                gyms = t.gyms.map { g ->
                                    when (g.name) {
                                        "Gimnasio" -> g.copy(name = gymName)
                                        "Casa" -> g.copy(name = homeName)
                                        else -> g
                                    }
                                },
                            )
                        }
                    }
                },
                atHome = com.bestrong.core.model.Equipment.BARBELL !in settings.activeGym.equipment,
                trainingGoal = settings.trainingGoal,
                sex = settings.sex,
                onSex = { sex -> appVm.update { it.copy(sex = sex) } },
                onRestore = { welcomeRestore = true; restoreBackup?.invoke() },
            )
        } else if (settings.lastSeenVersion < BuildConfig.VERSION_CODE) {
            WhatsNewDialog(onPropose = { proposalRequest = com.bestrong.mobile.community.ProposalRequest() }) {
                appVm.update { it.copy(lastSeenVersion = BuildConfig.VERSION_CODE) }
            }
        }
    }

    // Peticiones desde la notificación del entreno o el widget
    LaunchedEffect(request) {
        // Si el entreno ya está en la pila (p. ej. debajo del selector de ejercicios), se vuelve a él en vez de
        // apilar otro: si no, Atrás llevaba al selector viejo y al terminar quedaba un entreno vacío en Entrenar
        val openWorkout = { if (!nav.popBackStack(Routes.WORKOUT, inclusive = false)) nav.navigate(Routes.WORKOUT) { launchSingleTop = true } }
        when (val r = request) {
            LaunchRequest.OpenWorkout -> openWorkout()
            LaunchRequest.StartEmpty -> home.startEmpty(openWorkout)
            is LaunchRequest.StartRoutine -> home.startRoutineById(r.routineId, openWorkout)
            is LaunchRequest.ImportRoutine -> home.importRoutineLink(r.link)
            is LaunchRequest.OpenProfile -> nav.navigate(Routes.social(com.bestrong.mobile.ui.profile.SocialPages.FRIENDS, r.link))
            is LaunchRequest.OpenMuscle -> nav.openMuscle(r.muscle)
            is LaunchRequest.OpenPastWorkout -> {
                nav.navigateTopLevel(TopLevel.HISTORY.route)
                nav.currentBackStackEntry?.savedStateHandle?.set(KEY_OPEN_WORKOUT, r.workoutId)
            }
            null -> return@LaunchedEffect
        }
        onLaunchHandled()
    }

    // Rutina por enlace o QR: se confirma antes de añadirla
    val pendingImport by home.pendingImport.collectAsStateWithLifecycle()
    pendingImport?.let { routine ->
        AlertDialog(
            onDismissRequest = home::dismissImport,
            title = { Text(stringResource(R.string.routine_import_confirm_title)) },
            text = { Text(pluralStringResource(R.plurals.routine_import_confirm_text, routine.exercises.size, routine.name, routine.exercises.size)) },
            confirmButton = { TextButton(onClick = { home.confirmImport() }) { Text(stringResource(R.string.action_import)) } },
            dismissButton = { TextButton(onClick = home::dismissImport) { Text(stringResource(R.string.action_cancel)) } },
        )
    }

    val layoutType = if (topLevel == null) {
        NavigationSuiteType.None
    } else {
        NavigationSuiteScaffoldDefaults.calculateFromAdaptiveInfo(currentWindowAdaptiveInfo())
    }

    CompositionLocalProvider(
        LocalWeightUnit provides settings.unit,
        com.bestrong.mobile.ui.components.LocalDumbbellTotal provides settings.dumbbellTotal,
        LocalBodyUnit provides (settings.bodyUnit ?: settings.unit),
        LocalSetColumns provides SetColumns(settings.showPreviousColumn, settings.showComparison),
        com.bestrong.mobile.community.LocalOpenProposals provides { r: com.bestrong.mobile.community.ProposalRequest -> proposalRequest = r },
        LocalAppInfo provides AppInfo(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE, BuildConfig.REPO_URL, BuildConfig.DONATION_URL),
        LocalTips provides Tips(settings.dismissedTips) { id ->
            // Al descartar uno, se olvidan los avisos con fecha que ya no pueden volver
            appVm.update { it.copy(dismissedTips = com.bestrong.core.util.DismissedTips.prune(it.dismissedTips + id, java.time.LocalDate.now())) }
        },
    ) {
        // Barra de navegación sobre una superficie algo más clara que el fondo y la pestaña activa en una
        // píldora del color de acento
        val scheme = androidx.compose.material3.MaterialTheme.colorScheme
        val itemColors = androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteDefaults.itemColors(
            navigationBarItemColors = androidx.compose.material3.NavigationBarItemDefaults.colors(
                indicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                selectedIconColor = scheme.primary,
                selectedTextColor = scheme.onSurface,
                unselectedIconColor = scheme.onSurfaceVariant,
                unselectedTextColor = scheme.onSurfaceVariant,
            ),
            navigationRailItemColors = androidx.compose.material3.NavigationRailItemDefaults.colors(
                indicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                selectedIconColor = scheme.primary,
                selectedTextColor = scheme.onSurface,
                unselectedIconColor = scheme.onSurfaceVariant,
                unselectedTextColor = scheme.onSurfaceVariant,
            ),
        )
        com.bestrong.mobile.ui.theme.ScreenBackdrop {
            // Con letra grande no caben las cinco etiquetas: solo la de la pestaña elegida
            val navLabels = androidx.compose.ui.platform.LocalDensity.current.fontScale <= 1.3f
            // En el móvil en vertical, la barra flotante de Bento; en pantallas anchas, el raíl lateral de siempre
            val floatingBar = layoutType == NavigationSuiteType.NavigationBar
            NavigationSuiteScaffold(
                layoutType = if (floatingBar) NavigationSuiteType.None else layoutType,
                navigationSuiteColors = androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteDefaults.colors(
                    navigationBarContainerColor = scheme.surfaceContainerLow,
                    navigationRailContainerColor = scheme.surfaceContainerLow,
                ),
                navigationSuiteItems = {
                    TopLevel.entries.forEach { dest ->
                        item(
                            colors = itemColors,
                            selected = dest == topLevel,
                            onClick = { nav.navigateTopLevel(dest.route) },
                            icon = {
                                // Punto en Ideas cuando el equipo ha respondido a una propuesta y aún no se ha visto
                                if (dest == TopLevel.IDEAS && unreadReplies) {
                                    val badge = stringResource(R.string.ideas_unread_badge)
                                    androidx.compose.material3.BadgedBox(badge = { androidx.compose.material3.Badge() }) {
                                        Icon(dest.icon, contentDescription = "${stringResource(dest.label)}, $badge")
                                    }
                                } else {
                                    Icon(dest.icon, contentDescription = stringResource(dest.label))
                                }
                            },
                            label = {
                                Text(
                                    stringResource(dest.label).let { if (com.bestrong.mobile.ui.theme.isAurora) it else it.uppercase() },
                                    fontFamily = com.bestrong.mobile.ui.theme.FigureFont,
                                    style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            alwaysShowLabel = navLabels,
                        )
                    }
                },
            ) {
                androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.fillMaxSize()) {
                    androidx.compose.foundation.layout.Box(
                        androidx.compose.ui.Modifier.weight(1f).fillMaxWidth().then(
                            // La barra ya deja el hueco de la barra del sistema: las pantallas no lo repiten
                            if (floatingBar) {
                                androidx.compose.ui.Modifier.consumeWindowInsets(WindowInsets.navigationBars)
                            } else {
                                androidx.compose.ui.Modifier
                            },
                        ),
                    ) {
                        NavHost(
                            nav,
                            startDestination = TopLevel.TRAIN.route,
                            // Entre pestañas, un fundido corto; al entrar en un detalle, desliza desde el lado
                            enterTransition = { navEnter(targetState.destination.route) },
                            exitTransition = { navExit(targetState.destination.route) },
                            popEnterTransition = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(NAV_FADE_MS)) },
                            popExitTransition = {
                                androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(NAV_FADE_MS)) +
                                    androidx.compose.animation.slideOutHorizontally(androidx.compose.animation.core.tween(NAV_SLIDE_MS)) { it / NAV_SLIDE_FRACTION }
                            },
                        ) {
                            composable(TopLevel.TRAIN.route) {
                                HomeScreen(
                                    vm = home,
                                    onOpenWorkout = { nav.navigate(Routes.WORKOUT) { launchSingleTop = true } },
                                    // Un doble toque no abre dos editores (el de debajo pisaría lo guardado en el de arriba)
                                    onEditRoutine = { if (entry?.destination?.route == TopLevel.TRAIN.route) nav.navigate(Routes.routine(it)) { launchSingleTop = true } },
                                    onOpenSearch = { nav.navigate(Routes.SEARCH) { launchSingleTop = true } },
                                    onOpenProfile = { nav.navigate(Routes.PROFILE) { launchSingleTop = true } },
                                )
                            }
                            composable(TopLevel.HISTORY.route) { historyEntry ->
                                // Desde la búsqueda: abre ese entreno
                                val openId by historyEntry.savedStateHandle.getStateFlow<String?>(KEY_OPEN_WORKOUT, null).collectAsStateWithLifecycle()
                                HistoryScreen(
                                    hiltViewModel<HistoryViewModel>(),
                                    onWorkoutStarted = { nav.navigate(Routes.WORKOUT) { launchSingleTop = true } },
                                    onGoTrain = { nav.navigateTopLevel(TopLevel.TRAIN.route) },
                                    openWorkoutId = openId,
                                    onWorkoutOpened = { historyEntry.savedStateHandle[KEY_OPEN_WORKOUT] = null },
                                    onOpenProfile = { nav.navigate(Routes.PROFILE) { launchSingleTop = true } },
                                    // Progreso: junto al historial, el cuerpo (medidas) y la fuerza (récords y estadísticas)
                                    otherSegments = progressSegments(
                                        onOpenMeasurements = { nav.navigate(Routes.MEASUREMENTS) { launchSingleTop = true } },
                                        onOpenExercise = { nav.navigate(Routes.exercise(it)) { launchSingleTop = true } },
                                        onGoTrain = { nav.navigateTopLevel(TopLevel.TRAIN.route) },
                                    ),
                                )
                            }
                            composable(TopLevel.FOOD.route) {
                                com.bestrong.mobile.ui.profile.FoodScreen(
                                    hiltViewModel<com.bestrong.mobile.ui.profile.NutritionViewModel>(),
                                    hiltViewModel<ProfileViewModel>(),
                                    onOpenProfile = { nav.navigate(Routes.PROFILE) { launchSingleTop = true } },
                                )
                            }
                            composable(TopLevel.IDEAS.route) {
                                com.bestrong.mobile.ui.profile.IdeasScreen(onOpenProfile = { nav.navigate(Routes.PROFILE) { launchSingleTop = true } })
                            }
                            composable(Routes.SEARCH) {
                                com.bestrong.mobile.ui.home.UniversalSearchScreen(
                                    vm = home,
                                    onBack = { nav.popBackStack() },
                                    onOpenWorkout = {
                                        nav.popBackStack(Routes.SEARCH, inclusive = true)
                                        nav.navigate(Routes.WORKOUT) { launchSingleTop = true }
                                    },
                                    onEditRoutine = { nav.navigate(Routes.routine(it)) { launchSingleTop = true } },
                                    onOpenExercise = { nav.navigate(Routes.exercise(it)) { launchSingleTop = true } },
                                    onOpenPastWorkout = { id ->
                                        nav.popBackStack(Routes.SEARCH, inclusive = true)
                                        nav.navigateTopLevel(TopLevel.HISTORY.route)
                                        nav.currentBackStackEntry?.savedStateHandle?.set(KEY_OPEN_WORKOUT, id)
                                    },
                                    onOpenSettings = { page ->
                                        nav.popBackStack(Routes.SEARCH, inclusive = true)
                                        nav.navigate(Routes.PROFILE) { launchSingleTop = true }
                                        nav.currentBackStackEntry?.savedStateHandle?.set(KEY_OPEN_SETTINGS, page)
                                    },
                                )
                            }
                            composable(TopLevel.EXERCISES.route) { entry ->
                                val exercisesVm = hiltViewModel<ExercisesViewModel>()
                                // Desde Inicio («vas corto de espalda»): la biblioteca se abre filtrada por ese músculo
                                val muscle by entry.savedStateHandle.getStateFlow<String?>(KEY_MUSCLE_FILTER, null).collectAsStateWithLifecycle()
                                LaunchedEffect(muscle) {
                                    muscle?.let { exercisesVm.showMuscle(it) }
                                    entry.savedStateHandle[KEY_MUSCLE_FILTER] = null
                                }
                                ExerciseLibraryScreen(
                                    exercisesVm,
                                    onOpenProfile = { nav.navigate(Routes.PROFILE) { launchSingleTop = true } },
                                    onEditRoutine = { nav.navigate(Routes.routine(it)) { launchSingleTop = true } },
                                    // Los programas viven en Entrenar: se va allí y se abren
                                    programs = com.bestrong.mobile.ui.exercises.ProgramActions(
                                        onReady = { home.openPrograms(com.bestrong.mobile.ui.home.PROGRAMS_READY); nav.navigateTopLevel(TopLevel.TRAIN.route) },
                                        onCreate = { home.openPrograms(com.bestrong.mobile.ui.home.PROGRAMS_CREATE); nav.navigateTopLevel(TopLevel.TRAIN.route) },
                                    ),
                                )
                            }
                            composable(Routes.PROFILE) { profileEntry ->
                                val openPage by profileEntry.savedStateHandle.getStateFlow<String?>(KEY_OPEN_SETTINGS, null).collectAsStateWithLifecycle()
                                CompositionLocalProvider(com.bestrong.mobile.ui.profile.LocalOpenSocial provides { page -> nav.navigate(Routes.social(page)) { launchSingleTop = true } }) {
                                    ProfileScreen(
                                        openSettingsPage = openPage,
                                        onSettingsPageOpened = { profileEntry.savedStateHandle[KEY_OPEN_SETTINGS] = null },
                                        vm = hiltViewModel<ProfileViewModel>(),
                                        onOpenMeasurements = { nav.navigate(Routes.MEASUREMENTS) { launchSingleTop = true } },
                                        onOpenExercise = { nav.navigate(Routes.exercise(it)) { launchSingleTop = true } },
                                        onBack = { nav.popBackStack() },
                                    )
                                }
                            }
                            composable(
                                Routes.SOCIAL,
                                arguments = listOf(
                                    navArgument("page") { type = NavType.StringType; defaultValue = com.bestrong.mobile.ui.profile.SocialPages.FRIENDS },
                                    navArgument("link") { type = NavType.StringType; nullable = true },
                                ),
                            ) { socialEntry ->
                                com.bestrong.mobile.ui.profile.SocialScreen(
                                    vm = hiltViewModel(),
                                    page = socialEntry.arguments?.getString("page") ?: com.bestrong.mobile.ui.profile.SocialPages.FRIENDS,
                                    link = socialEntry.arguments?.getString("link"),
                                    onBack = { nav.popBackStack() },
                                    onStartRoutine = { routine -> home.startRoutine(routine) { nav.navigate(Routes.WORKOUT) { launchSingleTop = true } } },
                                )
                            }
                            composable(Routes.WORKOUT) { backStackEntry ->
                                // Ligado a la Activity: el temporizador de descanso sigue al minimizar el entrenamiento
                                val activity = LocalActivity.current as ComponentActivity
                                val vm = hiltViewModel<ActiveWorkoutViewModel>(viewModelStoreOwner = activity)
                                val picked by backStackEntry.savedStateHandle.getStateFlow<ArrayList<String>?>(Routes.PICKED, null).collectAsStateWithLifecycle()
                                LaunchedEffect(picked) {
                                    picked?.let {
                                        vm.addExercises(it, backStackEntry.savedStateHandle.remove<Boolean>(Routes.PICKED_SUPERSET) == true)
                                        backStackEntry.savedStateHandle[Routes.PICKED] = null
                                    }
                                }
                                ActiveWorkoutScreen(
                                    vm = vm,
                                    onAddExercises = {
                                        // El selector marca los que ya están (para no duplicar sin querer)
                                        backStackEntry.savedStateHandle[Routes.EXISTING] = ArrayList(vm.workout.value?.exercises?.map { it.exercise.id }.orEmpty())
                                        nav.navigate(Routes.PICKER)
                                    },
                                    onBack = { nav.popBackStack() },
                                    // Se quita antes la pantalla del entreno: si no, Entrenar la restauraba vacía («sin entreno»)
                                    onFinished = {
                                        nav.popBackStack(Routes.WORKOUT, inclusive = true)
                                        nav.navigateTopLevel(TopLevel.HISTORY.route)
                                    },
                                    // Vuelta a Inicio sin restaurar estado guardado (si no, reaparecería la pantalla del entreno vacía)
                                    onDiscarded = { if (!nav.popBackStack(TopLevel.TRAIN.route, inclusive = false)) nav.navigate(TopLevel.TRAIN.route) },
                                )
                            }
                            composable(Routes.PICKER) {
                                ExercisePickerScreen(
                                    vm = hiltViewModel<ExercisesViewModel>(),
                                    existing = remember { nav.previousBackStackEntry?.savedStateHandle?.get<ArrayList<String>>(Routes.EXISTING)?.toSet().orEmpty() },
                                    onBack = { nav.popBackStack() },
                                    onPicked = { ids, superset ->
                                        // Solo desde el selector visible: un segundo toque durante la animación cerraba también el editor
                                        if (nav.currentBackStackEntry?.destination?.route == Routes.PICKER) {
                                            // Antes que la lista: quien la recoge mira si van en superserie
                                            nav.previousBackStackEntry?.savedStateHandle?.set(Routes.PICKED_SUPERSET, superset)
                                            nav.previousBackStackEntry?.savedStateHandle?.set(Routes.PICKED, ArrayList(ids))
                                            nav.popBackStack()
                                        }
                                    },
                                )
                            }
                            composable(Routes.ROUTINE, arguments = listOf(navArgument("id") { type = NavType.StringType; nullable = true })) { backStackEntry ->
                                val id = backStackEntry.arguments?.getString("id")
                                val vm = hiltViewModel<RoutineEditorViewModel>()
                                val picked by backStackEntry.savedStateHandle.getStateFlow<ArrayList<String>?>(Routes.PICKED, null).collectAsStateWithLifecycle()
                                LaunchedEffect(picked) {
                                    picked?.let {
                                        vm.addExercises(it, backStackEntry.savedStateHandle.remove<Boolean>(Routes.PICKED_SUPERSET) == true)
                                        backStackEntry.savedStateHandle[Routes.PICKED] = null
                                    }
                                }
                                RoutineEditorScreen(
                                    vm,
                                    onAddExercises = {
                                        backStackEntry.savedStateHandle[Routes.EXISTING] = ArrayList(vm.routine.value.exercises.map { it.exercise.id })
                                        nav.navigate(Routes.PICKER)
                                    },
                                    onClose = { nav.popBackStack() },
                                )
                            }
                            composable(Routes.EXERCISE, arguments = listOf(navArgument("id") { type = NavType.StringType })) { backStackEntry ->
                                val id = backStackEntry.arguments?.getString("id").orEmpty()
                                ExerciseDetailScreen(hiltViewModel<ExercisesViewModel>(), id, onBack = { nav.popBackStack() })
                            }
                            composable(Routes.MEASUREMENTS) {
                                MeasurementsScreen(hiltViewModel<ProfileViewModel>(), onBack = { nav.popBackStack() })
                            }
                        }
                    }
                    if (floatingBar) FloatingNavBar(topLevel, unreadReplies, navLabels) { nav.navigateTopLevel(it.route) }
                }
            }
        }
    }
}

/** Cuerpo y Fuerza, los segmentos de Progreso que no son el historial (viven en :feature:profile). Comida va en su pestaña. */
@Composable
private fun progressSegments(onOpenMeasurements: () -> Unit, onOpenExercise: (String) -> Unit, onGoTrain: () -> Unit): List<ProgressSegment> {
    val profileVm = hiltViewModel<ProfileViewModel>()
    return listOf(
        ProgressSegment(stringResource(R.string.enf_prog_body)) { BodySection(profileVm, onOpenMeasurements) },
        ProgressSegment(stringResource(R.string.enf_prog_strength)) { StrengthSection(profileVm, onOpenExercise, onGoTrain, onOpenMeasurements) },
    )
}

private const val KEY_MUSCLE_FILTER = "muscle_filter"
private const val KEY_OPEN_WORKOUT = "open_workout"
private const val KEY_OPEN_SETTINGS = "open_settings"

/** Biblioteca filtrada por ese músculo (nombre del enum), desde Inicio o el widget. */
private fun NavHostController.openMuscle(muscle: String) {
    navigateTopLevel(TopLevel.EXERCISES.route)
    currentBackStackEntry?.savedStateHandle?.set(KEY_MUSCLE_FILTER, muscle)
}

private fun NavHostController.navigateTopLevel(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

private val POUND_COUNTRIES = setOf("US", "LR", "MM")

/** Duraciones de las transiciones (cortas: la app se usa con prisa) y cuánto se desplaza un detalle al entrar. */
private const val NAV_FADE_MS = 180
private const val NAV_SLIDE_MS = 260
private const val NAV_SLIDE_FRACTION = 6

private val TOP_LEVEL_ROUTES = TopLevel.entries.map { it.route }.toSet()

/** Al ir a una pestaña, fundido; a un detalle, fundido y un poco de desplazamiento desde la derecha. */
private fun navEnter(route: String?): androidx.compose.animation.EnterTransition {
    val fade = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(NAV_FADE_MS))
    return if (route in TOP_LEVEL_ROUTES) {
        fade
    } else {
        fade + androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.tween(NAV_SLIDE_MS)) { it / NAV_SLIDE_FRACTION }
    }
}

/** La pantalla que se va, solo se desvanece (sin que se mueva a la vez que la nueva). */
@Suppress("UNUSED_PARAMETER")
private fun navExit(route: String?): androidx.compose.animation.ExitTransition = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(NAV_FADE_MS))
