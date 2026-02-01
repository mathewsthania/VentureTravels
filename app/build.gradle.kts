import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    id("kotlin-kapt")
    id("kotlin-parcelize")
    id("com.google.gms.google-services")
}

android {
    namespace = "com.example.venturetravels"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.venturetravels"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // --- Foursquare API key ---
        val fsqFromGradle = providers.gradleProperty("FSQ_API_KEY").orNull
        val fsqFromLocal = run {
            val f = rootProject.file("local.properties")
            if (f.exists()) Properties().apply { load(f.inputStream()) }.getProperty("FSQ_API_KEY")
            else null
        }
        val fsqFromEnv = System.getenv("FSQ_API_KEY")
        val fsqKey = (fsqFromGradle ?: fsqFromLocal ?: fsqFromEnv ?: "").trim()
        println(">>> FSQ_API_KEY present? " + if (fsqKey.isNotEmpty()) "YES (len=${fsqKey.length})" else "NO")
        buildConfigField("String", "FSQ_API_KEY", "\"ZA2QZDPSADO5QDYLPS3PHHL2RBM2BKY154GEMGERWHLFIRID\"")

        // --- OpenAI API key ---
        val oaiFromGradle = providers.gradleProperty("OPENAI_API_KEY").orNull
        val oaiFromLocal = run {
            val f = rootProject.file("local.properties")
            if (f.exists()) Properties().apply { load(f.inputStream()) }.getProperty("OPENAI_API_KEY")
            else null
        }
        val oaiFromEnv = System.getenv("OPENAI_API_KEY")
        val openAiKey = (oaiFromGradle ?: oaiFromLocal ?: oaiFromEnv ?: "").trim()
        println(">>> OPENAI_API_KEY present? " + if (openAiKey.isNotEmpty()) "YES (len=${openAiKey.length})" else "NO")
        buildConfigField("String", "OPENAI_API_KEY", "\"$openAiKey\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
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
    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
        compose = true
    }
}

dependencies {
    // ---- Firebase (BOM) ----
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-auth-ktx")
    implementation("com.google.firebase:firebase-storage-ktx")
    implementation("com.google.firebase:firebase-firestore-ktx")
    implementation("com.google.android.material:material:1.12.0")
    implementation("com.google.firebase:firebase-messaging-ktx")

    // ---- AndroidX / Compose ----
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.cardview)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)

    // ---- Navigation ----
    implementation("androidx.navigation:navigation-fragment-ktx:2.7.7")
    implementation("androidx.navigation:navigation-ui-ktx:2.7.7")

    // ---- Google sign-in & Maps ----
    implementation("com.google.android.gms:play-services-auth:20.7.0")
    implementation("com.google.android.gms:play-services-maps:18.1.0")

    // ---- FirebaseUI (optional auth helpers) ----
    implementation("com.firebaseui:firebase-ui-auth:8.0.2")

    // ---- Networking (Retrofit + Gson + OkHttp logging) ----
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")

    // ---- Glide ----
    implementation("com.github.bumptech.glide:glide:4.16.0")
    kapt("com.github.bumptech.glide:compiler:4.16.0")

    // ---- RecyclerView / ConstraintLayout / Material ----
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    implementation("com.google.android.material:material:1.10.0")

    // ---- Coroutines ----
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")

    implementation("com.google.android.libraries.places:places:5.0.0")

    implementation("io.coil-kt:coil:2.6.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.appcompat:appcompat:1.7.0")

    implementation("com.airbnb.android:lottie:6.4.0")

    //Biometrics
    implementation("androidx.biometric:biometric:1.2.0-alpha05")

    // ---- Testing ----
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)

    // --- Mapbox Offline Maps ----
    implementation("com.mapbox.maps:android:11.4.0")

    implementation("com.mapbox.maps:android:11.4.1")
    implementation("com.mapbox.common:common:23.0.0")

    implementation("com.mapbox.common:common:24.0.0")


    // Search SDK v2 updated for Maps v11
    implementation("com.mapbox.search:mapbox-search-android:2.6.0")


    implementation("com.squareup.retrofit2:retrofit:2.9.0")
    implementation("com.squareup.retrofit2:converter-gson:2.9.0")

}
