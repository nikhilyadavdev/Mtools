plugins {
    id("com.android.application")
}

android {
    namespace = "com.nikhilyadav.passbookmaker"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.nikhilyadav.passbookmaker"
        minSdk = 24
        targetSdk = 34
        versionCode = 2
        versionName = "1.1"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
}
