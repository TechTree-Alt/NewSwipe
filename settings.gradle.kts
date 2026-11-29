pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // Maven Central은 Robolectric의 큰 jar(android-all-instrumented 등)를 IP별 다운로드 한도로 막는다(429, 몇 시간 대기).
        // 여러 사용자가 같은 IP를 쓰는 CI·클라우드 세션에서 자주 걸리므로, Robolectric은 Google이 운영하는 Maven Central 미러에서 받는다.
        exclusiveContent {
            forRepository {
                maven("https://maven-central.storage-download.googleapis.com/maven2") { name = "MavenCentralGoogleMirror" }
            }
            filter { includeGroup("org.robolectric") }
        }
        mavenCentral()
    }
}

rootProject.name = "NewSwipe"
include(":app")
