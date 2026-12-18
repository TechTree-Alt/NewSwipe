# CLAUDE.md

NewSwipe는 Android 키보드(IME) 앱입니다. 빌드 방법은 [BUILDING.md](BUILDING.md)를 보세요.

## 앱 동작 확인 규칙 (반드시 지킬 것)

클라우드 세션 컨테이너에는 KVM·GPU가 없어 에뮬레이터가 매우 느리고, 네트워크 정책 때문에 일부 다운로드가 막힙니다.
그래서 아래를 **하지 않습니다**.

- **Android 에뮬레이터를 설치하거나 실행하지 않는다.** `emulator`, `avdmanager`, `sdkmanager "system-images;..."`,
  `adb wait-for-device`, `connectedAndroidTest`/`connectedCheck` 같은 기기·에뮬레이터 테스트 모두 금지.
- **Robolectric은 필요할 때만 쓴다.** 화면을 눈으로 봐야 하거나(스크린샷) `Context`·`View` 등 Android API가 꼭 필요한
  테스트일 때만 `-Probolectric`을 붙인다. 평소 확인은 `-Probolectric` 없이 한다. 세션을 시작하자마자 미리 돌려 두지 않는다.
- **Robolectric이 테스트 도중 jar를 직접 받게 하지 않는다.** `robolectric.offline`을 끄거나, `@Config(sdk = ...)`로
  SDK 36이 아닌 SDK를 고르거나, Robolectric 버전을 바꾸면서 `robolectric-android-all`을 맞추지 않는 일은 하지 않는다.
  그러면 Robolectric이 jar를 직접 받으려 하고, Maven Central의 IP별 한도(429, 몇 시간 대기)에 걸려 멈춘다.
- **Robolectric과 그 의존성은 Google의 Maven Central 미러(`maven-central.storage-download.googleapis.com/maven2`)에서 받는다.**
  `settings.gradle.kts`가 `org.robolectric`은 이 미러에서만, 딸려 오는 다른 라이브러리(guava 등)도 이 미러에서 먼저 받게 해 둔다.
  이 미러 설정을 지우거나 `mavenCentral()` 뒤로 옮기지 않는다. 새 저장소를 더할 때도 이 미러보다 앞에 두지 않는다.
  그래도 `repo.maven.apache.org`에서 받다가 429가 나면, 그 의존성도 미러에서 받도록 `settings.gradle.kts`를 고친다.
- **막힌 다운로드를 하염없이 기다리지 않는다.** Gradle·SDK·Maven 다운로드가 실패하거나 진행 없이 멈추면(프록시 403,
  429, 연결 끊김, 타임아웃) 재시도는 한 번까지만 하고, 그래도 안 되면 멈춘 뒤 무엇이 막혔는지 사용자에게 알린다.
  오래 걸리는 명령에는 `timeout`을 걸고, 백그라운드로 돌렸다면 끝없이 폴링하지 않는다.

## 세 판 (NewSwipe / NewSwipe (오프라인) / Google Play 판)

- 판은 NewSwipe(온라인 판, `online`, GitHub APK), NewSwipe (오프라인)(`offline`, 인터넷 권한 없음), Google Play 판(`play`, Play에 올리는 AAB:
  온라인 판과 같되 앱 안 업데이트 설치 기능과 `REQUEST_INSTALL_PACKAGES`가 없다) 셋이다. 자세한 것은 BUILDING.md '세 판'.
- **인터넷을 쓰는 코드는 인터넷 판에만 둔다**: online·play가 함께 쓰는 것은 `app/src/internet`, 온라인 판만의 앱 안 업데이트(APK 설치)는
  `app/src/online`, Play 판만의 것은 `app/src/play`. `src/main`에 네트워크 코드나 `INTERNET` 권한을 넣지 않는다.
- **온라인 기능(번역, 이미지 검색 등)은 `Edition.online(prefs)` 하나로만 연다.** `Online`에 메서드를 더하고 구현은
  `src/internet`(`NetOnline`)에 둔다. `Edition.online(prefs)`가 null이면(오프라인 판, 또는 온라인 판에서 '인터넷 연결 권한'을 끔) 오프라인 판과 똑같아야 한다:
  온라인 기능은 설정 항목·키보드 버튼·도구 막대·기능 목록 어디에도 보이지 않고, 오프라인 판에도 있는 기능은 웹 브라우저로 URL을 연다.
  `Edition.ONLINE`이나 `Prefs.INTERNET`을 따로 보고 기능을 켜지 않는다 (`Edition.ONLINE`은 '인터넷 연결 권한' 섹션처럼 판 자체를 가리는 데만 쓴다).
- 키보드(`NewSwipeIME`)가 인터넷을 쓰는 곳은 번역 줄(Microsoft Translator·DeepL, `Online.translator`)과 이미지 검색(DuckDuckGo, `Online.imageSearch`)뿐이다. 키보드에서 인터넷을 쓰는 기능을 더하거나 바꾸면
  `src/online/assets/guide/privacy.txt`·`src/play/assets/guide/privacy.txt`(와 `en/`)와 '인터넷 연결 권한' 설명을 함께 고친다.

## 잠금을 처음 풀기 전(BFU, Direct Boot)

- 키보드 서비스(`NewSwipeIME`)는 `directBootAware`라 재부팅 뒤 첫 잠금 해제 전에도 뜬다. 이때 `Prefs.locked()`가 true이고,
  설정은 기기 보호 저장소의 설정 사본(`settings_bfu`)을 메모리로 읽어 쓴다. 그동안 바꾼 값은 메모리에만 둔다 (`DirectBoot`).
- 설정 사본은 잠금이 풀려 있을 때 `DirectBoot.startMirror`가 맞춰 둔다. 테마·자판 배열·높이처럼 꾸민 값만 담고,
  사용자가 적은 글이나 쓴 기록이 담기는 값(단축어, 최근·고정 이모지, 내 테마 보관함, 번역 설정 등)은 `DirectBoot.mirrored`에서 뺀다.
  설정 파일에 그런 값을 새로 더하면 `mirrored`에도 더한다.
- 사용자 정보가 들어갈 수 있는 기능(학습·추천, 클립보드 기록, 단축어, 자동 완성, 일본어·중국어, 온라인 기능)과 잠금을 풀어야 열리는 화면(설정, 음성 입력)은
  이때 쓰지 않는다. 그런 기능을 새로 더하면 `Prefs`의 getter에서 `locked()`일 때 끄거나 `DirectBoot.toolAllowed`·`actionAllowed`에 더한다.
- 키보드가 일반 저장소(`getFilesDir`, `getSharedPreferences`)를 잠금 해제 전에 읽거나 쓰지 않게 한다. 사용자 정보가 없는 파일만 `DirectBoot.storage(context)`에 둔다.
- 잠금이 풀리면 키보드가 내려간 뒤 프로세스를 끝내고 시스템이 다시 띄운다.

## 환경

- 클라우드 환경의 setup script가 세션 시작 전에 Android SDK(`/opt/android-sdk`, platform 36, build-tools 36.0.0)를
  설치하고 `local.properties`를 쓴다. 그래서 보통은 바로 `./gradlew`를 돌릴 수 있다.
- SDK가 없으면(`/opt/android-sdk`가 없거나 `SDK location not found`) setup script가 실패했거나 다른 환경이다.
  길게 설치를 시도하지 말고 사용자에게 알린다.

## 이렇게 확인한다

1. **단위 테스트**: `./gradlew testDebugUnitTest` (`app/src/test`, 인터넷 판 `app/src/testInternet`, 온라인 판 `app/src/testOnline`, 순수 JUnit).
   세 판을 모두 돌린다. 하나만 고르거나 `--tests`를 쓸 때는 `testOnlineDebugUnitTest`·`testOfflineDebugUnitTest`·`testPlayDebugUnitTest`를 쓴다.
   사전, 자동 수정, 한글 조합, 레이아웃 계산 등 로직은 여기서 검증한다.
   새 로직은 가능하면 Android API와 분리해 순수 JUnit으로 테스트할 수 있게 만든다.
2. **빌드 확인**: `./gradlew assembleDebug`로 컴파일·리소스 오류가 없는지 본다.
3. **화면 확인이 필요할 때만 — Robolectric 스크린샷**:
   `./gradlew testOnlineDebugUnitTest -Probolectric --tests '*KeyboardScreenshotTest'` → `app/build/screenshots/*.png`
   (한글·영어·기호 자판). 키 모양·배치·색처럼 그려지는 결과를 바꿨을 때 이 PNG를 열어 본다.
   - Robolectric 테스트는 `app/src/testRobolectric`에 둔다. `-Probolectric`을 줄 때만 컴파일·실행된다.
   - 처음 켤 때 Robolectric 의존성(수백 MB)을 받는다. Robolectric은 오프라인 모드로 `app/build/robolectric-jars`의
     jar만 쓰고, 그 jar는 `prepareRobolectricJars` 작업이 Gradle 의존성(`org.robolectric` → Google의 Maven Central 미러,
     `settings.gradle.kts`)에서 받아 모은다. SDK는 `app/src/testRobolectric/resources/robolectric.properties`의 36으로 고정이다.
   - 스크린샷은 설정 화면의 키보드 미리보기(`KeyboardPreview`)를 기본 설정으로 그린 것이다. 실제 키보드와 같은
     `KeyboardView`로 그리지만 "눌러서 … 설정" 안내 풍선이 덮여 있고, 인셋 등 키보드 창만의 동작은 반영되지 않는다.
4. **실제 터치·입력 동작**(제스처, 입력 연결, 인셋 등)은 컨테이너에서 확인할 수 없다.
   억지로 확인하려 하지 말고, 변경 내용과 실기기에서 확인할 항목을 정리해 사용자에게 테스트를 요청한다.

## 커밋하면 바로 푸시하고 빌드한다

- 커밋을 만들면 곧바로 작업 브랜치에 `git push` 한다.
- `.claude/settings.json`의 PostToolUse 훅(`.claude/hooks/dispatch-build.sh`)이 `git push`가 끝나면
  GitHub Actions의 Build 워크플로(`build.yml`, 수동 실행은 온라인 판만 빌드)를 그 브랜치에서 `workflow_dispatch`로 실행한다.
  직접 다시 실행하지 않는다. 오프라인 판('Build offline', `build-offline.yml`)과 Google Play 판('Build play', `build-play.yml`)은
  사용자가 요청할 때만 빌드한다.
- 훅이 알려 준 실행 결과(성공/실패)를 사용자에게 전한다.
