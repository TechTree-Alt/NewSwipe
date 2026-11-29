# CLAUDE.md

NewSwipe는 Android 키보드(IME) 앱입니다. 빌드 방법은 [BUILDING.md](BUILDING.md)를 보세요.

## 앱 동작 확인 규칙 (반드시 지킬 것)

클라우드 세션 컨테이너에는 KVM·GPU가 없어 에뮬레이터가 매우 느리고, 네트워크 정책 때문에 일부 다운로드가 막힙니다.
그래서 아래를 **하지 않습니다**.

- **Android 에뮬레이터를 설치하거나 실행하지 않는다.** `emulator`, `avdmanager`, `sdkmanager "system-images;..."`,
  `adb wait-for-device`, `connectedAndroidTest`/`connectedCheck` 같은 기기·에뮬레이터 테스트 모두 금지.
- **Robolectric을 쓰지 않는다.** 의존성에 추가하지 않고, Robolectric이 필요로 하는 android-all jar 다운로드를 기다리지 않는다.
  이 프로젝트의 테스트 의존성은 JUnit뿐이며 그대로 유지한다.
- **막힌 다운로드를 하염없이 기다리지 않는다.** Gradle·SDK·Maven 다운로드가 실패하거나 진행 없이 멈추면(프록시 403, 연결 끊김,
  타임아웃) 재시도는 한 번까지만 하고, 그래도 안 되면 멈춘 뒤 무엇이 막혔는지 사용자에게 알린다.
  오래 걸리는 명령에는 `timeout`을 걸고, 백그라운드로 돌렸다면 끝없이 폴링하지 않는다.

## 대신 이렇게 확인한다

1. **단위 테스트**: `./gradlew testDebugUnitTest` (순수 JVM JUnit 테스트, `app/src/test`).
   Android 프레임워크에 의존하지 않는 로직(사전, 자동 수정, 한글 조합, 레이아웃 계산 등)은 여기서 검증한다.
   새 로직을 넣으면 가능하면 Android API와 분리해 JUnit으로 테스트할 수 있게 만든다.
2. **빌드 확인**: `./gradlew assembleDebug`로 컴파일·리소스 오류가 없는지 본다.
3. **실제 화면·터치 동작**(키보드 표시, 제스처, 인셋 등)은 컨테이너에서 확인할 수 없다.
   억지로 확인하려 하지 말고, 변경 내용과 실기기에서 확인할 항목을 정리해 사용자에게 테스트를 요청한다.

Gradle이나 Android SDK가 컨테이너에 없어서 위 명령조차 돌릴 수 없으면, 설치를 길게 시도하지 말고
코드 검토로 확인한 범위와 확인하지 못한 부분을 분명히 밝힌다.
