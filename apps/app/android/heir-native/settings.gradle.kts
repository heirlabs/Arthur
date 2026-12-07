pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "heir-native"

// Core native design system
include(":native-ui")

// Pure native Ask Arthur System Bottom Sheet & Phone Use Live HUD overlay APK
include(":heir-overlay")

// 4 flagship pure native Kotlin + Compose Material 3 apps + shared transport/theme base
include(
    ":heir-apps:common",
    ":heir-apps:assistant",
    ":heir-apps:phone",
    ":heir-apps:messages",
    ":heir-apps:notes",
)

// Phase 1 pure Android OS bridges & Settings APK (auto-included once Control v2 + Phase 1
// bridges from Slices 2-3 are present beside heir-native/, keeping Slice 1 standalone on develop).
val hasPhase1Bridges =
    file("../heir-notifications").isDirectory &&
        file("../heir-play-bridge").isDirectory &&
        file("../heir-theme-bridge").isDirectory &&
        file("../heir-control/src/main/java/es/heir/phone/control/ReversibleProfileController.java").isFile

if (hasPhase1Bridges) {
    include(":native-ipc")
    include(":heir-os-settings")

    include(":heir-ipc")
    project(":heir-ipc").projectDir = file("../heir-ipc")

    include(":heir-control")
    project(":heir-control").projectDir = file("../heir-control")

    include(":heir-notifications")
    project(":heir-notifications").projectDir = file("../heir-notifications")

    include(":heir-play-bridge")
    project(":heir-play-bridge").projectDir = file("bridge-play")

    include(":heir-theme-bridge")
    project(":heir-theme-bridge").projectDir = file("bridge-theme")
}
