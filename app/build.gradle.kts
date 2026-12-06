import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

val localProperties = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.reader()?.use(::load)
}

android {
    namespace = "io.github.dotaziz.netblockr"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.dotaziz.netblockr"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
        // Social sites (keys from Catalog.sites) that can never be unblocked in this build.
        // Set netblockr.alwaysBlocked=twitter,reddit in local.properties for a personal build.
        val alwaysBlocked = localProperties.getProperty("netblockr.alwaysBlocked", "")
        buildConfigField("String", "ALWAYS_BLOCKED", "\"$alwaysBlocked\"")
        // Blocklist categories (fakenews, gambling, porn) forced on and hidden from choice in this build.
        val alwaysCategories = localProperties.getProperty("netblockr.alwaysCategories", "")
        buildConfigField("String", "ALWAYS_CATEGORIES", "\"$alwaysCategories\"")
        // Personal builds can require lock mode, so the setup can't be saved without it.
        val forceLock = localProperties.getProperty("netblockr.forceLock", "false").toBoolean()
        buildConfigField("boolean", "FORCE_LOCK", forceLock.toString())
        // Personal builds can leave out the launcher icon; open with *#*#6382#*#* or scripts/setup.sh open.
        val hideIcon = localProperties.getProperty("netblockr.hideIcon", "false").toBoolean()
        manifestPlaceholders["launcherIcon"] = (!hideIcon).toString()
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            // Personal sideloaded builds sign with the debug key; F-Droid signs its own builds.
            if (providers.gradleProperty("netblockr.selfSign").isPresent) {
                signingConfig = signingConfigs.getByName("debug")
            }
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.06.00"))
    implementation("androidx.activity:activity-compose:1.12.4")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    testImplementation("junit:junit:4.13.2")
}
