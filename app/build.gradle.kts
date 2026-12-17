import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
// release key lives OUTSIDE the repo: ~/.android-keys/owo-buzz.properties (same key as the other OWO apps)
val keyProps = Properties().apply {
    val f = file(System.getProperty("user.home") + "/.android-keys/owo-buzz.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
android {
    namespace = "com.owo.buzz"
    compileSdk = 34
    defaultConfig {
        // Play build: ./gradlew bundleRelease -Pplay=true (no self-updater, no install permission)
        buildConfigField("boolean", "PLAY", (project.findProperty("play") == "true").toString())
        applicationId = "com.owo.buzz"
        minSdk = 26
        targetSdk = 34
        versionCode = 18
        versionName = "2.3.2"
    }
    signingConfigs {
        if (keyProps.containsKey("storeFile")) create("release") {
            storeFile = file(keyProps.getProperty("storeFile"))
            storePassword = keyProps.getProperty("storePassword")
            keyAlias = keyProps.getProperty("keyAlias")
            keyPassword = keyProps.getProperty("keyPassword")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
        // test copy (com.owo.buzz.test) sits beside the real app; only it accepts the OWO test hook
        debug { applicationIdSuffix = ".test"; versionNameSuffix = "-test" }
    }
    buildFeatures { buildConfig = true }
    if (project.findProperty("play") == "true") sourceSets.getByName("release").manifest.srcFile("src/play/AndroidManifest.xml")
    // STAR rule: a Play build must NEVER become a website/GitHub APK
    if (project.findProperty("play") == "true") gradle.taskGraph.whenReady { if (allTasks.any { it.project == project && it.name.matches(Regex("package(Release|Debug)")) }) throw GradleException("Play builds are .aab only: run bundleRelease -Pplay=true. Website APKs come from a normal build.") }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
