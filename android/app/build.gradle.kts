import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

fun resolvePublicConfig(key: String, defaultValue: String): String {
    val raw = localProps.getProperty(key)
        ?: System.getenv(key)
        ?: defaultValue
    return raw.trim().replace("\"", "\\\"")
}

android {
    namespace = "edu.shoolini.ysaicds.vault"
    compileSdk = 35

    defaultConfig {
        applicationId = "edu.shoolini.ysaicds.vault"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "2.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Public Supabase client configuration only (never store service_role or DB passwords here)
        val supabaseUrl = resolvePublicConfig(
            "SUPABASE_URL",
            "https://xtgoexpjjsgdxksmqwzs.supabase.co"
        )
        val supabasePublishableKey = resolvePublicConfig(
            "SUPABASE_PUBLISHABLE_KEY",
            "sb_publishable_N2BSC33dh3Pksd3xbG_Mog_FYOtjqCM"
        )

        buildConfigField("String", "SUPABASE_URL", "\"$supabaseUrl\"")
        buildConfigField("String", "SUPABASE_PUBLISHABLE_KEY", "\"$supabasePublishableKey\"")
        buildConfigField("String", "STORAGE_BUCKET", "\"ysaicds-vault-documents\"")
        buildConfigField("String", "BUILD_MAINTAINER", "\"Saurav Sharma\"")
        buildConfigField("String", "ORGANIZATION_NAME", "\"Yogananda School of AI, Computer and Data Sciences (YSAICDS)\"")
        buildConfigField("String", "INSTITUTION_NAME", "\"Shoolini University\"")
        buildConfigField("String", "REPOSITORY_URL", "\"https://github.com/Saurav-0002/YSAICDS-Vault\"")
        buildConfigField("String", "WEB_APP_URL", "\"https://ysaicds-vault.vercel.app/\"")
    }

    val keystoreProps = Properties().apply {
        val ksFile = rootProject.file("keystore.properties")
        if (ksFile.exists()) {
            ksFile.inputStream().use { load(it) }
        }
    }

    val releaseStorePath = (keystoreProps.getProperty("storeFile")
        ?: System.getenv("YSAICDS_KEYSTORE_PATH"))?.trim().orEmpty()
    val releaseStorePassword = (keystoreProps.getProperty("storePassword")
        ?: System.getenv("YSAICDS_KEYSTORE_PASSWORD"))?.trim().orEmpty()
    val releaseKeyAlias = (keystoreProps.getProperty("keyAlias")
        ?: System.getenv("YSAICDS_KEY_ALIAS"))?.trim().orEmpty()
    val releaseKeyPassword = (keystoreProps.getProperty("keyPassword")
        ?: System.getenv("YSAICDS_KEY_PASSWORD"))?.trim().orEmpty()

    val hasReleaseSigning = releaseStorePath.isNotEmpty() &&
        releaseStorePassword.isNotEmpty() &&
        releaseKeyAlias.isNotEmpty() &&
        releaseKeyPassword.isNotEmpty() &&
        rootProject.file(releaseStorePath).exists()

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = rootProject.file(releaseStorePath)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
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

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.kotlinx.serialization.json)

    implementation(platform(libs.supabase.bom))
    implementation(libs.supabase.auth)
    implementation(libs.supabase.postgrest)
    implementation(libs.supabase.storage)
    implementation(libs.ktor.client.android)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)

    debugImplementation(libs.androidx.compose.ui.tooling)
}
