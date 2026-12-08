import java.util.Properties

val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}


plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.ecopulse.app"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.ecopulse.app"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField(
            "String", "API_BASE_URL",
            "\"${localProps.getProperty("api.baseUrl", "http://10.0.2.2:8080/api/v1/")}\""
        )
        // Map tiles (README, "Map tiles"). Empty when not set: the map then uses plain OSM tiles.
        buildConfigField(
            "String", "CARTO_API_KEY",
            "\"${localProps.getProperty("carto.apiKey", "").trim()}\""
        )
    }
    buildFeatures {
        viewBinding = true
        buildConfig = true
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    implementation(libs.recyclerview)

    // Networking
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.gson)

    // Architecture
    implementation(libs.lifecycle.viewmodel)
    implementation(libs.lifecycle.livedata)
    implementation(libs.work.runtime)

    // Maps, location, images
    implementation(libs.osmdroid.android) // pinned at exactly 6.1.20 in the catalog
    implementation(libs.play.services.location)
    implementation(libs.glide)

    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}
