import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val signingPropsFile = listOfNotNull(
    System.getenv("ANDROID_USER_HOME")?.let { file("$it/signing.properties") },
    rootProject.projectDir.parentFile?.let { file("${it.absolutePath}/android-home/signing.properties") },
).firstOrNull { it.exists() }

val signingProps = Properties().apply {
    if (signingPropsFile != null) {
        signingPropsFile.inputStream().use { load(it) }
    }
}

android {
    namespace = "com.tiendakids.studiocam"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.tiendakids.studiocam"
        minSdk = 26
        targetSdk = 35
        versionCode = 15
        versionName = "0.11.1"
        buildConfigField("String", "UPDATE_BASE_URL", "\"https://tienda-kids-studio.pages.dev\"")
        buildConfigField("String", "AI_DESCRIBE_URL", "\"https://tienda-kids-studio-ai.my-store-app.workers.dev/api/describe-garment\"")
        buildConfigField("String", "AI_RETOUCH_URL", "\"https://tienda-kids-studio-ai.my-store-app.workers.dev/api/retouch-garment\"")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (signingPropsFile != null && signingProps.containsKey("storeFile")) {
            create("release") {
                storeFile = file(signingProps.getProperty("storeFile"))
                storePassword = signingProps.getProperty("storePassword")
                keyAlias = signingProps.getProperty("keyAlias")
                keyPassword = signingProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            if (signingConfigs.findByName("release") != null) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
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

    buildFeatures {
        compose = true
        buildConfig = true
    }

    lint {
        abortOnError = false
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.androidx.camera.extensions)

    implementation(libs.mlkit.subject.segmentation)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)

    testImplementation(libs.junit)
    debugImplementation(libs.androidx.ui.tooling)
}
