import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.devtools.ksp")
}

val keystoreProps = Properties()
val keystoreFile = rootProject.file("keystore.properties")
if (keystoreFile.exists()) {
    keystoreProps.load(keystoreFile.inputStream())
}

val localProps = Properties()
rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { localProps.load(it) }
fun cfg(name: String, default: String): String =
    localProps.getProperty(name) ?: (project.findProperty(name) as String?) ?: default

val admobAppId = cfg("ADMOB_APP_ID", "ca-app-pub-3940256099942544~3347511713")
val admobBannerId = cfg("ADMOB_BANNER_ID", "ca-app-pub-3940256099942544/6300978111")
if (gradle.startParameter.taskNames.any { it.contains("release", ignoreCase = true) } && admobAppId.startsWith("ca-app-pub-3940256099942544")) {
    logger.warn("WARNING: release build is using Google's TEST AdMob ids. Set ADMOB_APP_ID and ADMOB_BANNER_ID in local.properties.")
}

android {
    namespace = "com.allonapp.planner"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.allonapp.planner"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "1.0.1"
        manifestPlaceholders["admobAppId"] = admobAppId
        buildConfigField("String", "ADMOB_BANNER_ID", "\"$admobBannerId\"")
        buildConfigField("String", "GOOGLE_WEATHER_KEY", "\"${cfg("GOOGLE_WEATHER_KEY", "")}\"")
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"${cfg("GOOGLE_WEB_CLIENT_ID", "")}\"")
        buildConfigField("String", "PRIVACY_URL", "\"${cfg("PRIVACY_POLICY_URL", "")}\"")
        buildConfigField("String", "UPDATE_REPO", "\"${cfg("UPDATE_REPO", "")}\"")
        buildConfigField("String", "OPENWEATHER_KEY", "\"${cfg("OPENWEATHER_API_KEY", "")}\"")
    }

    signingConfigs {
        if (keystoreFile.exists()) {
            create("release") {
                storeFile = file(keystoreProps["storeFile"] as String)
                storePassword = keystoreProps["storePassword"] as String
                keyAlias = keystoreProps["keyAlias"] as String
                keyPassword = keystoreProps["keyPassword"] as String
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (keystoreFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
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
        buildConfig = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.1")
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.navigation:navigation-compose:2.7.7")
    // Optional step count (read-only). Delete HealthSteps.kt and this line to remove Health Connect.
    implementation("androidx.health.connect:connect-client:1.1.0-alpha10")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.4")

    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    implementation("androidx.work:work-runtime-ktx:2.9.1")

    // Ads (free + ads model) and the EU consent form
    implementation("com.google.android.gms:play-services-ads:23.6.0")
    implementation("com.google.android.ump:user-messaging-platform:3.0.0")

    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    implementation("com.google.android.gms:play-services-auth:21.3.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}

// Fails fast with a clear message if an old zip left stale sources behind (they cause "Unresolved reference: R/BuildConfig").
val checkStaleSources = tasks.register("checkStaleSources") {
    doLast {
        val stale = file("src/main/java/com/yourname")
        if (stale.exists()) {
            throw GradleException("Delete the old folder app/src/main/java/com/yourname (left over from an older version). Extract new zips into an empty folder.")
        }
    }
}
tasks.matching { it.name == "preBuild" }.configureEach { dependsOn(checkStaleSources) }

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}
