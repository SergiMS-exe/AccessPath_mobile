import com.codingfeline.buildkonfig.compiler.FieldSpec
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Base64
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

// URL de apoyo al proyecto: variable de entorno o local.properties (vacio = ocultar).
val buyMeACoffeeUrl: String = System.getenv("BUY_ME_A_COFFEE_URL")
    ?: localProps.getProperty("BUY_ME_A_COFFEE_URL")
    ?: ""

// Firma de release: variables de entorno (CI), composeApp/signing.properties
// o las claves historicas RELEASE_* de local.properties.
val signingProps: Properties = Properties().apply {
    val f = file("signing.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

buildkonfig {
    packageName = "org.s3m4su.accesspath"

    // API_BASE_URL es publico (se ve en el APK), pero no se hardcodea en este
    // fichero: vive solo en local.properties (gitignored) para que cada entorno
    // (dev local, CI, prod) defina el suyo sin modificar el repo.
    defaultConfigs {
        buildConfigField(FieldSpec.Type.STRING, "API_BASE_URL", apiBaseUrl)
        buildConfigField(FieldSpec.Type.STRING, "BUY_ME_A_COFFEE_URL", buyMeACoffeeUrl)
    }

}

// Clase Res generada para los recursos comunes (tipografia Instrument Sans).
compose.resources {
    publicResClass = false
    packageOfResClass = "org.s3m4su.accesspath.resources"
    generateResClass = always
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
            implementation(libs.coil.compose)
            implementation(libs.coil.network.ktor3)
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
        val versionCodeFromProps = (project.findProperty("versionCode") as String?)?.toIntOrNull()
        val versionNameFromProps = (project.findProperty("versionName") as String?)
        versionCode = versionCodeFromProps ?: 1
        versionName = versionNameFromProps ?: "1.0"

    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    // Firma del release: variables de entorno (CI), composeApp/signing.properties
    // (gitignored) o las claves historicas RELEASE_* de local.properties. Si no
    // existe configuracion, assembleRelease genera un APK sin firmar sin romper
    // la build.
    signingConfigs {
        create("release") {
            val envStore = System.getenv("SIGNING_STORE_FILE")
            val envStorePass = System.getenv("SIGNING_STORE_PASSWORD")
            val envAlias = System.getenv("SIGNING_KEY_ALIAS")
            val envKeyPass = System.getenv("SIGNING_KEY_PASSWORD")
            val envStoreBase64 = System.getenv("SIGNING_STORE_FILE_BASE64")

            if (!envStoreBase64.isNullOrBlank()) {
                val decoded = Base64.getDecoder().decode(envStoreBase64)
                val tmp = file("$buildDir/signing/release-keystore.jks")
                tmp.parentFile.mkdirs()
                tmp.outputStream().use { it.write(decoded) }
                storeFile = tmp
            } else if (!envStore.isNullOrBlank()) {
                storeFile = file(envStore)
            } else if (signingProps.getProperty("storeFile") != null) {
                storeFile = file(signingProps.getProperty("storeFile"))
            } else {
                val releaseStorePath = localProps.getProperty("RELEASE_STORE_FILE")
                if (!releaseStorePath.isNullOrBlank()) {
                    storeFile = rootProject.file(releaseStorePath)
                }
            }

            storePassword = envStorePass
                ?: signingProps.getProperty("storePassword")
                ?: localProps.getProperty("RELEASE_STORE_PASSWORD")
            keyAlias = envAlias
                ?: signingProps.getProperty("keyAlias")
                ?: localProps.getProperty("RELEASE_KEY_ALIAS")
            keyPassword = envKeyPass
                ?: signingProps.getProperty("keyPassword")
                ?: localProps.getProperty("RELEASE_KEY_PASSWORD")
        }
    }
    buildTypes {
        getByName("release") {
            signingConfig = signingConfigs.findByName("release")?.takeIf { cfg ->
                cfg.storeFile != null && !cfg.storePassword.isNullOrBlank() &&
                    !cfg.keyAlias.isNullOrBlank() && !cfg.keyPassword.isNullOrBlank()
            }
            // Solo moviles ARM: las librerias x86 del mapa son para emuladores
            // y doblaban el tamano del APK. La build debug las incluye todas.
            ndk {
                abiFilters += listOf("arm64-v8a", "armeabi-v7a")
            }
            // R8 ofusca y elimina codigo no usado; tambien reduce recursos.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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

