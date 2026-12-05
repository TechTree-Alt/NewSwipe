pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        // 빌드 플러그인이 딸려 받는 라이브러리(guava, kotlin-reflect 등)도 Maven Central 대신 Google 미러에서 먼저 찾는다
        // (Maven Central의 IP별 한도 429를 피한다). 미러에 없을 때만 Maven Central로 간다.
        maven("https://maven-central.storage-download.googleapis.com/maven2") { name = "MavenCentralGoogleMirrorPlugins" }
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
        // Robolectric이 딸려 받는 다른 라이브러리(guava 등)도 Maven Central 대신 같은 Google 미러에서 먼저 찾는다.
        // 미러에 없을 때만 아래 Maven Central로 간다.
        maven("https://maven-central.storage-download.googleapis.com/maven2") { name = "MavenCentralGoogleMirrorAll" }
        mavenCentral()
    }
}

rootProject.name = "NewSwipe"
include(":app")
