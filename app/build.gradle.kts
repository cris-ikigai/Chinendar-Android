plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "org.chinendar.android"
    buildFeatures { compose = true }
    compileSdk = 37
    bundle { language { enableSplit = false } }
    defaultConfig {
        applicationId = if (providers.gradleProperty("playUpdate").orNull == "true") "es.losnuevecielos.chinendar" else "org.chinendar.android.v3"
        minSdk = 26
        targetSdk = 37
        versionCode = 11
        versionName = "3.0.3"
    }
    buildTypes {
        getByName("release") {
            ndk.debugSymbolLevel = "FULL"
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
        create("preview") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            versionNameSuffix = "-preview.1"
            matchingFallbacks += "release"
        }
    }
    sourceSets.getByName("preview").assets.directories.add("src/debug/assets")
    sourceSets.getByName("release").assets.directories.add("src/debug/assets")
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
dependencies {
    implementation(project(":core"))
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
    testImplementation("junit:junit:4.13.2")
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.11.1")
    implementation("androidx.datastore:datastore-preferences:1.3.0")
}
