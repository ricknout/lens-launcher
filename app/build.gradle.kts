import com.github.triplet.gradle.androidpublisher.ReleaseStatus

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.roborazzi)
    alias(libs.plugins.aboutlibraries)
    alias(libs.plugins.baselineprofile)
    alias(libs.plugins.play.publisher)
}

/** The emulators StoreScreenshots runs on, one per Play size, by device profile name, with exactly that size's screen. */
val storeDevices = mapOf(
    "storePhone" to "Pixel 3", // 1080 × 2160
    "storeTablet7" to "Nexus 7", // 1200 × 1920
    "storeTablet10" to "Pixel Tablet", // 1600 × 2560 in portrait
)
val storeScreenshotsPackage = "nickrout.lenslauncher.store"
val recordingStoreScreenshots = gradle.startParameter.taskNames.any {
    it.contains("StoreScreenshots", ignoreCase = true)
}

android {
    namespace = "nickrout.lenslauncher"
    compileSdk {
        version = release(libs.versions.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        applicationId = "nickrout.lenslauncher"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        // CI supplies a monotonically increasing code; legacy releases ended at 48.
        versionCode = providers.environmentVariable("VERSION_CODE").orNull?.toInt() ?: 100
        versionName = providers.environmentVariable("VERSION_NAME").orNull ?: "5.0.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Screenshots are saved through the test storage service, which managed devices copy back to the build.
        testInstrumentationRunnerArguments["useTestStorageService"] = "true"
        // The store screenshots run only for recordStoreScreenshots, on their own emulators; other runs leave them out.
        if (recordingStoreScreenshots) {
            testInstrumentationRunnerArguments["package"] = storeScreenshotsPackage
        } else {
            testInstrumentationRunnerArguments["notPackage"] = storeScreenshotsPackage
        }
        // Whether release builds sell Lens Launcher Pro, through Play as the product pro_lifetime. Turned off, they
        // don't mention Pro at all; debug builds always show it, unlocked from a switch in About.
        buildConfigField("boolean", "PRO_FOR_SALE", "true")
    }

    // Upload key supplied by CI (or a local env) for Play App Signing; release builds stay unsigned without it.
    val uploadKeystore = providers.environmentVariable("UPLOAD_KEYSTORE_PATH").orNull
    signingConfigs {
        if (uploadKeystore != null) {
            create("upload") {
                storeFile = file(uploadKeystore)
                storePassword = providers.environmentVariable("UPLOAD_KEYSTORE_PASSWORD").get()
                keyAlias = providers.environmentVariable("UPLOAD_KEY_ALIAS").get()
                keyPassword = providers.environmentVariable("UPLOAD_KEY_PASSWORD").get()
            }
        }
    }

    buildTypes {
        // A separate package, so a debug build installs alongside the Play release.
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            if (uploadKeystore != null) signingConfig = signingConfigs.getByName("upload")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    lint {
        warningsAsErrors = true
        abortOnError = true
        checkDependencies = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        managedDevices {
            localDevices {
                create("pixel6Api35") {
                    device = "Pixel 6"
                    apiLevel = 35
                    systemImageSource = "aosp-atd"
                }
                // One emulator per Play screenshot size, each with exactly that screen, for StoreScreenshots. Play Store
                // images, so they have the apps and widgets a phone comes with.
                storeDevices.forEach { (name, profile) ->
                    create(name) {
                        device = profile
                        apiLevel = 35
                        systemImageSource = "google_apis_playstore"
                    }
                }
            }
            groups {
                create("storeScreenshots") { storeDevices.keys.forEach { targetDevices.add(localDevices[it]) } }
            }
        }
    }
}

play {
    providers.environmentVariable("PLAY_CREDENTIALS_PATH").orNull?.let { serviceAccountCredentials.set(file(it)) }
    track.set("internal")
    defaultToAppBundles.set(true)
    releaseStatus.set(ReleaseStatus.COMPLETED)
}

roborazzi {
    outputDir.set(file("src/test/screenshots"))
}

kotlin {
    jvmToolchain(21)
}

/** Writes res/xml/shortcuts.xml from [template], with `${applicationId}` replaced by [applicationId]. */
abstract class GenerateShortcutsTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val template: RegularFileProperty

    @get:Input
    abstract val applicationId: Property<String>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val xml = template.get().asFile.readText().replace("\${applicationId}", applicationId.get())
        outputDir.get().dir("xml").asFile.apply { mkdirs() }.resolve("shortcuts.xml").writeText(xml)
    }
}

androidComponents {
    // Static shortcut intents need a literal package, which differs for debug builds (.debug).
    onVariants { variant ->
        val generate = tasks.register<GenerateShortcutsTask>(
            "generate${variant.name.replaceFirstChar(Char::uppercase)}Shortcuts",
        ) {
            template.set(layout.projectDirectory.file("src/main/shortcuts/shortcuts.xml"))
            applicationId.set(variant.applicationId)
        }
        variant.sources.res?.addGeneratedSourceDirectory(generate, GenerateShortcutsTask::outputDir)
    }
}

aboutLibraries {
    // Adds the bundled font, which isn't a Gradle dependency, to the open-source licenses screen.
    collect { configPath = rootProject.file("config/aboutlibraries") }
}

dependencies {
    implementation(project(":core:data"))
    implementation(project(":core:billing"))
    implementation(libs.androidx.datastore.preferences)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.fragment)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.navigationevent)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.profileinstaller)
    baselineProfile(project(":baselineprofile"))
    implementation(libs.aboutlibraries.compose.m3)
    implementation(libs.reorderable)
    implementation(libs.kotlinx.serialization.core)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.hilt.android)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    ksp(libs.hilt.compiler)
    ksp(libs.kotlin.metadata.jvm)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.turbine)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)

    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.uiautomator)
    androidTestImplementation(libs.truth)
    androidTestImplementation(libs.androidx.test.services.storage)
    androidTestUtil(libs.androidx.test.services)
}

// Renders the Play and README screenshots (StoreScreenshots) on an emulator per size, then copies them into the
// listing folders Play Publisher uploads from. Look at them before committing: CI doesn't check them.
tasks.register<Copy>("recordStoreScreenshots") {
    dependsOn("storeScreenshotsGroupDebugAndroidTest")
    from(layout.buildDirectory.dir("intermediates/managed_device_android_test_additional_output/debugAndroidTest")) {
        include("*/**/*.png")
        // Each device's files sit in a folder named for the device; the size folders inside are what Play wants.
        eachFile { path = path.substringAfter('/') }
        includeEmptyDirs = false
    }
    into("src/main/play/listings/en-US/graphics")
}
