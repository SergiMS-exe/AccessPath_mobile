import com.codingfeline.buildkonfig.compiler.FieldSpec
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinxSerialization)
    alias(libs.plugins.buildkonfig)
}

// Lee local.properties una vez por build y expone API_BASE_URL al plugin buildkonfig.
// local.properties esta en .gitignore: cada desarrollador (y CI) define su
// propia API_BASE_URL localmente. La build falla si falta para evitar que se
// compile un APK apuntando a un dominio fantasma.
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

val apiBaseUrl: String = localProps.getProperty("API_BASE_URL")
    ?: error(
        "API_BASE_URL no definido en local.properties.\n" +
        "Anade una linea con este formato:\n" +
        "  API_BASE_URL=https://tu-dominio.example.com"
    )

buildkonfig {
    packageName = "org.s3m4su.accesspath"

    // API_BASE_URL es publico (se ve en el APK), pero no se hardcodea en este
    // fichero: vive solo en local.properties (gitignored) para que cada entorno
    // (dev local, CI, prod) defina el suyo sin modificar el repo.
    defaultConfigs {
        buildConfigField(FieldSpec.Type.STRING, "API_BASE_URL", apiBaseUrl)
    }

}

kotlin {
    androidTarget {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_11)
        }
    }

    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "ComposeApp"
            isStatic = true
        }
    }

    sourceSets {
        androidMain.dependencies {
            implementation(libs.compose.ui.tooling.preview)
            implementation(libs.androidx.activity.compose)
            implementation(libs.maplibre.android)
            implementation(libs.play.services.location)
            implementation(libs.ktor.client.okhttp)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.material.icons.extended)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.client.serialization.json)
            implementation(libs.ktor.client.logging)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.multiplatform.settings)
            implementation(libs.ktor.client.auth)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.turbine)
            implementation(libs.ktor.client.mock)
            implementation(libs.compose.ui.test)
        }
    }

    // Tests unitarios Android (JUnit + Compose UI test + Espresso). Las deps
    // para androidTest (instrumentados, e2e) van via androidTestImplementation
    // en el bloque `dependencies { }` de abajo, porque AGP no expone el source
    // set `androidTest` al DSL de Kotlin Multiplatform.
    sourceSets {
        androidUnitTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlin.test.junit)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.compose.ui.test.junit4.android)
            implementation(libs.androidx.testExt.junit)
            implementation(libs.androidx.espresso.core)
        }
        // androidInstrumentedTest (KMP v2) depende de commonTest para ver
        // FakeSettings, testHttpClient, Fixtures. Es el source set que la nueva
        // layout asocia al directorio src/androidInstrumentedTest/ (antes
        // llamado androidTest).
        getByName("androidInstrumentedTest").dependsOn(getByName("commonTest"))
    }
}

android {
    namespace = "org.s3m4su.accesspath"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "org.s3m4su.accesspath"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0"

    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    // Firma del release: se toma de local.properties (gitignored) para no
    // hardcodear credenciales ni usar la debug keystore en produccion.
    // Propiedades esperadas: RELEASE_STORE_FILE, RELEASE_STORE_PASSWORD,
    // RELEASE_KEY_ALIAS, RELEASE_KEY_PASSWORD. Si no existen, assembleRelease
    // genera un APK sin firmar (no publicable, pero la build no se rompe).
    val releaseStorePath: String? = localProps.getProperty("RELEASE_STORE_FILE")
    signingConfigs {
        if (!releaseStorePath.isNullOrBlank()) {
            create("release") {
                storeFile = rootProject.file(releaseStorePath)
                storePassword = localProps.getProperty("RELEASE_STORE_PASSWORD")
                keyAlias = localProps.getProperty("RELEASE_KEY_ALIAS")
                keyPassword = localProps.getProperty("RELEASE_KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        getByName("release") {
            // R8 ofusca y elimina codigo no usado; tambien reduce recursos.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    debugImplementation(libs.compose.ui.tooling)

    androidTestImplementation(libs.kotlin.test)
    androidTestImplementation(libs.kotlin.test.junit)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.compose.ui.test.junit4.android)
    androidTestImplementation(libs.androidx.testExt.junit)
    androidTestImplementation(libs.androidx.test.rules)
    androidTestImplementation(libs.androidx.espresso.core)
}

