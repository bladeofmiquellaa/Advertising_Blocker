plugins {
    alias(libs.plugins.smsguard.android.library)
}

dependencies {
    api(libs.androidx.datastore.preferences)
    implementation(project(":domain"))
    implementation(libs.javax.inject)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}
