plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// 업데이트 번호: GitHub Actions에서 빌드할 때마다 1씩 올라갑니다.
val buildNo = (System.getenv("BUILD_NUMBER") ?: "1").toInt()
// 업데이트를 확인할 GitHub 저장소 (소유자/이름)
val updateRepo = (project.findProperty("updateRepo") as String?) ?: "jejumoolay/village-cars"

android {
    namespace = "kr.village.cars"
    compileSdk = 35

    defaultConfig {
        applicationId = "kr.village.cars"
        minSdk = 24
        targetSdk = 35
        versionCode = buildNo
        versionName = "1.$buildNo"
        buildConfigField("String", "UPDATE_REPO", "\"$updateRepo\"")
        // 휴대폰용(ARM)만 넣어 파일 크기를 줄입니다.
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    signingConfigs {
        create("release") {
            // 저장소 비밀값(KEYSTORE_PASSWORD)이 있으면 그것을, 없으면 기본값을 씁니다.
            storeFile = file(System.getenv("KEYSTORE_FILE") ?: "release.jks")
            storePassword = System.getenv("KEYSTORE_PASSWORD") ?: "villagecars"
            keyAlias = System.getenv("KEY_ALIAS") ?: "village"
            keyPassword = System.getenv("KEY_PASSWORD") ?: "villagecars"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
        debug {
            signingConfig = signingConfigs.getByName("release")
        }
    }
    buildFeatures { buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    val camerax = "1.4.1"
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    implementation("androidx.camera:camera-camera2:$camerax")
    implementation("androidx.camera:camera-lifecycle:$camerax")
    implementation("androidx.camera:camera-view:$camerax")
    // 휴대폰 안에서(인터넷 없이) 한글 번호판 글자를 읽는 Google ML Kit
    implementation("com.google.mlkit:text-recognition-korean:16.0.1")
    testImplementation("junit:junit:4.13.2")
}
