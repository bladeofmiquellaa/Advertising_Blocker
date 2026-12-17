plugins {
    alias(libs.plugins.smsguard.android.feature)
}

dependencies {
    implementation(libs.androidx.paging.compose)
    implementation(project(":features:blockedmessages"))
}
