import java.util.Properties
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("org.jetbrains.kotlinx.kover")
}

// The version is in version.properties. Android compares the code made from it: 1.2.3 is 10203.
val versionProps = Properties().apply {
    rootProject.file("version.properties").inputStream().use { load(it) }
}
val appVersionName = versionProps.getProperty("VERSION").trim()
val appVersionCode = appVersionName.split(".").map { it.toInt() }.let { (major, minor, patch) ->
    require(minor < 100 && patch < 100) { "No room in the version code for $appVersionName" }
    major * 10_000 + minor * 100 + patch
}

// The Android versions the tests simulate (14, 13 and 9). Robolectric would download them itself while the tests
// run; through Gradle they are cached and retried like every other dependency.
val simulatedAndroidDir = layout.buildDirectory.dir("simulated-android")
val simulatedAndroid by tasks.registering(Copy::class) {
    listOf("14-robolectric-10818077", "13-robolectric-9030017", "9-robolectric-4913185-2").forEach { version ->
        from(configurations.detachedConfiguration(dependencies.create("org.robolectric:android-all-instrumented:$version-i7")).apply { isTransitive = false })
    }
    into(simulatedAndroidDir)
}

android {
    namespace = "dev.an_dr.theapps"
    compileSdk = 36

    defaultConfig {
        applicationId = "dev.an_dr.theapps"
        minSdk = 26
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
    }

    signingConfigs {
        // The private key is never in the repo: CI gets it from its secrets. Without it a release build stays unsigned.
        System.getenv("KEYSTORE_FILE")?.takeIf { it.isNotEmpty() }?.let { key ->
            create("release") {
                storeFile = file(key)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = "the-apps"
                keyPassword = System.getenv("KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        // this is what gets installed: a debuggable build runs Compose several times slower
        release {
            isMinifyEnabled = true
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

    kotlinOptions {
        jvmTarget = "17"
    }

    // errors (such as calls that don't exist on older Android versions) fail the build
    lint {
        abortOnError = true
        checkDependencies = false
        textReport = true
    }

    // Robolectric runs the real Android framework on the JVM, so screens are tested without a device
    testOptions.unitTests {
        isIncludeAndroidResources = true
        all {
            it.maxHeapSize = "4g"
            it.testLogging { events("started", "failed", "standard_error") } // names the test that hangs, if one does
            it.dependsOn(simulatedAndroid)
            it.systemProperty("robolectric.offline", "true")
            it.systemProperty("robolectric.dependency.dir", simulatedAndroidDir.get().asFile.path)
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

// Coverage of the whole app, screens included. Only generated code is left out.
kover.reports {
    filters.excludes.androidGeneratedClasses()
    verify.rule("Lines covered by tests, in percent") { minBound(95) }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.05.00"))
    testImplementation(platform("androidx.compose:compose-bom:2025.05.00"))
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.15.1")
    testImplementation("org.mockito:mockito-core:5.17.0")
    testImplementation("androidx.test:core-ktx:1.6.1")
    testImplementation("androidx.test.ext:junit-ktx:1.2.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
    // hands Android the list of code to compile ahead (baseline-prof.txt); installed from a file, an app gets none otherwise
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    // reads the wallpaper through Shizuku (WallpaperReaders.kt), which Android keeps to itself
    implementation("org.lsposed.hiddenapibypass:hiddenapibypass:6.1")
    // reads the wallpaper for those who have Shizuku (WallpaperReaders.kt)
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
}
