plugins {
    alias(libs.plugins.smsguard.android.library)
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":domain"))
    implementation(project(":detection"))
}
