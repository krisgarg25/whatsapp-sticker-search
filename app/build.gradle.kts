import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Release signing details live in keystore.properties, which stays out of git
// (see keystore.properties.example). Without that file, release builds are left unsigned.
val keystore = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "app.stickerfind"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.stickerfind"
        minSdk = 29
        targetSdk = 36
        versionCode = 14
        versionName = "0.9"

        // The languages the app is written in (see ui/Languages.kt). Leaves out the hundred others the
        // libraries bring, so a dialog never mixes two.
        resourceConfigurations += listOf("en", "hi", "b+hi+Latn", "bn", "mr", "ta", "ur", "ar", "in", "es", "pt", "tr", "fr", "de", "it", "ru")
    }

    // Google Play would otherwise send each phone its own language only, and the one chosen in Settings wouldn't be there.
    bundle {
        language {
            enableSplit = false
        }
    }

    // The bundled models are large, so build one APK per CPU type: arm64 for current phones,
    // armeabi-v7a for older 32-bit ones, x86_64 for the emulator.
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64")
            isUniversalApk = false
        }
    }
    androidResources {
        // Stored as they are: the models are read in place, and so are the sticker packs WhatsApp asks for.
        noCompress += listOf("onnx", "webp", "opus")
    }

    signingConfigs {
        if (keystore.isNotEmpty()) {
            create("release") {
                storeFile = rootProject.file(keystore.getProperty("storeFile"))
                storePassword = keystore.getProperty("storePassword")
                keyAlias = keystore.getProperty("keyAlias")
                keyPassword = keystore.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        // Shortcuts have to spell out the app they belong to, and a debug build goes by another name.
        all {
            resValue("string", "package_name", "app.stickerfind")
            // Sticker Search's own entry and places in AdMob. These ids are public: they are in every copy of the app.
            resValue("string", "admob_app_id", "ca-app-pub-3934456397862731~8767099965")
            resValue("string", "ad_unit_stickers", "ca-app-pub-3934456397862731/1657574161")
            resValue("string", "ad_unit_sounds", "ca-app-pub-3934456397862731/8122589369")
            resValue("string", "ad_unit_sticker", "ca-app-pub-3934456397862731/9915689788")
            // Videos that are always asked about first. A build with an empty one simply doesn't offer it.
            resValue("string", "ad_unit_video", "ca-app-pub-3934456397862731/2056334889")
            resValue("string", "ad_unit_day_off", "ca-app-pub-3934456397862731/1298833168")
        }
        // Installs next to the copy from Google Play instead of clashing with it, so a phone that
        // has the real app can also run a build being tried out.
        debug {
            applicationIdSuffix = ".dev"
            versionNameSuffix = "-dev"
            resValue("string", "package_name", "app.stickerfind.dev")
            // Google's sample app and ads. Real ones must never be shown to, or tapped by, whoever builds the app.
            resValue("string", "admob_app_id", "ca-app-pub-3940256099942544~3347511713")
            resValue("string", "ad_unit_stickers", "ca-app-pub-3940256099942544/2247696110")
            resValue("string", "ad_unit_sounds", "ca-app-pub-3940256099942544/2247696110")
            resValue("string", "ad_unit_sticker", "ca-app-pub-3940256099942544/2247696110")
            resValue("string", "ad_unit_video", "ca-app-pub-3940256099942544/5224354917")
            resValue("string", "ad_unit_day_off", "ca-app-pub-3940256099942544/5224354917")
        }
        release {
            // Leaves out the library code the app never uses: a smaller download that starts faster.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
        // The real thing's speed under the debug build's name: for measuring, and for trying on a phone
        // that has the app from Google Play. Never for people.
        create("tryout") {
            initWith(getByName("release"))
            applicationIdSuffix = ".dev"
            versionNameSuffix = "-try"
            isProfileable = true
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
            resValue("string", "package_name", "app.stickerfind.dev")
            // Google's sample app and ads. Real ones must never be shown to, or tapped by, whoever builds the app.
            resValue("string", "admob_app_id", "ca-app-pub-3940256099942544~3347511713")
            resValue("string", "ad_unit_stickers", "ca-app-pub-3940256099942544/2247696110")
            resValue("string", "ad_unit_sounds", "ca-app-pub-3940256099942544/2247696110")
            resValue("string", "ad_unit_sticker", "ca-app-pub-3940256099942544/2247696110")
            resValue("string", "ad_unit_video", "ca-app-pub-3940256099942544/5224354917")
            resValue("string", "ad_unit_day_off", "ca-app-pub-3940256099942544/5224354917")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation("com.google.android.material:material:1.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // On-device models, bundled in the APK (no download at runtime)
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("com.google.mlkit:text-recognition-devanagari:16.0.1")
    implementation("com.google.mlkit:face-detection:16.1.7")
    // Runs the picture-search (CLIP) and face models in assets/models
    // 1.22 is the first with 16 KB pages. From 1.30 it asks for internet access and brings a telemetry
    // sender, which has no place in this app: stay below that.
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.22.0")

    // The one ad in the sticker list and the one under the sounds, for people who said yes to ads.
    // Nothing in either library runs before that; see ads/Ads.kt.
    implementation("com.google.android.libraries.ads.mobile.sdk:ads-mobile-sdk:1.7.0")
    implementation("com.google.android.ump:user-messaging-platform:4.0.0")

    // Asks the Play Store on the phone whether there is a newer version, and has it fetched (update/Updates.kt).
    implementation("com.google.android.play:app-update:2.1.0")

    testImplementation("junit:junit:4.13.2")
}
