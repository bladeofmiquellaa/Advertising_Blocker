plugins {
    alias(libs.plugins.smsguard.android.feature)
}

dependencies {
    implementation(project(":notification"))
}
