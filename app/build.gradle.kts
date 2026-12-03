plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Firebase is opt-in for local demo builds, but a release build must never silently
// ship the demo repositories (which intentionally include a demo admin path).
val useFirebase = (project.findProperty("USE_FIREBASE") as String?)?.toBoolean() ?: false
val useErpPreview = (project.findProperty("USE_ERP_PREVIEW") as String?)?.toBoolean() ?: false
if (useErpPreview && !useFirebase) throw GradleException("ERP preview requires a staging Firebase configuration.")
val googleServicesFile = file("google-services.json")
if (useFirebase) {
    if (!googleServicesFile.isFile) {
        throw GradleException("USE_FIREBASE=true requires app/google-services.json. Copy your real Firebase configuration into place; never commit secrets or use the example file.")
    }
    pluginManager.apply("com.google.gms.google-services")
}

tasks.configureEach {
    if (name == "preReleaseBuild") {
        doFirst {
            if (useErpPreview) throw GradleException("ERP preview is restricted to debug/staging builds.")
            if (!useFirebase) {
                throw GradleException("Release builds are blocked while USE_FIREBASE=false because demo repositories and demo admin access are not suitable for a real business. Configure Firebase and build with -PUSE_FIREBASE=true.")
            }
        }
    }
}

android {
    namespace = "com.janushan.icecream"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.janushan.icecream"
        minSdk = 26
        targetSdk = 36
        versionCode = 15
        versionName = "2.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = true

        buildConfigField("boolean", "USE_FIREBASE", useFirebase.toString())
        buildConfigField("boolean", "USE_ERP_PREVIEW", useErpPreview.toString())
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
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
    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }


    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.08.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.18.0")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.appcompat:appcompat:1.8.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0")
    implementation("androidx.navigation:navigation-compose:2.9.8")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("io.coil-kt.coil3:coil-compose:3.3.0")
    implementation("io.coil-kt.coil3:coil-network-okhttp:3.3.0")
    implementation("com.google.android.gms:play-services-mlkit-text-recognition:19.0.1")

    implementation("androidx.datastore:datastore-preferences:1.2.1")

    val firebaseBom = platform("com.google.firebase:firebase-bom:34.17.0")
    implementation(firebaseBom)
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.firebase:firebase-storage")
    implementation("com.google.firebase:firebase-functions")
    implementation("com.google.firebase:firebase-messaging")
    implementation("com.google.firebase:firebase-appcheck-playintegrity")
    debugImplementation("com.google.firebase:firebase-appcheck-debug")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.10.2")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
