import java.net.URI
import java.security.MessageDigest
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.g2806.androidutilities"
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "com.g2806.androidutilities"
        minSdk = 26
        targetSdk = 37
        versionCode = rootProject.extra["appVersionCode"] as Int
        versionName = rootProject.extra["appVersionName"] as String
    }

    signingConfigs {
        create("release") {
            // Keystore lives outside the repo (see apps/CLAUDE.md, "Firma de release").
            val f = File(System.getProperty("user.home"), ".gabrieli2806/signing/keystore.properties")
            if (f.exists()) {
                val p = Properties().apply { f.inputStream().use { load(it) } }
                storeFile = file(p.getProperty("storeFile"))
                storePassword = p.getProperty("storePassword")
                keyAlias = p.getProperty("keyAlias")
                keyPassword = p.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            val release = signingConfigs.getByName("release")
            if (release.storeFile != null) signingConfig = release
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // The app speaks these two; the libraries bring dozens.
    androidResources.localeFilters += listOf("en", "es")

    // Bouncy Castle's jars (through Kadb) each carry one.
    packaging.resources.merges += "META-INF/LICENSE.md"

    buildFeatures {
        compose = true
        aidl = true
        buildConfig = true
    }
}

/** Downloads scrcpy's official server and checks its SHA-256, so the compiled file is not in the repo. */
abstract class FetchScrcpyServer : DefaultTask() {
    @get:Input abstract val version: Property<String>
    @get:Input abstract val sha256: Property<String>
    @get:OutputDirectory abstract val outputDir: DirectoryProperty

    @TaskAction
    fun run() {
        val v = version.get()
        val bytes = URI("https://github.com/Genymobile/scrcpy/releases/download/v$v/scrcpy-server-v$v").toURL().openStream().use { it.readBytes() }
        val hash = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        check(hash.equals(sha256.get(), ignoreCase = true)) { "The downloaded scrcpy server's SHA-256 is $hash, expected ${sha256.get()}." }
        outputDir.file("scrcpy-server").get().asFile.writeBytes(bytes)
    }
}

val fetchScrcpyServer = tasks.register<FetchScrcpyServer>("fetchScrcpyServer") {
    // The same version as ScrcpyServer.VERSION in :shared: the server refuses any other client.
    version = "5.2"
    sha256 = "24C077CB675B72ADFA759E9D46A561585201A999FBA172E196DE85C71AAE7E56"
}

androidComponents.onVariants { variant ->
    variant.sources.assets?.addGeneratedSourceDirectory(fetchScrcpyServer, FetchScrcpyServer::outputDir)
}

dependencies {
    implementation(project(":shared"))

    implementation("androidx.core:core-ktx:1.20.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.11.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
    implementation("androidx.activity:activity-compose:1.13.1")
    // Installs the baseline profiles that Compose ships, also for adb or sideloaded installs.
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")

    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.datastore:datastore-preferences:1.3.0")

    // The adb client: pairs, connects and opens streams to the other device's adbd (Apache 2.0).
    // Without spake2-java, which is GPL-3.0: :shared has our own Spake2Context in its place.
    implementation("com.flyfishxu:kadb:2.2.0") { exclude(group = "com.github.Flyfish233", module = "spake2-java") }
    // 2.2.0 is not in Maven Central yet.
    implementation("com.flyfishxu:kadb-mdns:2.1.4")
    // TLS 1.3 for pairing on Android 8 and 9, whose own Conscrypt lacks it.
    implementation("org.conscrypt:conscrypt-android:2.10.0")

    // Draws the pairing QR code (Apache 2.0).
    implementation("com.google.zxing:core:3.6.0")

    // Shizuku (Apache 2.0): the utilities on this very phone, as its shell user.
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")

    testImplementation("junit:junit:4.13.2")
}
