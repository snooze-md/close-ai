plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.ja3far.ai"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.ja3far.ai"
        minSdk = 24
        targetSdk = 35
        versionCode = 2
        versionName = "1.1"
    }

    // ✦ JA3FAR DEVELOPER ✦ توحيد إصدار Java عشان Gradle مايحصلش تعارض
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    // ✦ JA3FAR DEVELOPER ✦ خلي Kotlin يشتغل بنفس إصدار Java
    jvmToolchain(17)
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    debugImplementation("androidx.compose.ui:ui-tooling")
}

// ✦ JA3FAR DEVELOPER ✦
// ⏤͟͟͞͞⸙ְ̻࠭🐤ᩙ 𝐉3𝐈𝐅𝐀𝐑 𑂘⃘۪〬🫐ᩙ⸙ְ̻࠭
// https://whatsapp.com/channel/0029Vb7s0xvGJP8DmjzHGb2L
