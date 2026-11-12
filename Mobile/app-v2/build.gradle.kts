// App BUMP viết lại (branch mobile-v2). Cài song song app cũ: applicationId khác (com.pbl4.food.v2).
// Giai đoạn 1 chỉ có giao diện: chưa gọi API, chưa lưu token, chưa có bản đồ.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.pbl4.food.v2"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.pbl4.food.v2"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "2.0-dev"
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
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core) // icon tạm, thay bằng icon vẽ tay ở giai đoạn 4
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview) // @Preview
    debugImplementation(libs.androidx.compose.ui.tooling) // Android Studio vẽ bản xem trước
    testImplementation(libs.junit)
}
