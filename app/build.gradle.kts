plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
val generatedVelaAssets = layout.buildDirectory.dir("generated/velaAssets")
val generatedAudioTestAssets = layout.buildDirectory.dir("generated/velaAudioTestAssets")
val qaVoiceLibrary = providers.gradleProperty("velaQaVoiceLibrary")
val prepareVelaAssets by tasks.registering(Exec::class) {
    val script = rootProject.file("scripts/prepare_audio_assets.py")
    inputs.file(script)
    inputs.files(listOf("scripts/audio_inventory.py", "scripts/audio_android_oracle.py", "scripts/qa_voice_041.py", "docs/localization/MASTER_DICTIONARY.csv", "docs/localization/audio-inventory-approval.json", "docs/localization/audio-required-references.json", "docs/VERSION_C_CONTROL.md").map { rootProject.file(it) })
    inputs.dir("src/main/res")
    inputs.dir("src/main/java")
    inputs.file("src/main/AndroidManifest.xml")
    inputs.property("qaProvenanceSha256", providers.environmentVariable("VELA_QA_PROVENANCE_SHA256").orElse(""))
    inputs.file(rootProject.file("design/VELA_M03_HANDOVER_v1.0.0.zip"))
    inputs.dir("src/main/assets")
    inputs.dir("src/main/audio_library")
    inputs.property("qaVoiceLibrary", qaVoiceLibrary.orElse(""))
    if (qaVoiceLibrary.isPresent) {
        inputs.dir(rootProject.file(qaVoiceLibrary.get()))
    }
    outputs.dir(generatedVelaAssets)
    outputs.dir(generatedAudioTestAssets)
    workingDir(rootProject.projectDir)
    val args = mutableListOf("python3", script.absolutePath, "--output", generatedVelaAssets.get().asFile.absolutePath, "--oracle-output", generatedAudioTestAssets.get().asFile.absolutePath)
    if (qaVoiceLibrary.isPresent) args.addAll(listOf("--qa-library", rootProject.file(qaVoiceLibrary.get()).absolutePath))
    commandLine(args)
}
val verifyLicensedAudio by tasks.registering(Exec::class) {
    doFirst { check(!qaVoiceLibrary.isPresent) { "Release blocked: QA-only voice overlay" } }
    workingDir(rootProject.projectDir)
    commandLine("python3", rootProject.file("scripts/prepare_audio_assets.py").absolutePath, "--require-licensed")
}
android {
    namespace = "com.velaelina.cards"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.velaelina.cards"
        minSdk = 24
        targetSdk = 36
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Explicit test contract, selected by the build invocation, never inferred from packaged assets.
        testInstrumentationRunnerArguments["velaQaVoicePack"] = qaVoiceLibrary.isPresent.toString()
        versionCode = 11
        versionName = "0.3.8-ve-b3"
    }
    buildTypes {
        debug { applicationIdSuffix = ".debug"; versionNameSuffix = "-debug" }
        release { isMinifyEnabled = false }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    sourceSets.getByName("main").assets.setSrcDirs(listOf(generatedVelaAssets.get().asFile))
    sourceSets.getByName("androidTest").assets.setSrcDirs(listOf(generatedAudioTestAssets.get().asFile))
}
tasks.named("preBuild").configure { dependsOn(prepareVelaAssets) }
tasks.matching { it.name.endsWith("AndroidTestAssets") }.configureEach { dependsOn(prepareVelaAssets) }
tasks.matching { it.name == "preReleaseBuild" || it.name == "assembleRelease" || it.name == "bundleRelease" }.configureEach { dependsOn(verifyLicensedAudio) }
dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.05.01"))
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation(platform("androidx.compose:compose-bom:2025.05.01"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test:runner:1.6.2")
}
