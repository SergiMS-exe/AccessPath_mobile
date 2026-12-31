rootProject.name = "AccessPath"
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
    repositories {
        // Espejo opcional de Google Maven (lo exporta el flake de Nix si hace falta).
        System.getenv("ACCESSPATH_GOOGLE_MAVEN_MIRROR")?.trim()?.takeIf { it.isNotEmpty() }?.let { mirrorUrl ->
            maven {
                url = uri(mirrorUrl)
                mavenContent {
                    includeGroupAndSubgroups("androidx")
                    includeGroupAndSubgroups("com.android")
                    includeGroupAndSubgroups("com.google")
                }
            }
        }
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        // Espejo de Google de Maven Central: este responde 429 a veces a los ejecutores de CI.
        maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2/") }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        // Espejo opcional de Google Maven (lo exporta el flake de Nix si hace falta).
        System.getenv("ACCESSPATH_GOOGLE_MAVEN_MIRROR")?.trim()?.takeIf { it.isNotEmpty() }?.let { mirrorUrl ->
            maven {
                url = uri(mirrorUrl)
                mavenContent {
                    includeGroupAndSubgroups("androidx")
                    includeGroupAndSubgroups("com.android")
                    includeGroupAndSubgroups("com.google")
                }
            }
        }
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        // Espejo de Google de Maven Central: este responde 429 a veces a los ejecutores de CI.
        maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2/") }
        mavenCentral()
    }
}

include(":composeApp")