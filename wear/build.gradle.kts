import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
    alias(libs.plugins.roborazzi)
}

// Firma de release: crea keystore.properties (no se sube a git) con storeFile, storePassword, keyAlias y keyPassword
val keystoreProps = Properties().apply {
    rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

android {
    namespace = "com.bestrong.wear"
    compileSdk = 37

    defaultConfig {
        // Mismo applicationId que el móvil: requisito de la Wearable Data Layer
        applicationId = "com.copidev.bestrong"
        minSdk = 30 // Wear OS 3+ (Galaxy Watch Ultra usa Wear OS 5)
        targetSdk = 36
        // Play exige un versionCode distinto en cada bundle de la app: el del reloj va en su propio rango
        versionCode = 100_000 + (System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1)
        versionName = "0.2.0" + (System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull()?.let { ".$it" } ?: "")
    }
    signingConfigs {
        if (keystoreProps.isNotEmpty()) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }
    buildTypes {
        release {
            // Sin keystore: firma de depuración solo si se pide (-PsignWithDebug=true), para releases de prueba en GitHub
            signingConfig = signingConfigs.findByName("release")
                ?: if (providers.gradleProperty("signWithDebug").orNull == "true") signingConfigs.getByName("debug") else null
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    buildFeatures { compose = true }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
                // El Android de los tests lo descarga Robolectric en cada ejecución de la CI: desde Maven Central
                // fallaba a veces con 429 (demasiadas peticiones) y caían todos los tests. El espejo oficial de
                // Maven Central de Google sirve los mismos archivos sin ese límite. Solo afecta a los tests.
                it.systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2")
                // Robolectric + capturas a pantalla completa consumen mucha memoria
                it.maxHeapSize = "3g"
                // En la CI se ve qué prueba empieza y cuál falla (si una se cuelga, es la última «STARTED»)
                it.testLogging {
                    events("started", "passed", "failed", "skipped")
                    exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
                }
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":core"))
    implementation(project(":designsystem"))
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.service)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.wear.compose.material3)
    implementation(libs.wear.compose.foundation)
    implementation(libs.wear.compose.navigation)
    implementation(libs.wear.tiles)
    implementation(libs.wear.protolayout)
    implementation(libs.wear.protolayout.material)
    implementation(libs.wear.ongoing)
    implementation(libs.wear.remote.interactions)
    implementation(libs.wear.ambient)
    implementation(libs.wear.complications.data.source.ktx)
    implementation(libs.health.services)
    implementation(libs.play.services.wearable)
    implementation(libs.guava)
    // play-services-wearable arrastra un Fragment antiguo; la API de ActivityResult necesita >= 1.3
    implementation(libs.androidx.fragment)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.kotlinx.coroutines.guava)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.androidx.test.ext.junit)
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        // Anotaciones de Hilt en parámetros del constructor: aplicarlas también a la propiedad (KT-73255)
        freeCompilerArgs.add("-Xannotation-default-target=param-property")
    }
}
