plugins {
    alias(libs.plugins.android.application)
}

// 릴리스 서명 정보는 환경 변수로 받는다 (GitHub Actions Secrets 또는 로컬 셸).
// 없으면 디버그 키로 서명한다. 저장소의 BUILDING.md '릴리스 서명' 참고.
val releaseKeystore: String? = System.getenv("NEWSWIPE_KEYSTORE")

// Google Play는 새 앱과 업데이트가 targetSdk 36 이상이어야 받아 준다.
// 키보드 창은 모든 Android 버전에서 edge-to-edge로 그리고 하단 바 자리는 직접 비운다 (NewSwipeIME.applySystemInsets).

android {
    namespace = "com.alternative_studios.newswipe"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.alternative_studios.newswipe"
        minSdk = 28
        targetSdk = 36
        versionCode = 31
        versionName = "3.5.0"
    }

    // 판은 셋이다 (assembleRelease → apk/online/…, apk/offline/…, apk/play/…).
    // - online: NewSwipe (GitHub 릴리스 APK). 인터넷 권한이 있어 업데이트·팩을 GitHub에서 직접 받아 설치하고 번역을 쓴다.
    // - offline: NewSwipe (오프라인). 인터넷 권한이 없다. 업데이트·팩은 웹 브라우저로 릴리스 페이지를 연다.
    // - play: NewSwipe (Google Play AAB). online과 같되 앱 안 업데이트 설치 기능과 그 권한이 없다 (업데이트는 Play 스토어가 한다).
    // 인터넷을 쓰는 코드는 src/internet(online·play 공통)과 src/online·src/play에만 두고, 공통 코드는 Edition(판마다 하나씩)으로만 부른다.
    // 세 판은 applicationId가 같아 서로 덮어 설치하면 설정을 그대로 이어 쓴다 (같은 키로 서명했을 때).
    flavorDimensions += "edition"
    productFlavors {
        create("offline") {
            dimension = "edition"
        }
        create("online") {
            dimension = "edition"
        }
        create("play") {
            dimension = "edition"
        }
    }

    // 인터넷 판(online·play)이 함께 쓰는 코드와 그 시험: 팩 받기(GitHub), 번역(Microsoft Translator·DeepL).
    sourceSets {
        getByName("online") { java.srcDir("src/internet/java") }
        getByName("play") { java.srcDir("src/internet/java") }
        getByName("testOnline") { java.srcDir("src/testInternet/java") }
        getByName("testPlay") { java.srcDir("src/testInternet/java") }
    }

    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = file(releaseKeystore)
                storePassword = System.getenv("NEWSWIPE_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("NEWSWIPE_KEY_ALIAS")
                keyPassword = System.getenv("NEWSWIPE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            // 안드로이드 기본 규칙(proguard-android-optimize.txt)은 XML 레이아웃·onClick 속성을 위해 View의 set*/get*과
            // 액티비티의 (View) 메서드를 모두 남긴다. 이 앱은 XML 레이아웃도 리플렉션도 쓰지 않으므로 필요한 규칙만 proguard-rules.pro에 둔다.
            proguardFiles("proguard-rules.pro")
            // APK·AAB에 빌드한 커밋 정보(META-INF/version-control-info.textproto)를 넣지 않는다.
            vcsInfo.include = false
            signingConfig = signingConfigs.getByName(if (releaseKeystore != null) "release" else "debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        // 화면 글은 기본 로케일로 한국어·영어를 고른다(L). 시험은 한국어 글을 보므로 한국어 로케일로 돌린다.
        unitTests.all { it.jvmArgs("-Duser.language=ko", "-Duser.country=KR") }
        // Robolectric 테스트가 앱의 리소스·assets를 읽을 수 있게 한다.
        unitTests.isIncludeAndroidResources = true
    }

    // assets의 .bin은 이미 압축했거나(dict/build/pack_assets.py, zlib) 압축이 되지 않는 것(맞는 말 필터)이라 APK에서 다시 압축하지 않는다.
    androidResources {
        noCompress += "bin"
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}

// Robolectric(Android 프레임워크를 JVM에서 흉내 냄)은 필요할 때만 켠다: ./gradlew testOnlineDebugUnitTest -Probolectric
// 켜지 않으면 Robolectric 의존성(수백 MB)을 받지도 않고, src/testRobolectric의 테스트(스크린샷 등)도 돌지 않는다.
// Robolectric은 테스트 도중 android-all jar를 직접 내려받는데, 클라우드 세션에서는 이 단계가 자주 막힌다.
// 그래서 jar를 Gradle 의존성으로 받아(Gradle 캐시에 남는다) 폴더에 모아 두고, Robolectric은 오프라인 모드로 그 폴더만 보게 한다.
val robolectricEnabled = providers.gradleProperty("robolectric").isPresent

val robolectricRuntime: Configuration by configurations.creating {
    isTransitive = false
}

dependencies {
    testImplementation(libs.junit)
    if (robolectricEnabled) {
        testImplementation(libs.robolectric)
        robolectricRuntime(libs.robolectric.android.all)
    }
}

val robolectricJarDir = layout.buildDirectory.dir("robolectric-jars")
val screenshotDir = layout.buildDirectory.dir("screenshots")
val prepareRobolectricJars by tasks.registering(Sync::class) {
    from(robolectricRuntime)
    into(robolectricJarDir)
}

if (robolectricEnabled) {
    android.sourceSets.getByName("test") {
        java.srcDir("src/testRobolectric/java")
        resources.srcDir("src/testRobolectric/resources")
    }
    tasks.withType<Test>().configureEach {
        dependsOn(prepareRobolectricJars)
        systemProperty("robolectric.offline", "true")
        systemProperty("robolectric.dependency.dir", robolectricJarDir.get().asFile.absolutePath)
        systemProperty("newswipe.screenshotDir", screenshotDir.get().asFile.absolutePath)
    }
}

// 판마다 단위 테스트가 있다 (testOnlineDebugUnitTest, testOfflineDebugUnitTest, testPlayDebugUnitTest: 공통 src/test에 더해
// 인터넷 판은 src/testInternet, 온라인 판은 src/testOnline). testDebugUnitTest는 세 판을 모두 돌린다.
// --tests로 골라 돌릴 때는 판의 작업 이름을 직접 쓴다.
tasks.register("testDebugUnitTest") {
    group = "verification"
    description = "Runs the debug unit tests of all editions (NewSwipe, NewSwipe (Offline) and the Google Play edition)."
    dependsOn("testOnlineDebugUnitTest", "testOfflineDebugUnitTest", "testPlayDebugUnitTest")
}

// 단위 테스트가 실패하면 CI 로그에 실패한 확인 문의 메시지와 위치를 모두 보인다.
tasks.withType<Test>().configureEach {
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}
