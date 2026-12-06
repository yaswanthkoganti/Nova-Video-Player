plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.devtools.ksp")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.nova.player"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.nova.player"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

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

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.15"
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "**/okhttp3/**"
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
    // Compose BOM
    val composeBom = platform("androidx.compose:compose-bom:${project.ext.get("composeVersion")}")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    // Material 3 Expressive
    implementation("androidx.compose.material3:material3-expressive:${project.ext.get("materialVersion")}")
    implementation("androidx.compose.material:material-icons-extended:${project.ext.get("materialVersion")}")

    // Activity & Navigation
    implementation("androidx.activity:activity-compose:${"1.9.3"}")
    implementation("androidx.navigation:navigation-compose:${"2.8.4"}")

    // Lifecycle
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:${"2.8.6"}")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:${"2.8.6"}")
    implementation("androidx.lifecycle:lifecycle-service:${"2.8.6"}")

    // Accompanist
    implementation("com.google.accompanist:accompanist-pager:${"0.36.0"}")
    implementation("com.google.accompanist:accompanist-permissions:${"0.36.0"}")
    implementation("com.google.accompanist:accompanist-pager-indicators:${"0.36.0"}")
    implementation("com.google.accompanist:accompanist-systemuicontroller:${"0.36.0"}")
    implementation("com.google.accompanist:accompanist-picasa:${"0.32.0"}")

    // Media3 (ExoPlayer)
    val media3Version = project.ext.get("media3Version")
    implementation("androidx.media3:media3-ui:$media3Version")
    implementation("androidx.media3:media3-exoplayer:$media3Version")
    implementation("androidx.media3:media3-exoplayer-hls:$media3Version")
    implementation("androidx.media3:media3-exoplayer-rtsp:$media3Version")
    implementation("androidx.media3:media3-common:$media3Version")

    // libVLC
    implementation("org.videolan:vlc-android:${project.ext.get("libvlcVersion")}")

    // PickFirsts for native lib conflicts
    api("net.sf.jmediasoap:jmediasoap:${"5.1.2"}") {
        because("needed for libVLC")
    }
    implementation("net.sf.jmediaserver:streamlibrary:${"2.5.1"}") {
        because("needed for SMB/DLNA")
    }

    // Room Database
    val roomVersion = project.ext.get("roomVersion")
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")

    // DataStore
    implementation("androidx.datastore:datastore-preferences:${"1.1.1"}")

    // Coil for image loading
    implementation("io.coil-kt:coil-compose:${"2.7.0"}")
    implementation("io.coil-kt:coil-video:${"2.7.0"}")

    // jcifs-ng for SMB
    implementation("io.github.java-diff-utils:jcifssm-${"jcifs-ng"}:${"2.5.1"}")
    implementation("commons-io:commons-io:${"2.16.1"}")

    // Chromecast
    implementation("androidx.cast:cast:${"3.1.0"}")
    implementation("org.nanohttpd:nanohttpd-websocket:${"2.3.1"}")
    implementation("org.nanohttpd:nanohttpd:${"2.3.1"}")

    // Vosk for offline speech recognition
    implementation("ai.vosk:vosk-android:${"0.3.47"}")
    implementation("net.java.dev.jna:jna:${"5.14.0"}")
    implementation("net.java.dev.jna:jna-platform:${"5.14.0"}")

    // ML Kit for translation
    implementation("com.google.mlkit:translation:${"19.1.3"}")
    implementation("com.google.mlkit:translation-spanish:${"19.0.3"}")
    implementation("com.google.mlkit:translation-french:${"19.0.3"}")
    implementation("com.google.mlkit:translation-chinese:${"19.0.3"}")

    // OpenSubtitles API
    implementation("com.squareup.retrofit2:retrofit:${"2.11.0"}")
    implementation("com.squareup.retrofit2:converter-gson:${"2.11.0"}")
    implementation("com.squareup.okhttp3:logging-interceptor:${"4.12.0"}")

    // Unit Tests
    testImplementation("junit:junit:${"4.13.2"}")
    testImplementation("org.mockito:mockito-core:${"5.14.2"}")
    testImplementation("org.mockito.kotlin:mockito-kotlin:${"5.4.0"}")
    testImplementation("androidx.test:core-ktx:${"1.5.0"}")
    testImplementation("androidx.room:room-testing:$roomVersion")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:${"1.9.0"}")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:${"1.9.0"}")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:${"1.9.0"}")
}

// ProGuard rules for native libraries and obfuscation
android {
    packagingOptions.resources.excludes += listOf(
        "META-INF/*.kotlin_module",
        "okhttp3/**",
        "**/annotations.jar"
    )
}
