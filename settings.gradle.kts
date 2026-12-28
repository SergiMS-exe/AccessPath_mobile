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
        mavenCentral()
    }
}

include(":composeApp")