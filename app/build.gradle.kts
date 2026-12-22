compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {

   namespace = "com.example.miniplayer"
    compileSdk = 35
   
    compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

    defaultConfig {
        applicationId = "com.example.miniplayer"
        minSdk = 23
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }
}
