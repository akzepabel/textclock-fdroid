import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

// Versions: versionName major.minor-yyyyMMdd.n and versionCode yyyyMMddnn (n counts the day's releases from 1).
// A release is stamped into version.properties (code, name) on its tagged commit, so every build of a tag has
// the same version, as F-Droid's build server and reproducible builds need; a release build without a stamp
// stops. Debug builds get today's date with n = 99 (name …-dev), so each one installs over earlier debug builds.
// major and minor live in version.properties too.
val appVersion = Properties().apply { rootProject.file("version.properties").inputStream().use(::load) }
val releaseBuild = gradle.startParameter.taskNames.any { it.substringAfterLast(':') in setOf("assembleRelease", "installRelease", "bundleRelease") }

/** For debug builds: yyyyMMdd99, so it's never below an earlier build (each day's releases stop at 99). */
fun devVersion(): Pair<Long, String> {
    val today = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE).toLong()
    return today * 100 + 99 to "${appVersion.getProperty("major")}.${appVersion.getProperty("minor")}-$today-dev"
}

val stampedCode = appVersion.getProperty("code")?.toLong()
val stampedName = appVersion.getProperty("name")
check(!releaseBuild || (stampedCode != null && stampedName != null)) { "No release version (code, name) in version.properties" }
var appVersionPair = if (stampedCode != null && stampedName != null) stampedCode to stampedName else devVersion()
var appId = "de.akzepabel.textclock.foss"

val (appVersionCode, appVersionName) = appVersionPair

// assemble, build and the like package the release too, without naming it in the task list above: stop there
// rather than package it with the dev version.
tasks.matching { it.name in setOf("packageRelease", "packageReleaseBundle") }.configureEach {
    doFirst { check(stampedCode != null && stampedName != null) { "No release version (code, name) in version.properties" } }
}

// Debug builds take the dev version even on a stamped checkout; release builds keep the one above.
androidComponents {
    onVariants(selector().withBuildType("debug")) { variant ->
        val (code, name) = devVersion()
        variant.outputs.forEach { it.versionCode.set(code.toInt()); it.versionName.set(name) }
    }
}

android {
    namespace = "de.akzepabel.textclock"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = appId
        minSdk = 26
        targetSdk = 36
        versionCode = appVersionCode.toInt()
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Release signing credentials live outside the repo. Without the file, release
    // builds are produced unsigned.
    val signingPropsFile = File(System.getProperty("user.home"), ".android/keystores/de.akzepabel.properties")
    val releaseSigning = if (signingPropsFile.exists()) {
        val props = Properties().apply { signingPropsFile.inputStream().use { load(it) } }
        signingConfigs.create("release") {
            storeFile = file(props.getProperty("storeFile"))
            storePassword = props.getProperty("storePassword")
            keyAlias = props.getProperty("keyAlias")
            keyPassword = props.getProperty("keyPassword")
        }
    } else null

    buildTypes {
        release {
            signingConfig = releaseSigning
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.colorpickerview)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}