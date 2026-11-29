plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.curlyahn.dotverse"
    compileSdk = 35

    // 릴리즈 버전: 태그 v1.2.3 → versionName 1.2.3, versionCode 10203
    val releaseVersion = (System.getenv("RELEASE_VERSION") ?: "1.0.0").removePrefix("v")
    val (vMajor, vMinor, vPatch) = (releaseVersion.split(".").map { it.toIntOrNull() ?: 0 } + listOf(0, 0, 0)).take(3)

    defaultConfig {
        applicationId = "com.curlyahn.dotverse"
        minSdk = 26
        targetSdk = 35
        versionCode = vMajor * 10000 + vMinor * 100 + vPatch
        versionName = releaseVersion
    }

    signingConfigs {
        // 테스트용 고정 디버그 키
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        // 릴리즈 키: 파일은 비밀번호로 잠겨 있고, 비밀번호는 GitHub Secret(RELEASE_KEY_PASSWORD)에만 있음
        create("release") {
            val pw = System.getenv("RELEASE_KEY_PASSWORD").orEmpty()
            storeFile = file("release.p12")
            storeType = "pkcs12"
            storePassword = pw
            keyAlias = "dotverse"
            keyPassword = pw
        }
    }

    buildTypes {
        debug {
            // 테스트 앱은 이름과 패키지를 따로 써서 정식 앱과 함께 설치 가능
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-test.${System.getenv("GITHUB_RUN_NUMBER") ?: "0"}"
            resValue("string", "app_name", "닷버스 테스트")
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            isMinifyEnabled = false
            resValue("string", "app_name", "닷버스")
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }

    // bible.db 는 압축하지 않고 넣어서 처음 복사가 빠르게
    androidResources { noCompress += "db" }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.5")

    val room = "2.6.1"
    implementation("androidx.room:room-runtime:$room")
    implementation("androidx.room:room-ktx:$room")
    ksp("androidx.room:room-compiler:$room")
}
