import java.net.URI
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Key bản đồ Vietmap để trong local.properties (không commit): VIETMAP_API_KEY=...
val local = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

android {
    namespace = "com.pbl4.food"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.pbl4.food"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
        // Emulator thấy máy host ở 10.0.2.2. Máy thật: API_URL=http://<IP-LAN>:8080 trong local.properties
        // (hoặc ./gradlew installDebug -PapiUrl=...)
        val apiUrl = (project.findProperty("apiUrl") as String?) ?: local.getProperty("API_URL") ?: "http://10.0.2.2:8080"
        buildConfigField("String", "API_URL", "\"$apiUrl\"")
        // AI đọc camera (python demo_web.py): mặc định cùng máy với backend, cổng 8002, giống VITE_AI_URL của web.
        // Khác máy: AI_URL=http://<IP>:8002 trong local.properties (hoặc -PaiUrl=...). Cắm cáp: adb reverse tcp:8002 tcp:8002
        val aiUrl = (project.findProperty("aiUrl") as String?) ?: local.getProperty("AI_URL")
            ?: URI(apiUrl).let { "${it.scheme}://${it.host}:8002" }
        buildConfigField("String", "AI_URL", "\"$aiUrl\"")
        buildConfigField("String", "VIETMAP_API_KEY", "\"${local.getProperty("VIETMAP_API_KEY", "")}\"")
        buildConfigField("String", "VIETMAP_SERVICES_KEY", "\"${local.getProperty("VIETMAP_SERVICES_KEY", "")}\"")
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.ui)
    implementation(libs.vietmap) // SDK Vietmap (bản sửa từ MapLibre): đọc được tile vector đã mã hoá của Vietmap
    // POM của SDK Vietmap không khai báo dependency: tự thêm các thư viện nó dùng, thiếu là crash lúc chạy
    implementation(libs.vietmap.geojson)
    implementation(libs.vietmap.turf)
    implementation(libs.okhttp)
    implementation(libs.gson)
    implementation(libs.code.scanner) // quét QR kết nối camera ESP32
    testImplementation(libs.junit)
}
