plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("transpose.android.hilt")
}

val assistantApiUrl = providers.gradleProperty("assistantApiUrl")
    .orElse(providers.environmentVariable("AI_ASSISTANT_API_URL"))
    .getOrElse("")

android {
    val stableStorePath = System.getenv("ANDROID_KEYSTORE_PATH")
    val stableStorePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
    val stableKeyAlias = System.getenv("ANDROID_KEY_ALIAS")
    val stableKeyPassword = System.getenv("ANDROID_KEY_PASSWORD")

    signingConfigs {
        create("release") {
            require(!stableStorePath.isNullOrBlank()) { "Stable signing keystore is not configured." }
            storeFile = file(stableStorePath)
            storePassword = stableStorePassword
            keyAlias = stableKeyAlias
            keyPassword = stableKeyPassword
        }
    }

    namespace = "com.rr.proeq"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.rr.proeq"
        minSdk = 25
        targetSdk = 35
        versionCode = 29
        versionName = "2.6.1"

        buildConfigField("String", "AI_ASSISTANT_API_URL", "\"${assistantApiUrl}\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("release")
        }
        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs_nio:2.0.4")
    implementation(project(":feature:main"))
    implementation(project(":core:data"))
    implementation(project(":core:domain"))
    implementation(project(":core:utils"))
    implementation(project(":feature:home"))
    implementation(project(":feature:library"))
    implementation(project(":feature:convert"))
    implementation(project(":core:ui"))
    implementation(project(":media"))
    implementation(project(":audio-effect"))
    implementation("io.coil-kt:coil:2.7.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation(platform("com.google.firebase:firebase-bom:33.9.0"))
    implementation("com.google.firebase:firebase-common")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.annotation:annotation:1.9.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")

    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    // Gson (Preset Serialization & Gemini AI JSON Preset Bridge)
    implementation("com.google.code.gson:gson:2.11.0")

    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
}
