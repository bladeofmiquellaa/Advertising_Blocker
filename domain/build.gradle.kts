plugins {
    alias(libs.plugins.smsguard.jvm.library)
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    api(project(":detection"))
    api(project(":core:common"))
    api(libs.androidx.paging.common)
    api(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
}
