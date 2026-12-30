pluginManagement {
    includeBuild("third_party/Transpose/build-logic")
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
        maven { url = uri("https://jitpack.io") }
    }
    versionCatalogs {
        create("libs") {
            from(files("third_party/Transpose/gradle/libs.versions.toml"))
        }
    }
}

rootProject.name = "RrProEQ"
include(":app")
include(":feature:home", ":feature:convert", ":feature:library")
include(":core:ui", ":core:utils", ":core:data", ":core:domain")
include(":media", ":audio-effect", ":feature:main")
project(":feature:home").projectDir = file("third_party/Transpose/feature/home")
project(":feature:convert").projectDir = file("third_party/Transpose/feature/convert")
project(":feature:library").projectDir = file("third_party/Transpose/feature/library")
project(":core:ui").projectDir = file("third_party/Transpose/core/ui")
project(":core:utils").projectDir = file("third_party/Transpose/core/utils")
project(":core:data").projectDir = file("third_party/Transpose/core/data")
project(":core:domain").projectDir = file("third_party/Transpose/core/domain")
project(":media").projectDir = file("third_party/Transpose/media")
project(":audio-effect").projectDir = file("third_party/Transpose/audio-effect")
project(":feature:main").projectDir = file("third_party/Transpose/feature/main")
