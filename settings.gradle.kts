pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // libVLC Android SDK is published here
        maven { url = uri("https://download.videolan.org/pub/maven/") }
        maven { url = uri("https://jitpack.io") }
    }
}

rootProject.name = "NovaPlayer"
include(":app")
