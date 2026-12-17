plugins {
    alias(libs.plugins.smsguard.android.application)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "ir.smsguard.app"

    defaultConfig {
        applicationId = "ir.smsguard.app"
        versionCode = 1
        versionName = "1.0.0"
        // Persian is the only user facing language: strip unused library translations.
        androidResources.localeFilters += listOf("fa")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/LICENSE*", "/META-INF/NOTICE*")
    }

    lint {
        // Persian strings intentionally contain Arabic-script punctuation.
        disable += setOf("TypographyEllipsis", "MissingTranslation")
    }
}

// The Compose UI tests need the debug-only ui-test-manifest; unit tests run against the debug variant.
androidComponents {
    beforeVariants(selector().withBuildType("release")) { it.hostTests.forEach { (_, t) -> t.enable = false } }
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:localization"))
    implementation(project(":domain"))
    implementation(project(":data"))
    implementation(project(":detection"))
    implementation(project(":notification"))
    implementation(project(":features:onboarding"))
    implementation(project(":features:dashboard"))
    implementation(project(":features:blockedmessages"))
    implementation(project(":features:history"))
    implementation(project(":features:messagedetails"))
    implementation(project(":features:detectionlab"))
    implementation(project(":features:senderlists"))
    implementation(project(":features:rules"))
    implementation(project(":features:reports"))
    implementation(project(":features:settings"))
    implementation(project(":features:about"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}
