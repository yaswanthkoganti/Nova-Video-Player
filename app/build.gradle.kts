plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    // Compose compiler plugin for Kotlin 2.x (replaces composeOptions.kotlinCompilerExtensionVersion)
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.nova.player"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.nova.player"
        minSdk = 24
        targetSdk = 35
        versionCode = 4
        versionName = "0.4"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }

        // ABI splits for optimal native lib handling
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "**/okhttp3/**"
            excludes += "META-INF/*.kotlin_module"
        }

        jniLibs {
            useLegacyPackaging = true
            pickFirsts += listOf(
                "lib/arm64-v8a/libopenjp2.so",
                "lib/armeabi-v7a/libopenjp2.so",
                "lib/x86/libopenjp2.so",
                "lib/x86_64/libopenjp2.so"
            )
        }
    }
}

dependencies {
    // Compose BOM (manages versions of Compose libraries)
    val composeBom = platform("androidx.compose:compose-bom:${project.property("composeVersion")}")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    // Material 3 (Expressive alpha) + icons
    implementation("androidx.compose.material3:material3:${project.property("materialVersion")}")
    implementation("androidx.compose.material:material-icons-extended:1.7.6")

    // Activity & Navigation
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.navigation:navigation-compose:2.8.4")

    // Lifecycle
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.lifecycle:lifecycle-service:2.8.6")

    // Accompanist (system UI controller only; others removed as unused)
    implementation("com.google.accompanist:accompanist-systemuicontroller:0.36.0")

    // Media3 (ExoPlayer)
    val media3Version = project.property("media3Version") as String
    implementation("androidx.media3:media3-ui:$media3Version")
    implementation("androidx.media3:media3-exoplayer:$media3Version")
    implementation("androidx.media3:media3-exoplayer-hls:$media3Version")
    implementation("androidx.media3:media3-exoplayer-rtsp:$media3Version")
    implementation("androidx.media3:media3-common:$media3Version")
    implementation("androidx.media3:media3-effect:$media3Version")
    implementation("androidx.media3:media3-session:$media3Version")

    // libVLC (from videolan maven repo declared in settings.gradle.kts)
    implementation("org.videolan.android:libvlc-all:${project.property("libvlcVersion")}")

    // Room Database
    val roomVersion = project.property("roomVersion") as String
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")

    // DataStore
    implementation("androidx.datastore:datastore-preferences:1.1.1")

    // Coil for image loading (compose + video frame decoder)
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("io.coil-kt:coil-video:2.7.0")

    // jcifs-ng for SMB browsing
    implementation("eu.agno3.jcifs:jcifs-ng:2.1.10")
    implementation("commons-io:commons-io:2.16.1")

    // Chromecast
    implementation("com.google.android.gms:play-services-cast-framework:21.5.0")
    implementation("androidx.mediarouter:mediarouter:1.7.0")

    // nanohttpd (local HTTP server for casting content:// files)
    implementation("org.nanohttpd:nanohttpd:2.3.1")

    // Vosk for offline speech recognition (provides org.vosk.* classes)
    implementation("com.alphacephei:vosk-android:0.3.47")

    // ML Kit on-device translation
    implementation("com.google.mlkit:translate:17.0.3")

    // Retrofit + OkHttp (OpenSubtitles REST client, CloudWhisper upload)
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    // Unit Tests
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
    testImplementation("androidx.test:core-ktx:1.6.1")
    testImplementation("androidx.room:room-testing:$roomVersion")
}