plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Signierung nur mit dem geheimen Upload-Schlüssel aus den GitHub Secrets (wie bei Hitradar)
val keystoreFile = System.getenv("UPLOAD_KEYSTORE_FILE")?.let { file(it) }
val hasSigning = keystoreFile?.exists() == true

// Web-Adresse von FamilienZeit (App Links, Einladungen, Web-Oberfläche). Die frühere Adresse steht zusätzlich im Manifest
// und bleibt auf dem Server gültig (server/einrichten.sh).
val webHost = "familienzeit-app.duckdns.org"
// Server der App. Für Tests auf dem Emulator kann ein eigener (lokaler) Server angegeben werden: -PserverAdresse=http://10.0.2.2:8399
val serverAdresse = (findProperty("serverAdresse") as String?)?.ifBlank { null } ?: "https://$webHost"
// APK zum direkten Verschicken (-PkleineApk): nur Bibliotheken für Handys, nicht für Intel-Geräte, und zusammengepackt.
// Das macht sie rund 40 statt 144 MB groß. Google Play liefert ohnehin nur, was das Gerät braucht.
val kleineApk = hasProperty("kleineApk")
// Nur zum Aufnehmen des Startprofils (Workflow „Tempo“): Release ohne R8, damit die Namen im Profil lesbar sind
val ohneVerkleinerung = hasProperty("ohneVerkleinerung")
// Test-Server für die Unit-Tests (Abgleich gegen ein frisches PocketBase), leer = diese Tests überspringen
val testServer = System.getenv("FZ_TEST_SERVER").orEmpty()

android {
    namespace = "de.gamingdoodz.familienzeit"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "de.gamingdoodz.familienzeit"
        minSdk = 26
        targetSdk = 37
        versionCode = System.getenv("VERSION_CODE")?.toIntOrNull() ?: 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Ältere 32-Bit-Intel-Geräte gibt es praktisch nicht mehr; spart Platz (Spracherkennung bringt eigene Bibliotheken mit)
        ndk { abiFilters += if (kleineApk) listOf("arm64-v8a", "armeabi-v7a") else listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
        buildConfigField("String", "SERVER", "\"$serverAdresse\"")
        // Name fürs Impressum: steht nicht im öffentlichen Code, der Build auf main setzt ihn ein (werkzeuge/anbieter.sh)
        buildConfigField("String", "ANBIETER", "\"${System.getenv("ANBIETER").orEmpty().ifBlank { "gamingdoodz" }}\"")
        buildConfigField("String", "WEB_HOST", "\"$webHost\"")
        manifestPlaceholders["webHost"] = webHost
        // Klartext (http) nur, wenn ausdrücklich ein lokaler Test-Server gewählt ist
        manifestPlaceholders["klartext"] = serverAdresse.startsWith("http://").toString()
    }

    signingConfigs {
        if (hasSigning) {
            create("upload") {
                storeFile = keystoreFile
                storePassword = System.getenv("UPLOAD_KEYSTORE_PASSWORD")
                keyAlias = "upload"
                keyPassword = System.getenv("UPLOAD_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            // Debug-Apps dürfen auch einen lokalen Test-Server ohne https erreichen (Tests, Emulator)
            manifestPlaceholders["klartext"] = "true"
        }
        release {
            isMinifyEnabled = !ohneVerkleinerung
            isShrinkResources = !ohneVerkleinerung
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (hasSigning) signingConfig = signingConfigs.getByName("upload")
        }
    }

    packaging { jniLibs { useLegacyPackaging = kleineApk } }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // Bilder der App (Screenshots) entstehen in Tests ohne Handy, siehe app/src/test.
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.systemProperty("roborazzi.test.record", "true")
                it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
                it.systemProperty("user.timezone", "Europe/Berlin")
                it.systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2/")
                it.maxHeapSize = "2g"
                it.jvmArgs("--add-opens=java.base/java.net=ALL-UNNAMED") // PATCH in Tests (siehe Server.methodeSetzen)
                // Ohne Test-Server eine unerreichbare Adresse: Tests und Bilder dürfen am echten Server keine Konten anlegen
                it.systemProperty("familienzeit.server", testServer.ifBlank { "http://127.0.0.1:9" })
                it.systemProperty("familienzeit.testserver", testServer)
                // Bilder nur im Workflow „Bilder“ (dauert lange); sonst alle Tests
                if (project.hasProperty("ohneBilder")) it.exclude("**/*Bilder*")
                it.testLogging {
                    events("failed")
                    exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
                }
            }
        }
    }
}

// Schulferien (server/daten/ferien.json) liegen der App bei; dieselbe Datei liefert der Server für Updates.
androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addStaticSourceDirectory("../server/daten")
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.work.runtime) // Abgleich im Hintergrund, wenn Änderungen warten
    implementation(libs.androidx.glance.appwidget) // Widgets für den Startbildschirm
    implementation(libs.zxing.core) // QR-Code für Einladungen
    // QR-Scanner ohne Google-Dienste: Kamera + ZXing, alles auf dem Handy
    implementation(libs.camerax.camera2)
    implementation(libs.camerax.lifecycle)
    implementation(libs.camerax.view)
    // Termine vom Foto: freie Texterkennung auf dem Handy (PaddleOCR-Modelle, nur auf Wunsch geladen; ONNX Runtime, MIT)
    implementation(libs.onnxruntime)
    // Termin per Sprache ohne Google-Dienste: Erkennung auf dem Handy (Vosk, Apache 2.0), Sprachpaket nur auf Wunsch laden
    implementation(libs.vosk.android) { artifact { type = "aar" } }
    implementation(libs.jna) { artifact { type = "aar" } }
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.org.json)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.work.testing)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)

    // Rundgang auf dem Emulator (Workflow „Emulator“)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.espresso)
}
