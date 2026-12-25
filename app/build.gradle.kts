import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.roborazzi)
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use(::load)
}

/** Reads a secret from local.properties first, then from the environment (CI). Empty when missing. */
fun secret(name: String): String = localProps.getProperty(name) ?: System.getenv(name) ?: ""

fun String.asBuildConfigString() = "\"" + replace("\\", "\\\\").replace("\"", "\\\"") + "\""

android {
    namespace = "app.watchd"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "in.thecodingant.watchd"
        minSdk = 26
        targetSdk = 37
        versionCode = 26
        versionName = "0.6.14"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "TMDB_READ_TOKEN", secret("TMDB_READ_TOKEN").asBuildConfigString())
        buildConfigField("String", "TRAKT_CLIENT_ID", secret("TRAKT_CLIENT_ID").asBuildConfigString())
        buildConfigField("String", "TRAKT_CLIENT_SECRET", secret("TRAKT_CLIENT_SECRET").asBuildConfigString())
        // watchd://auth/trakt works on a Trakt Development app. Production apps only accept https
        // redirects: set TRAKT_REDIRECT_URI=https://watchd.thecodingant.in/auth/trakt, a verified
        // App Link (website/.well-known/assetlinks.json) whose page also forwards to watchd://.
        buildConfigField(
            "String",
            "TRAKT_REDIRECT_URI",
            secret("TRAKT_REDIRECT_URI").ifEmpty { "watchd://auth/trakt" }.asBuildConfigString(),
        )
        // AniList sign-in (implicit grant): only the client ID; the redirect is watchd://auth/anilist.
        buildConfigField("String", "ANILIST_CLIENT_ID", secret("ANILIST_CLIENT_ID").asBuildConfigString())
        manifestPlaceholders["traktRedirectScheme"] = "watchd"
    }

    signingConfigs {
        val storeFile = secret("WATCHD_KEYSTORE_FILE")
        if (storeFile.isNotEmpty()) {
            create("release") {
                this.storeFile = rootProject.file(storeFile)
                storePassword = secret("WATCHD_KEYSTORE_PASSWORD")
                keyAlias = secret("WATCHD_KEY_ALIAS")
                keyPassword = secret("WATCHD_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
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

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            // Screenshot tests (Roborazzi) run only when asked: ./gradlew recordRoborazziDebug
            if (!project.hasProperty("screenshots")) it.exclude("**/screenshots/**")
            it.systemProperty("robolectric.graphicsMode", "NATIVE")
            // The store-graphics workflow downloads real posters into the screenshots.
            if (project.hasProperty("screenshotsFetch")) it.systemProperty("screenshots.fetch", "true")
            it.maxHeapSize = "3g"
        }
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.generateKotlin", "true")
}

kotlin {
    compilerOptions {
        optIn.addAll(
            "androidx.compose.material3.ExperimentalMaterial3Api",
            "androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
            "kotlinx.coroutines.ExperimentalCoroutinesApi",
        )
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.browser)
    implementation(libs.androidx.paging.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.profileinstaller)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material3.navigation.suite)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.turbine)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}
