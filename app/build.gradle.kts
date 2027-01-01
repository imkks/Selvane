import java.net.URI
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}
android {
    namespace = "app.cycleoffline"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.evertrail.selvane"
        minSdk = 26
        targetSdk = 35
        versionCode = 20
        versionName = "0.7.4"
        val cdnBaseUrl = (project.findProperty("cdnBaseUrl") as? String)
            ?.trim()?.trimEnd('/') ?: ""
        buildConfigField("String", "CDN_BASE_URL", "\"$cdnBaseUrl\"")
    }
    // Stable debug signing: the VM's default debug.keystore is regenerated
    // on restart, which changes the APK signature and blocks updates
    // (INSTALL_FAILED_UPDATE_INCOMPATIBLE). Prefer the persistent workspace
    // keystore when present; fall back to the default elsewhere (CI / fresh
    // checkout). Keystores are gitignored and never committed.
    signingConfigs {
        getByName("debug") {
            val ks = file("../../tools/android-debug.keystore")
            if (ks.exists()) {
                storeFile = ks
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
    }
    buildTypes { release { isMinifyEnabled = true; isShrinkResources = true } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
    testOptions { unitTests { isIncludeAndroidResources = true } }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}
dependencies {
    implementation(project(":core:health"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.biometric)
    ksp(libs.androidx.room.compiler)
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.robolectric)
    testImplementation(libs.junit.vintage)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testRuntimeOnly(libs.junit.platform.launcher)
}
tasks.withType<Test> {
    useJUnitPlatform()
    // Robolectric fetches its android-all runtime at test time; route it
    // through the same proxy Gradle itself uses (env-provided, never stored).
    val proxy = System.getenv("https_proxy") ?: System.getenv("HTTPS_PROXY")
    if (!proxy.isNullOrBlank()) {
        val uri = URI(proxy)
        if (uri.host != null) {
            systemProperty("https.proxyHost", uri.host)
            systemProperty("https.proxyPort", (if (uri.port > 0) uri.port else 443).toString())
            systemProperty("http.proxyHost", uri.host)
            systemProperty("http.proxyPort", (if (uri.port > 0) uri.port else 443).toString())
        }
    }
}

