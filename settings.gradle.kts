pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "SMSGuard"

include(":app")
include(":core:common")
include(":core:database")
include(":core:datastore")
include(":core:designsystem")
include(":core:localization")
include(":domain")
include(":data")
include(":detection")
include(":notification")
include(":features:onboarding")
include(":features:dashboard")
include(":features:blockedmessages")
include(":features:history")
include(":features:messagedetails")
include(":features:detectionlab")
include(":features:senderlists")
include(":features:rules")
include(":features:reports")
include(":features:settings")
include(":features:about")
