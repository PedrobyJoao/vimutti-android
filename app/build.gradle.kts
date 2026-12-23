plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.vimutti"
    compileSdk = 36
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "com.vimutti"
        minSdk = 26
        targetSdk = 36
        val releaseVersion = rootProject.file("version.txt").readText().trim()
        versionName = releaseVersion
        val versionParts = requireNotNull(
            Regex("(0|[1-9][0-9]{0,3})[.](0|[1-9][0-9]{0,2})[.](0|[1-9][0-9]{0,2})")
                .matchEntire(releaseVersion)
        ) { "Expected bounded SemVer: major 0..2099, minor/patch 0..999" }
        val (major, minor, patch) = versionParts.groupValues.drop(1).map(String::toInt)
        require(major <= 2099) { "Version major must be at most 2099" }
        // Ordered like SemVer, positive, and at most Android's 2,100,000,000 limit.
        versionCode = major * 1_000_000 + minor * 1_000 + patch + 1
        testInstrumentationRunner =
            "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        buildConfig = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

tasks.withType<org.gradle.api.tasks.testing.Test>().configureEach {
    maxHeapSize = "3g"
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.16.1")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
}

