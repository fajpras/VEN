import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val envFile = rootProject.file(".env")
val envProperties = Properties()
if (envFile.exists()) {
    envProperties.load(envFile.inputStream())
}

val envBaseUrl: String =
    (project.findProperty("BASE_URL") as? String)?.takeIf { it.isNotBlank() }
        ?: envProperties.getProperty("BASE_URL")
        ?: "http://10.0.2.2:8000/api/"

val envGoogleClientId: String =
    envProperties.getProperty("GOOGLE_SERVER_CLIENT_ID") ?: ""

val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties()
if (keystorePropsFile.exists()) {
    keystoreProps.load(keystorePropsFile.inputStream())
}

base {
    archivesName.set("VEN-v1.2.1-alpha")
}

android {
    namespace = "com.ven.app"
    compileSdk = 37
    // Disamakan dengan unityLibrary (NDK 27.2 lengkap) agar tahap
    // stripDebugDebugSymbols tidak memakai NDK 28.2 yang tidak terpasang utuh.
    ndkVersion = "27.2.12479018"

    defaultConfig {
        applicationId = "com.ven.app"
        minSdk = 25
        targetSdk = 35
        versionCode = 5
        versionName = "1.2.1-alpha"

        buildConfigField("String", "BASE_URL", "\"$envBaseUrl\"")
        buildConfigField(
            "String",
            "GOOGLE_SERVER_CLIENT_ID",
            "\"$envGoogleClientId\""
        )

        testInstrumentationRunner =
            "androidx.test.runner.AndroidJUnitRunner"

        ndk {
            abiFilters.add("arm64-v8a")
        }

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        if (keystorePropsFile.exists()) {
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
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // Dibutuhkan Unity supaya aset game tidak dikompres
    androidResources {
        noCompress += listOf(
            ".unity3d", ".ress", ".resource", ".obb", ".bundle", ".unityexp"
        )
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true   // dibutuhkan library native Unity
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    // Unity
    implementation(project(":unityLibrary"))
    implementation(
        fileTree(
            mapOf(
                "dir" to "../unityLibrary/libs",
                "include" to listOf("*.jar")
            )
        )
    )

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)

    implementation("androidx.navigation:navigation-compose:2.8.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")

    // Networking
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")

    // Unity dependencies
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core.splashscreen)
    implementation("androidx.games:games-activity:4.4.0")

    // Voice chat (LiveKit) — hanya ruangan privat
    implementation(libs.livekit.android)

    // Firebase Cloud Messaging (push notification real-time)
    implementation(libs.firebase.messaging)

    // Google Sign-In
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    implementation("com.google.android.gms:play-services-auth:21.3.0")

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)

    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

// Dimatikan sementara: lockfile lama akan bikin Sync gagal karena
// ada dependensi baru dari unityLibrary. Aktifkan lagi nanti.
// dependencyLocking {
//     lockAllConfigurations()
// }