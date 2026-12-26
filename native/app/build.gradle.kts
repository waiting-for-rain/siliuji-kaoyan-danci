import java.io.FileInputStream
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// 固定签名：keystore 与 keystore.properties 在同级旧工程目录
// （~/workspace/siliuji-kaoyan-danci-apk/），此处仅相对路径引用，
// 不复制、不写入任何密码，保证与现版同一签名、可直接覆盖安装。
val keystoreProps = Properties()
val keystorePropsFile = file("../../siliuji-kaoyan-danci-apk/keystore.properties")
if (keystorePropsFile.exists()) {
    FileInputStream(keystorePropsFile).use { keystoreProps.load(it) }
}

android {
    namespace = "com.waitingforrain.cetvocab"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.waitingforrain.cetvocab"
        minSdk = 23
        targetSdk = 35
        versionCode = 48
        versionName = "1.45"
        // CloudBase 环境 ID：本地 sync.local.properties 注入（不进仓库），缺省占位符
        val syncProps = Properties()
        val syncPropsFile = file("../sync.local.properties")
        if (syncPropsFile.exists()) FileInputStream(syncPropsFile).use { syncProps.load(it) }
        buildConfigField("String", "CLOUDBASE_ENV_ID",
            "\"" + (syncProps.getProperty("cloudbaseEnvId") ?: "__CLOUDBASE_ENV_ID__") + "\"")
    }

    signingConfigs {
        create("release") {
            storeFile = file("../../siliuji-kaoyan-danci-apk/cet-vocab.keystore")
            storePassword = keystoreProps.getProperty("storePassword")
            keyAlias = keystoreProps.getProperty("keyAlias")
            keyPassword = keystoreProps.getProperty("keyPassword")
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("release")
        }
        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = false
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
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.maxHeapSize = "768m"
                it.maxParallelForks = 1
                it.systemProperty("robolectric.offline", "false")
                it.systemProperty("java.net.preferIPv4Stack", "true")
                it.systemProperty("http.nonProxyHosts", "localhost|127.0.0.1")
                it.systemProperty("https.nonProxyHosts", "localhost|127.0.0.1")
            }
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.material3)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
