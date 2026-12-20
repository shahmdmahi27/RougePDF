import groovy.json.JsonSlurper

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.room)
    alias(libs.plugins.aboutlibraries.android)
    alias(libs.plugins.gradle.play.publisher)
}

fun propOrEnv(propName: String, envName: String, default: String = ""): String = providers.gradleProperty(propName).orNull
    ?: providers.environmentVariable(envName).orNull
    ?: default

val releaseVersionName = propOrEnv("rougepdf.versionName", "ROUGEPDF_VERSION_NAME", "1.0.0-dev")
val releaseVersionCode = propOrEnv("rougepdf.versionCode", "ROUGEPDF_VERSION_CODE", "1000000").toInt()
val billingUiEnabled = propOrEnv("rougepdf.billingUiEnabled", "ROUGEPDF_BILLING_UI_ENABLED", "true").toBoolean()
val allowDryRunAdIds = propOrEnv("rougepdf.allowDryRunAdIds", "ROUGEPDF_ALLOW_DRY_RUN_AD_IDS", "false").toBoolean()

// Google official sample AdMob IDs (debug/CI only — NEVER shipped in release)
val sampleAppId = "ca-app-pub-3940256099942544~3347511713"
val sampleBannerId = "ca-app-pub-3940256099942544/6300978111"
val sampleNativeId = "ca-app-pub-3940256099942544/2247696110"
val sampleInterstitialId = "ca-app-pub-3940256099942544/1033173712"

val releaseAppId = propOrEnv("rougepdf.admobAppId", "ADMOB_APP_ID", sampleAppId)
val releaseBannerId = propOrEnv("rougepdf.admobBannerId", "ADMOB_BANNER_ID", sampleBannerId)
val releaseNativeId = propOrEnv("rougepdf.admobNativeId", "ADMOB_NATIVE_ID", sampleNativeId)
val releaseInterstitialId = propOrEnv("rougepdf.admobInterstitialId", "ADMOB_INTERSTITIAL_ID", sampleInterstitialId)

val keystorePath = propOrEnv("rougepdf.keystorePath", "KEYSTORE_PATH", "")
val keystorePassword = propOrEnv("rougepdf.keystorePassword", "KEYSTORE_PASSWORD", "")
val keyAliasValue = propOrEnv("rougepdf.keyAlias", "KEY_ALIAS", "")
val keyPasswordValue = propOrEnv("rougepdf.keyPassword", "KEY_PASSWORD", "")

android {
    namespace = "com.shahmdmahi.rougepdf"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.shahmdmahi.rougepdf"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = releaseVersionCode
        versionName = releaseVersionName
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("boolean", "BILLING_UI_ENABLED", billingUiEnabled.toString())
        buildConfigField("String", "PRIVACY_POLICY_URL", "\"https://shahmdmahi27.github.io/RougePDF/privacy/\"")
        buildConfigField("String", "TERMS_URL", "\"https://shahmdmahi27.github.io/RougePDF/terms/\"")
    }

    signingConfigs {
        if (keystorePath.isNotEmpty() && file(keystorePath).exists()) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = keystorePassword
                keyAlias = keyAliasValue
                keyPassword = keyPasswordValue
            }
        }
    }

    buildTypes {
        debug {
            manifestPlaceholders["admobAppId"] = sampleAppId
            buildConfigField("String", "ADMOB_BANNER_ID", "\"$sampleBannerId\"")
            buildConfigField("String", "ADMOB_NATIVE_ID", "\"$sampleNativeId\"")
            buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"$sampleInterstitialId\"")
            buildConfigField("boolean", "USE_SAMPLE_ADS", "true")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            manifestPlaceholders["admobAppId"] = releaseAppId
            buildConfigField("String", "ADMOB_BANNER_ID", "\"$releaseBannerId\"")
            buildConfigField("String", "ADMOB_NATIVE_ID", "\"$releaseNativeId\"")
            buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"$releaseInterstitialId\"")
            buildConfigField("boolean", "USE_SAMPLE_ADS", "false")
            ndk {
                debugSymbolLevel = "FULL"
            }
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
        aidl = false
        shaders = false
    }

    packaging {
        resources {
            excludes += listOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/DEPENDENCIES",
                "/META-INF/INDEX.LIST",
            )
        }
    }

    lint {
        abortOnError = true
        warningsAsErrors = false
        checkReleaseBuilds = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    bundle {
        language {
            enableSplit = false
        }
    }
}

kotlin {
    jvmToolchain(17)
}

room {
    schemaDirectory("$projectDir/schemas")
}

aboutLibraries {
    export {
        outputFile = file("src/main/res/raw/aboutlibraries.json")
        excludeFields.addAll("generated")
    }
}

play {
    track.set(propOrEnv("rougepdf.playTrack", "PLAY_TRACK", "internal"))
    defaultToAppBundles.set(true)
    val saPath = propOrEnv("rougepdf.playServiceAccountJson", "PLAY_SERVICE_ACCOUNT_JSON_PATH", "")
    if (saPath.isNotEmpty() && file(saPath).exists()) {
        serviceAccountCredentials.set(file(saPath))
    }
}

// Fail any release build containing Google sample AdMob IDs or empty IDs
val verifyReleaseAdIds = tasks.register("verifyReleaseAdIds") {
    group = "verification"
    description = "Fails release builds if any Google sample or blank AdMob ID is configured."
    val ids = mapOf(
        "ADMOB_APP_ID" to releaseAppId,
        "ADMOB_BANNER_ID" to releaseBannerId,
        "ADMOB_NATIVE_ID" to releaseNativeId,
        "ADMOB_INTERSTITIAL_ID" to releaseInterstitialId,
    )
    val dryRunAllowed = allowDryRunAdIds
    doLast {
        if (dryRunAllowed) {
            logger.warn("verifyReleaseAdIds bypassed via rougepdf.allowDryRunAdIds=true (dry run only).")
            return@doLast
        }
        val bad = ids.filterValues { value ->
            value.isBlank() || value.contains("3940256099942544")
        }
        if (bad.isNotEmpty()) {
            throw GradleException(
                "Release build blocked: sample or empty AdMob IDs detected for ${bad.keys}. " +
                    "Supply real IDs via Gradle properties or CI secrets.",
            )
        }
    }
}

tasks.configureEach {
    if (name == "preReleaseBuild") {
        dependsOn(verifyReleaseAdIds)
    }
}

// Verify merged release manifest permissions match the exact allowed set
tasks.register("verifyMergedManifestPermissions") {
    group = "verification"
    description = "Checks that the merged release manifest declares only approved permissions."
    dependsOn("processReleaseManifest")
    val manifestFile = layout.buildDirectory.file("intermediates/merged_manifests/release/processReleaseManifest/AndroidManifest.xml")
    val allowedPermissions = setOf(
        "android.permission.INTERNET",
        "android.permission.ACCESS_NETWORK_STATE",
        "com.google.android.gms.permission.AD_ID",
        "android.permission.ACCESS_ADSERVICES_AD_ID",
        "android.permission.ACCESS_ADSERVICES_ATTRIBUTION",
        "android.permission.ACCESS_ADSERVICES_TOPICS",
        "android.permission.CAMERA",
        "com.android.vending.BILLING",
        "com.shahmdmahi.rougepdf.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
        "android.permission.WAKE_LOCK",
        "com.google.android.finsky.permission.BIND_GET_INSTALL_REFERRER_SERVICE",
    )
    // Hard-forbidden permissions regardless of SDK merges
    val forbiddenPermissions = setOf(
        "android.permission.MANAGE_EXTERNAL_STORAGE",
        "android.permission.READ_EXTERNAL_STORAGE",
        "android.permission.WRITE_EXTERNAL_STORAGE",
        "android.permission.READ_MEDIA_IMAGES",
        "android.permission.READ_MEDIA_VIDEO",
        "android.permission.READ_MEDIA_AUDIO",
        "android.permission.ACCESS_FINE_LOCATION",
        "android.permission.ACCESS_COARSE_LOCATION",
        "android.permission.RECORD_AUDIO",
        "android.permission.READ_CONTACTS",
    )
    val targetApi = libs.versions.targetSdk.get().toInt()
    doLast {
        val file = manifestFile.get().asFile
        if (!file.exists()) {
            throw GradleException("Merged release manifest not found at $file")
        }
        val text = file.readText()
        if (text.contains("android:debuggable=\"true\"")) {
            throw GradleException("Release manifest must not be debuggable.")
        }
        if (targetApi < 36) {
            throw GradleException("targetSdk $targetApi < Play minimum 36")
        }
        val permRegex = Regex("""<uses-permission[^>]*android:name="([^"]+)"""")
        val found = permRegex.findAll(text).map { it.groupValues[1] }.toSet()
        val forbidden = found.intersect(forbiddenPermissions)
        if (forbidden.isNotEmpty()) {
            throw GradleException("Forbidden permissions in merged release manifest: $forbidden")
        }
        val unexpected = found - allowedPermissions
        if (unexpected.isNotEmpty()) {
            throw GradleException("Unexpected permissions in merged release manifest: $unexpected (found: $found)")
        }
        logger.lifecycle("Merged release manifest permissions OK: ${found.sorted()} (targetSdk=$targetApi, debuggable=false)")
    }
}

// Verify open-source dependency licenses against allowed policy
tasks.register("verifyLicenseCompliance") {
    group = "verification"
    description = "Fails build if any dependency carries GPL, AGPL, LGPL, SSPL, or non-commercial license."
    dependsOn("prepareLibraryDefinitionsDebug")
    val jsonFile = layout.projectDirectory.file("src/main/res/raw/aboutlibraries.json")
    val generatedJsonFile = layout.buildDirectory.file("generated/aboutLibraries/debug/res/raw/aboutlibraries.json")
    val forbiddenTokens = listOf("gpl", "agpl", "lgpl", "sspl", "non-commercial", "nc-", "commons clause")
    doLast {
        val file = when {
            generatedJsonFile.get().asFile.exists() -> generatedJsonFile.get().asFile
            jsonFile.asFile.exists() -> jsonFile.asFile
            else -> throw GradleException("aboutlibraries.json not generated at ${generatedJsonFile.get().asFile} or ${jsonFile.asFile}")
        }
        if (file != jsonFile.asFile) {
            jsonFile.asFile.parentFile.mkdirs()
            file.copyTo(jsonFile.asFile, overwrite = true)
        }
        @Suppress("UNCHECKED_CAST")
        val root = JsonSlurper().parseText(file.readText()) as Map<String, Any?>

        @Suppress("UNCHECKED_CAST")
        val libraries = root["libraries"] as? List<Map<String, Any?>> ?: emptyList()
        val violations = mutableListOf<String>()
        for (lib in libraries) {
            val id = lib["uniqueId"]?.toString().orEmpty()

            @Suppress("UNCHECKED_CAST")
            val licenses = lib["licenses"] as? List<String> ?: emptyList()
            for (licRaw in licenses) {
                val lic = licRaw.lowercase()
                val isBad = forbiddenTokens.any { token ->
                    lic.contains(token) && !(token == "gpl" && lic.contains("classpath"))
                }
                if (isBad) {
                    violations.add("$id -> $lic")
                }
            }
        }
        if (violations.isNotEmpty()) {
            throw GradleException("Forbidden licenses detected:\n${violations.joinToString("\n")}")
        }
        logger.lifecycle("License compliance OK across ${libraries.size} libraries.")
    }
}

dependencies {
    implementation(project(":pdf-engine"))
    implementation(project(":core-ads"))
    implementation(project(":core-billing"))

    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.documentfile)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.window)
    implementation(libs.androidx.profileinstaller)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.process)

    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material3.window.size)
    implementation(libs.androidx.compose.material3.adaptive.nav)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.hilt.android)
    ksp(libs.hilt.android.compiler)
    implementation(libs.androidx.hilt.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)

    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.coil.compose)
    implementation(libs.aboutlibraries.core)
    implementation(libs.play.review.ktx)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.leakcanary.android)

    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.robolectric)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(composeBom)
    testImplementation(libs.androidx.compose.ui.test.junit4)

    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.espresso.core)
}
