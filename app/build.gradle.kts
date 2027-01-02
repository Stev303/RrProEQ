plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val assistantApiUrl = providers.gradleProperty("assistantApiUrl")
    .orElse(providers.environmentVariable("AI_ASSISTANT_API_URL"))
    .getOrElse("")
val firebaseConfigText = file("google-services.json").takeIf { it.isFile }?.readText().orEmpty()
fun firebaseConfigValue(key: String): String = Regex("\\\"$key\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"")
    .find(firebaseConfigText)?.groupValues?.get(1).orEmpty()
val firebaseApiKey = providers.environmentVariable("FIREBASE_API_KEY").orElse(firebaseConfigValue("current_key")).getOrElse("")
val firebaseAppId = providers.environmentVariable("FIREBASE_APP_ID").orElse(firebaseConfigValue("mobilesdk_app_id")).getOrElse("")
val firebaseProjectId = providers.environmentVariable("FIREBASE_PROJECT_ID").orElse(firebaseConfigValue("project_id")).getOrElse("")
val firebaseSenderId = providers.environmentVariable("FIREBASE_SENDER_ID").orElse(firebaseConfigValue("project_number")).getOrElse("")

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
        minSdk = 24
        targetSdk = 35
        versionCode = 46
        versionName = "2.7.8"

        buildConfigField("String", "AI_ASSISTANT_API_URL", "\"${assistantApiUrl}\"")
        buildConfigField("String", "FIREBASE_API_KEY", "\"${firebaseApiKey}\"")
        buildConfigField("String", "FIREBASE_APP_ID", "\"${firebaseAppId}\"")
        buildConfigField("String", "FIREBASE_PROJECT_ID", "\"${firebaseProjectId}\"")
        buildConfigField("String", "FIREBASE_SENDER_ID", "\"${firebaseSenderId}\"")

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
    implementation(platform("com.google.firebase:firebase-bom:35.3.0"))
    implementation("com.google.firebase:firebase-analytics")
    implementation("com.google.firebase:firebase-inappmessaging-display")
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
