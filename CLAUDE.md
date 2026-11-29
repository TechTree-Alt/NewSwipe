# CLAUDE.md

NewSwipe는 Android 키보드(IME) 앱입니다. 빌드 방법은 [BUILDING.md](BUILDING.md)를 보세요.

## 앱 동작 확인 규칙 (반드시 지킬 것)

클라우드 세션 컨테이너에는 KVM·GPU가 없어 에뮬레이터가 매우 느리고, 네트워크 정책 때문에 일부 다운로드가 막힙니다.
그래서 아래를 **하지 않습니다**.

- **Android 에뮬레이터를 설치하거나 실행하지 않는다.** `emulator`, `avdmanager`, `sdkmanager "system-images;..."`,
  `adb wait-for-device`, `connectedAndroidTest`/`connectedCheck` 같은 기기·에뮬레이터 테스트 모두 금지.
- **Robolectric이 테스트 도중 jar를 직접 받게 하지 않는다.** Robolectric은 이미 설정되어 있다(아래 참고).
  `robolectric.offline`을 끄거나, `@Config(sdk = ...)`로 SDK 36이 아닌 SDK를 고르거나, Robolectric 버전을 바꾸면서
  `robolectric-android-all`을 맞추지 않는 일은 하지 않는다. 그러면 Robolectric이 jar를 직접 받으려 하고, Maven Central의
  IP별 한도(429, 몇 시간 대기)에 걸려 멈춘다.
- **막힌 다운로드를 하염없이 기다리지 않는다.** Gradle·SDK·Maven 다운로드가 실패하거나 진행 없이 멈추면(프록시 403,
  429, 연결 끊김, 타임아웃) 재시도는 한 번까지만 하고, 그래도 안 되면 멈춘 뒤 무엇이 막혔는지 사용자에게 알린다.
  오래 걸리는 명령에는 `timeout`을 걸고, 백그라운드로 돌렸다면 끝없이 폴링하지 않는다.

## 환경

- 클라우드 환경의 setup script가 세션 시작 전에 Android SDK(`/opt/android-sdk`, platform 36, build-tools 36.0.0)를
  설치하고 `local.properties`를 쓴 뒤, Gradle·의존성·Robolectric jar를 미리 받아 둔다. 그래서 보통은 바로
  `./gradlew`를 돌릴 수 있다.
- SDK가 없으면(`/opt/android-sdk`가 없거나 `SDK location not found`) setup script가 실패했거나 다른 환경이다.
  길게 설치를 시도하지 말고 사용자에게 알린다.

## 이렇게 확인한다

1. **단위 테스트**: `./gradlew testDebugUnitTest` (`app/src/test`).
   - Android 프레임워크에 의존하지 않는 로직(사전, 자동 수정, 한글 조합, 레이아웃 계산 등)은 순수 JUnit 테스트로 검증한다.
     새 로직은 가능하면 Android API와 분리해 순수 JUnit으로 테스트할 수 있게 만든다.
   - `Context`, `SharedPreferences`, assets, `View` 등 Android API가 꼭 필요한 테스트만 Robolectric
     (`@RunWith(RobolectricTestRunner.class)`)으로 쓴다. SDK는 `app/src/test/resources/robolectric.properties`의 36으로 고정이다.
   - Robolectric은 오프라인 모드로 `app/build/robolectric-jars`의 jar만 쓴다. 이 jar는 `prepareRobolectricJars` 작업이
     Gradle 의존성(`org.robolectric` → Google의 Maven Central 미러, `settings.gradle.kts`)에서 받아 모은다.
     설정이 제대로인지는 `RobolectricSetupTest`로 확인한다.
2. **빌드 확인**: `./gradlew assembleDebug`로 컴파일·리소스 오류가 없는지 본다.
3. **실제 화면·터치 동작**(키보드 표시, 제스처, 인셋 등)은 컨테이너에서 확인할 수 없다.
   억지로 확인하려 하지 말고, 변경 내용과 실기기에서 확인할 항목을 정리해 사용자에게 테스트를 요청한다.
