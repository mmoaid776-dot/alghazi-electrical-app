import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val ksProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "com.alghazi.pro"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.alghazi.pro"
        minSdk = 24
        targetSdk = 35
        versionCode = 31
        versionName = "3.0.1"
    }

    // التوقيع: من keystore.properties محلياً، أو من متغيرات البيئة في البناء السحابي (GitHub Actions)
    val storeFileProp = ksProps.getProperty("storeFile") ?: System.getenv("KEYSTORE_FILE")
    signingConfigs {
        create("release") {
            if (storeFileProp != null) {
                storeFile = rootProject.file(storeFileProp)
                storeType = "PKCS12"
                storePassword = ksProps.getProperty("storePassword") ?: System.getenv("KEYSTORE_PASSWORD")
                keyAlias = ksProps.getProperty("keyAlias") ?: System.getenv("KEY_ALIAS")
                keyPassword = ksProps.getProperty("keyPassword") ?: System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (storeFileProp != null) signingConfig = signingConfigs.getByName("release")
        }
        debug { applicationIdSuffix = ".debug" }
    }

    buildFeatures { compose = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    packaging { resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" } }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.13.1")
}
