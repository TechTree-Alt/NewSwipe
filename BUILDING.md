# 빌드하기

NewSwipe를 직접 빌드하고 서명하는 방법입니다. 사용법은 [README](README.md)를 보세요.

## 준비물

| 항목 | 값 |
|---|---|
| JDK | 21 이상 (CI는 Temurin 21을 씁니다. 앱은 Java 17 문법으로 빌드되지만, `-Probolectric`으로 Robolectric 테스트를 돌리려면 JVM이 21이어야 합니다) |
| Android SDK | 플랫폼 36 (`compileSdk = 36`). `ANDROID_HOME`을 지정하거나 저장소 루트에 `local.properties`를 만들어 `sdk.dir=/경로/Android/sdk`를 적습니다 |
| Gradle | 래퍼가 받습니다 (`gradle/wrapper/gradle-wrapper.properties`, 9.6.1) |
| Android Gradle 플러그인 | 9.4.0 (`gradle/libs.versions.toml`) |

앱은 `minSdk 28`, `targetSdk 36`입니다. Google Play가 새 앱과 업데이트에 `targetSdk 36` 이상을 요구하기 때문입니다 ([요건](https://developer.android.com/google/play/requirements/target-sdk)).

키보드 창은 삼성 키보드·Gboard처럼 늘 화면 전체 크기이고, 자판은 그 안의 아래쪽에 붙습니다 (`KeyboardWindow`). 모든 Android 버전에서 하단 바 뒤까지 그리고(edge-to-edge), 키보드 창이 받은 시스템 바 인셋(하단 바·키보드 내비게이션 바·작업 표시줄)만큼만 키를 위로 띄웁니다. 인셋을 다른 값과 섞거나 시간을 두고 다시 재지 않습니다. 자판 위쪽은 투명하고 터치는 뒤의 앱으로 지나갑니다 (`NewSwipeIME.onComputeInsets`). 키보드를 내리면 0.5초 뒤 창을 숨겨 그래픽 메모리를 반환합니다 (`NewSwipeIME.releaseWindow`).

앱은 AndroidX 등 외부 라이브러리를 쓰지 않습니다. 의존성은 단위 테스트용 JUnit과, 필요할 때만 켜는 Robolectric뿐입니다.

Robolectric은 Android 프레임워크(SDK 36)를 JVM에서 흉내 내 에뮬레이터 없이 화면을 그려 봅니다. 의존성이 수백 MB라 **필요할 때만** 켭니다.

```bash
./gradlew testOnlineDebugUnitTest -Probolectric                                     # 순수 JUnit 테스트 + src/testRobolectric 테스트
./gradlew testOnlineDebugUnitTest -Probolectric --tests '*KeyboardScreenshotTest'  # 키보드 미리보기 스크린샷 → app/build/screenshots/*.png
```

`-Probolectric` 없이 돌리면 Robolectric을 받지도 않고 `app/src/testRobolectric`의 테스트도 돌지 않습니다.
Robolectric이 쓰는 `android-all-instrumented` jar(약 220MB)는 테스트 도중에 Robolectric이 직접 받지 않고, Gradle이 의존성으로 받아
`app/build/robolectric-jars`에 모은 뒤 Robolectric을 오프라인 모드로 돌립니다(`app/build.gradle.kts`). Maven Central이 이 큰 jar를
IP별 다운로드 한도로 막는 일이 잦아(429), `org.robolectric`은 Google이 운영하는 Maven Central 미러에서만 받고, 딸려 오는 다른 라이브러리도 이 미러에서 먼저 받습니다(`settings.gradle.kts`).
Robolectric 버전을 올릴 때는 `gradle/libs.versions.toml`의 `robolectric-android-all`도 그 버전이 SDK 36에 쓰는 값으로 맞춰야 합니다.

## 세 판: NewSwipe, NewSwipe (오프라인), Google Play 판

한 코드베이스에서 세 판(product flavor `edition`)을 빌드합니다. `applicationId`가 같아 서로 덮어 설치하면 설정을 그대로 이어 씁니다
(같은 키로 서명했을 때).

| 판 | flavor | 릴리스 APK | 인터넷 | 업데이트 확인·사전 팩·언어 팩 받기 |
|---|---|---|---|---|
| NewSwipe | `online` | `NewSwipe-<버전>.apk` | `INTERNET`, `REQUEST_INSTALL_PACKAGES` | GitHub 릴리스에서 바로 받아 설치합니다. 정보 화면의 '인터넷 연결 권한'을 끄면 온라인 기능이 모두 숨고 오프라인 판과 똑같이 동작합니다 |
| NewSwipe (오프라인) | `offline` | `NewSwipe-Offline-<버전>.apk` | 권한 없음 | 웹 브라우저로 GitHub 릴리스 페이지를 엽니다 |
| NewSwipe (Google Play) | `play` | AAB만 (`NewSwipe-<버전>.aab`, Play Console에 올림) | `INTERNET` | 업데이트 확인은 Play 스토어 페이지를 엽니다 (앱 안 업데이트 설치 기능과 `REQUEST_INSTALL_PACKAGES`가 없다). 팩 받기·번역은 온라인 판과 같습니다 |

- 인터넷을 쓰는 코드는 인터넷 판(online·play)에만 있습니다. 둘이 함께 쓰는 코드(팩 받기, Microsoft Translator·DeepL 번역, DuckDuckGo 이미지 검색, `NetOnline`)는
  `app/src/internet`, 온라인 판만의 앱 안 업데이트(GitHub 업데이트 확인, 변경 사항 WebView, APK 설치)는 `app/src/online`,
  Play 판만의 것(`PlayOnline`: 업데이트 확인은 Play 스토어)은 `app/src/play`에 둡니다. 공통 코드는 `Online` 인터페이스와 판마다 하나씩 있는
  `Edition`(`src/online`, `src/offline`, `src/play`)으로만 부르므로, 오프라인 판 APK에는 인터넷 코드도 권한도 들어가지 않습니다.
- 어느 판이든 Google Play 스토어에서 설치했으면 '업데이트 확인하기'는 Play 스토어 페이지를 엽니다 (`PlayStore`).
- 업데이트한 뒤 앱을 처음 열면 '업데이트 완료' 창이 뜹니다 (`UpdateNotice`, 마지막으로 연 버전은 `Prefs.LAST_VERSION_CODE`). 온라인 기능이 켜져 있으면(`Edition.online`) '변경사항 보기'로 최신 릴리스의 변경 사항을 보입니다 (`Online.showReleaseNotes`, 구현은 `NetOnline`).
- 앱 이름(`app_name`)은 오프라인 판이 `src/offline/res`에서, 개인정보 처리방침(`assets/guide/privacy.txt`)은 온라인 판이 `src/online/assets`,
  Play 판이 `src/play/assets`에서 덮습니다.
- 온라인 판의 업데이트 확인은 'Latest' 릴리스에서 이름에 `Offline`이 없는 APK를, 팩 받기는 릴리스 목록에서 `ko-standard-<버전>.zip`,
  `ja-standard-<버전>.zip`, `zh-standard-<버전>.zip`, `hanja-standard-<버전>.zip`을 찾습니다 (`Releases`, 테스트는 `app/src/testInternet`). 릴리스 파일 이름을 바꿀 때는 함께 고칩니다.

## 빌드 명령

저장소 루트에서 실행합니다 (Windows는 `gradlew.bat`).

```bash
./gradlew testDebugUnitTest       # 단위 테스트 (세 판 모두: testOnlineDebugUnitTest + testOfflineDebugUnitTest + testPlayDebugUnitTest)
./gradlew assembleDebug           # 디버그 APK → app/build/outputs/apk/{online,offline,play}/debug/app-{online,offline,play}-debug.apk
./gradlew assembleOnlineRelease assembleOfflineRelease   # GitHub 릴리스 APK → app/build/outputs/apk/{online,offline}/release/
./gradlew bundlePlayRelease       # 릴리스 AAB(Play용, Google Play 판) → app/build/outputs/bundle/playRelease/app-play-release.aab
```

- 릴리스 빌드는 R8 코드 축소와 리소스 축소를 켠 채 만듭니다. APK와 AAB는 같은 서명 설정을 씁니다.
- 서명 정보를 주지 않으면 릴리스 APK·AAB도 **디버그 키로 서명**됩니다. 디버그 키로 서명한 AAB는 Play에 올릴 수 없습니다. 그 APK는 내 키로 서명한 APK 위에 덮어 설치할 수 없습니다 (서명이 달라 업데이트가 거절됩니다).
- 처음 빌드할 때 Android SDK 라이선스에 동의하지 않았다면 `sdkmanager --licenses`로 동의해야 합니다.

## 한국어 사전과 사전 팩

앱에 든 한국어 기본 사전(`app/src/main/assets/dict_ko.bin`, 7만 단어)과 설정에서 가져오는 사전 팩(`dict/packs/ko-standard.zip`,
8만 단어 + 단어 쌍 40만 개)은 `dict/build/build_ko_model.py`로 만듭니다. 말뭉치는 저장소에 넣지 않으며, 만드는 명령과 받는 곳은
`dict/build/build_ko_model.py` 맨 위에 적혀 있습니다. NSMC(`ratings_train.txt`, CC0)는 한 번 센 뒤(`build_ko_model.py nsmc_tmp
--cache nsmc.pkl ratings_train.txt`) `--mix nsmc.pkl:0.5 --mix-exclude dict/lists/ko_mix_exclude_nsmc.txt --mix-admit`로 섞습니다.
`--mix-admit`은 리뷰가 Leipzig 말뭉치에 있는 단어의 빈도와 단어 쌍을 바꾸고, Leipzig에 없던 단어는 Leipzig가 아는 조각으로 풀리는
말(대화체 활용형 `재밌음`·`못하겠네`, 띄어 쓰지 않은 두 어절 `볼때마다`)만 들입니다 (`dict/build/ko_admit.py`). 고유명사·리뷰 용어와
맞춤법이 틀린 말(`봣는데`)은 들어오지 않습니다. 새 단어를 하나도 들이지 않으려면 `--mix-known-only`를 씁니다.
`--admit-stems dict/lists/ko_stems_kiwi.txt`는 들일 말을 가릴 때 형태소 분석기로 센 용언 어간 5천여 개를 더 써서
`진부한`·`어설프고`·`식상하다` 같은 대화체 꼴도 들입니다.

어간 목록은 형태소 분석기 Kiwi(kiwipiepy, Apache License 2.0)로 말뭉치를 분석해 만듭니다. 앱에는 Kiwi가 들어가지 않습니다.
표준 사전 팩은 이 어간들에 어미를 두루 붙인 활용형(`dict/build/gen_ko_pack_forms.py`: 높임·과거·추측, 보조 용언 -아/어 주다·보다·
지다 ...)을 더 담아, 사전에 없는 맞는 말을 자동 수정이 잘못 고치는 일이 적습니다.
`verb.txt`·`adjective.txt`는 open-korean-text 저장소의 `src/main/resources/org/openkoreantext/processor/util/` 아래에 있습니다.

```bash
pip install kiwipiepy==0.24.0
python3 dict/build/count_ko_stems.py kiwi_stems.tsv 말뭉치들...                 # 300만 문장에 4코어로 20분쯤
python3 dict/build/select_ko_stems.py kiwi_stems.tsv dict/lists/ko_stems.txt --check     # 손으로 고른 목록의 품사·불규칙 표시 검사
python3 dict/build/select_ko_stems.py kiwi_stems.tsv dict/lists/ko_stems.txt dict/lists/ko_stems_kiwi.txt --okt verb.txt adjective.txt
```

```bash
# 기본 사전 (자주 쓰는 단어 쌍 5만 개를 담은 dict_ko_next.bin도 함께 나온다)
python3 dict/build/build_ko_model.py out_base --cache counts.pkl --mix nsmc.pkl:0.5 --mix-exclude dict/lists/ko_mix_exclude_nsmc.txt --mix-admit \
    --admit-stems dict/lists/ko_stems_kiwi.txt --top 70000 --pairs 50000 --extra dict/lists/ko_colloquial.txt --extra dict/lists/ko_conjugated.txt --phrases dict/lists/ko_phrases.txt 말뭉치들...
# 자동 수정이 맞는 말로 알아볼 목록 (사전에 없지만 Leipzig 말뭉치에 나온 말, binary fuse 필터 580KB)
python3 dict/build/build_known_words.py out_base/dict_ko_known.bin --counts counts.pkl --dict out_base/ko_rank.tsv --min-freq 0.1 \
    --fp 0.001 --exclude dict/lists/ko_known_exclude.txt
# 지금 앱에 든 dict_ko_known.bin은 예전 블룸 필터(NSK1, 770KB)에 든 말을 말뭉치에서 되찾아 같은 말로 다시 만든 것이다:
#   python3 dict/build/recover_known_words.py 예전_dict_ko_known.bin words.txt 말뭉치들... dict/lists/*.txt dict/eval/*.txt
#   python3 dict/build/build_known_words.py app/src/main/assets/dict_ko_known.bin --words words.txt --fp 0.001
# 앱에는 열마다 모아 zlib(zopfli)으로 압축한 꼴(NSD2·NSN3)로 넣는다 (pip install zopfli). 내용은 같고 APK가 100KB쯤 작다.
# 이미 담은 파일(앱의 assets)을 주면 내용은 그대로 두고 다시 담는다 (담는 방식을 바꿨을 때)
python3 dict/build/pack_assets.py out_base/dict_ko.bin app/src/main/assets/dict_ko.bin
python3 dict/build/pack_assets.py out_base/dict_ko_next.bin app/src/main/assets/dict_ko_next.bin
cp out_base/dict_ko_known.bin app/src/main/assets/

# 표준 사전 팩: 말뭉치 단어 8만 개 뒤에 만든 활용형 30만 개와, 말뭉치에 나왔지만 거기에 들지 못한 활용형 3만 개를 더 넣는다
# (말뭉치 단어를 밀어내지 않는다)
python3 dict/build/select_ko_stems.py kiwi_stems.tsv dict/lists/ko_stems.txt stems_pack.txt --okt verb.txt adjective.txt \
    --min 0.1 --free-one 2                                                   # 팩에 쓸 어간 (더 드문 것까지)
python3 dict/build/gen_ko_pack_forms.py forms.txt --counts counts.pkl --mix nsmc.pkl:0.5 \
    --stems dict/lists/ko_stems.txt --stems stems_pack.txt                    # 활용형 340만 개 (Kiwi로 검사, 4코어로 5분쯤)
python3 dict/build/build_ko_model.py out_forms ... --top 80000 --pairs 400000 ... --forms forms.txt --forms-max 300000
python3 dict/build/attested_ko_forms.py attested.txt --counts counts.pkl --dict out_forms/ko_rank.tsv --min-freq 0.05 \
    --exclude dict/lists/ko_attested_exclude.txt                              # 말뭉치에 나온 활용형 (Kiwi로 검사, 2분쯤)
python3 dict/build/build_ko_model.py out_pack ... --top 80000 --pairs 400000 ... --forms forms.txt --forms-max 300000 \
    --forms-keep attested.txt
# 팩은 예전 형식(--bloom, NSK1)으로 만든다: NSK2를 모르는 예전 앱은 목록을 읽지 못하면 팩을 통째로 받지 않는다
python3 dict/build/build_known_words.py out_pack/dict_ko_known.bin --counts counts.pkl --dict out_pack/ko_rank.tsv --min-freq 0.1 \
    --fp 0.001 --exclude dict/lists/ko_known_exclude.txt --bloom
python3 dict/build/make_dict_pack.py out_pack dict/packs/ko-standard.zip --name "표준 사전" --version 2026.10.4 \
    --license "CC BY 4.0" --attribution "Leipzig Corpora Collection (CC BY 4.0), NSMC (CC0), NewSwipe" \
    --license-file dict/packs/ko-standard-LICENSE.txt

# 성능 확인 (실제 조합기로 한 키씩 쳐서 키 절약률을 잰다)
dict/eval/run_eval.sh out_pack dict/eval/ko_chat_test.txt
```

사전 팩은 앱에 들어가지 않으며, 앱 릴리스(`v*` 태그)와 따로 `dict-<버전>` 태그로 릴리스합니다. 팩을 다시 만들어 커밋한 뒤
`make_dict_pack.py --version`에 준 버전으로 태그를 올리면 `.github/workflows/dict-pack.yml`이 팩을 버전을 붙인 이름(`ko-standard-2026.10.3.zip`)으로
붙인 릴리스를 게시합니다 (태그와 팩의 버전이 다르면 멈춥니다). 이 릴리스는 'Latest release'로 표시하지 않아, README의 'Get it on GitHub'는 계속
최신 앱을 가리킵니다. 설정의 '사전 팩 받는 곳'은 사전 팩 릴리스만 모아 보여 주는 검색 페이지(`/releases?q=ko-standard`)를 엽니다. GitHub의 릴리스 검색은
태그가 아니라 릴리스 제목과 설명에서 찾으므로, 릴리스 설명에 `ko-standard`(파일 이름)가 꼭 들어가야 합니다.

```bash
git tag dict-2026.10.3 && git push origin dict-2026.10.3
```

사전 데이터의 라이선스(CC BY 4.0·CC0)는 저장소의 코드(Apache License 2.0)와 다릅니다. 폴더별 라이선스는
[dict/packs/README.md](dict/packs/README.md)에 정리되어 있습니다. 팩 형식(zip 안의 `manifest.properties`, `dict_ko.bin`, `dict_ko_next.bin`, `LICENSE.txt`)은
`app/src/main/java/com/alternative_studios/newswipe/suggest/DictionaryPack.java`에 설명되어 있습니다. 직접 만든 팩도 같은 방법으로
가져올 수 있으며, 넣은 데이터의 라이선스와 출처는 `--license`, `--attribution`에 정확히 적어 주세요.

### 한자 팩

실험실 '한자 변환'의 한자 팩(`dict/packs/hanja-standard.zip`)도 앱에 들어가지 않습니다. `dict/build/build_cjk_pack.py hanja`로 만들고
(명령은 스크립트 맨 위), `--version`에 준 버전으로 `hanja-<버전>` 태그를 올리면 `.github/workflows/hanja-pack.yml`이 릴리스를 게시합니다.
태그와 팩의 버전이 다르면 멈춥니다. 앱의 '한자 팩 받기'는 이 릴리스가 있어야 받을 수 있습니다.

```bash
git tag hanja-2026.12.3 && git push origin hanja-2026.12.3
```

## 릴리스 서명

릴리스 키 정보는 환경 변수로 받습니다. `NEWSWIPE_KEYSTORE`가 있을 때만 릴리스 서명을 쓰고, 없으면 디버그 키를 씁니다 (`app/build.gradle.kts`).

| 환경 변수 | 내용 |
|---|---|
| `NEWSWIPE_KEYSTORE` | 키스토어 파일 경로 |
| `NEWSWIPE_KEYSTORE_PASSWORD` | 키스토어 비밀번호 |
| `NEWSWIPE_KEY_ALIAS` | 키 별칭 |
| `NEWSWIPE_KEY_PASSWORD` | 키 비밀번호 |

```bash
# 키스토어 만들기 (한 번만)
keytool -genkeypair -v -keystore release.jks -alias newswipe \
        -keyalg RSA -keysize 4096 -validity 10000

# 서명해서 빌드하기
export NEWSWIPE_KEYSTORE=$PWD/release.jks
export NEWSWIPE_KEYSTORE_PASSWORD=...
export NEWSWIPE_KEY_ALIAS=newswipe
export NEWSWIPE_KEY_PASSWORD=...
./gradlew assembleRelease
```

> **키스토어는 잃어버리면 안 됩니다.** 같은 키로 서명한 APK만 기존 설치본을 업데이트할 수 있습니다. 안전한 곳에 따로 백업해 두세요.
> `.gitignore`가 `*.jks`, `*.keystore`, `release-keystore*`를 제외하지만, 키스토어와 비밀번호를 저장소에 올리지 않도록 늘 확인하세요.

## GitHub Actions

워크플로는 세 개입니다. 브랜치 푸시·풀 리퀘스트로는 돌지 않고, Actions 탭에서 수동(workflow_dispatch)으로 돌립니다.

| 워크플로 | 수동 실행 | `v*` 태그 푸시 |
|---|---|---|
| **Build** (`build.yml`) | 온라인 판만: 테스트(`testOnlineDebugUnitTest`, 공통 테스트 포함)와 릴리스 APK(`assembleOnlineRelease` → `NewSwipe-<ref>.apk` 아티팩트) | 세 판 모두: 테스트(`testDebugUnitTest`), 온라인·오프라인 판의 릴리스 APK(GitHub 릴리스에 붙인다), Google Play 판의 AAB(`bundlePlayRelease` → `NewSwipe-<ref>.aab` 아티팩트) |
| **Build offline** (`build-offline.yml`) | 오프라인 판만: 테스트(`testOfflineDebugUnitTest`, 공통 테스트 포함)와 릴리스 APK(`NewSwipe-Offline-<ref>.apk` 아티팩트) | 돌지 않는다 |
| **Build play** (`build-play.yml`) | Google Play 판만: 테스트(`testPlayDebugUnitTest`, 공통·인터넷 판 테스트 포함), Play Console에 올리는 AAB(`NewSwipe-<ref>.aab`), 올리기 전에 기기에서 시험할 APK(`NewSwipe-Play-<ref>.apk`) | 돌지 않는다 (Build가 같은 AAB를 만든다) |

APK·AAB 아티팩트는 zip으로 묶지 않고 올려서(`archive: false`) 실행 페이지에서 누르면 `.apk`·`.aab` 파일로 바로 받아집니다.

릴리스 서명을 쓰려면 저장소 **Settings › Secrets and variables › Actions**에 아래 네 개를 등록합니다.

| 시크릿 | 내용 |
|---|---|
| `KEYSTORE_BASE64` | 키스토어 파일을 base64로 인코딩한 한 줄 (`base64 -w0 release.jks`, macOS는 `base64 -i release.jks`) |
| `KEYSTORE_PASSWORD` | 키스토어 비밀번호 |
| `KEY_ALIAS` | 키 별칭 |
| `KEY_PASSWORD` | 키 비밀번호 |

`KEYSTORE_BASE64`가 없으면 워크플로는 디버그 키로 빌드하고 실행 요약에 경고를 띄웁니다. 이때는 태그를 푸시해도 **GitHub 릴리스를 게시하지 않습니다** (디버그 키로 서명된 APK가 릴리스로 나가지 않게). 포크에서 열린 풀 리퀘스트는 시크릿을 받지 못하니 이 경우가 정상입니다.

## 새 버전 내보내기

1. `app/build.gradle.kts`의 `versionCode`를 올리고 `versionName`을 바꿉니다.
2. 변경을 `main`에 합칩니다.
3. 태그를 푸시합니다.

   ```bash
   git tag v1.0.1
   git push origin v1.0.1
   ```

4. Build 워크플로가 온라인·오프라인 판의 APK를 `NewSwipe-v1.0.1.apk`, `NewSwipe-Offline-v1.0.1.apk`로 이름을 붙여 GitHub 릴리스에 올리고, 릴리스 노트를 자동으로 만듭니다. Google Play 판의 AAB는 릴리스에 붙지 않고 Actions의 `NewSwipe-v1.0.1.aab` 아티팩트로 받습니다.

## Google Play에 올리기

1. `v*` 태그 릴리스(또는 수동으로 돌린 Build play) 실행 결과의 아티팩트에서 `NewSwipe-<ref>.aab`를 받습니다. Google Play 판(play flavor)입니다:
   인터넷 권한이 있고(팩 받기·번역), 앱 안 업데이트 설치 기능은 없습니다. Play Console의 데이터 보안 항목은 번역할 글을 번역 엔진으로 보내는 것을 반영해야 합니다. 릴리스 키로 서명된 것이어야 합니다 (위 '릴리스 서명' 참고).
2. Play Console의 새 릴리스에 올립니다. 올릴 때마다 `versionCode`가 이전보다 커야 합니다.
3. **서명:** Play 앱 서명을 쓰면 Play에서 설치한 앱의 최종 서명은 Play가 관리하는 키로 이루어져, GitHub APK와 서명이 달라 서로 덮어 설치할 수 없습니다. 같은 서명을 쓰려면 Play Console에서 앱 서명 키를 등록할 때 이 키스토어를 가져오는 방법을 쓰는데, 첫 릴리스를 만들 때만 고를 수 있는 것으로 알고 있습니다. 자세한 내용은 Play Console 도움말을 확인하세요.
4. 2023-11-13 이후 만든 개인 개발자 계정은 정식 출시 전에 12명 이상이 14일 연속 참여하는 비공개 테스트를 마쳐야 합니다 ([안내](https://support.google.com/googleplay/android-developer/answer/14151465)).

## 배포 전 기기에서 확인할 것

`targetSdk 36`에서는 아래가 달라지므로 실제 기기로 확인하세요.

- **하단 바:** 제스처 탐색(Android 13 이상은 키보드 아래에 ˅·입력기 전환 버튼 줄이 생김)·버튼 탐색·제스처 핸들 숨김, 세로·가로, 폴더블 접음·펼침, 태블릿 작업 표시줄에서 키가 하단 바와 겹치지 않고 키와 하단 바 사이에 빈 띠가 생기지 않는지, 키보드를 띄운 채 탐색 방법을 바꿔도 맞는지. 버튼 탐색에서 폴더블을 접고 펴거나 화면을 돌린 직후, 전체 화면 영상·게임에서 입력 창을 눌렀을 때도 맨 아래 줄이 하단 바에 가려지지 않는지 (#250). 키보드가 내려가 있는 동안 탐색 방법을 바꾸고 다시 올렸을 때도 맞는지. 키보드 창이 화면 전체 크기이므로, 자판 바로 위의 앱 화면이 눌리고 스크롤되는지, 앱의 입력란이 도구 막대 바로 위까지 올라오는지, 키보드가 올라오고 내려갈 때 앱 화면이 튀거나 어두워지지 않는지. 키보드를 내리고 1초 이상 지난 뒤 다시 올릴 때와 내리자마자 바로 다시 올릴 때 모두 늦거나 깜빡이지 않고, 내려가는 움직임이 중간에 끊기지 않는지. 가로 모드에서 키보드가 카메라 구멍(잘린 화면) 위까지 화면 가로 끝까지 펼쳐지고 그쪽에 앱 화면이 보이는 빈 띠가 없는지 (키보드 창은 잘린 화면 위까지 놓고, 잘린 화면 인셋은 무시한다). 라이트·다크 모드에서 하단 바 아이콘이 키보드 배경과 구분되는지 (비보 등). 키보드 테마를 시스템 화면 모드와 다른 색으로 바꿨을 때 하단 바도 같은 색이 되고 그 위에 흰색·검은색 막이 깔리지 않는지 (갤럭시, 버튼·제스처 탐색 모두).
- **Android 9~14 (edge-to-edge):** 설정 화면·첫 시작 가이드·각 편집 화면이 상태 표시줄·하단 바 뒤까지 그려지고 그 자리에 화면 배경색이 보이는지, 머리글과 맨 아래 내용이 바에 가리지 않는지, 앱의 화면 모드를 시스템과 다르게 골랐을 때 바 아이콘이 배경과 구분되는지, 입력 창을 누르면 키보드가 내용을 가리지 않는지 (키보드 사용자화·한 손 모드 화면은 키보드가 아래를 덮는 것이 정상). 키보드는 하단 바 영역까지 키보드 배경색으로 채워지고(사용자 키보드 테마 색 포함) 키가 하단 바와 겹치거나 키 아래에 빈 띠가 두 겹으로 생기지 않는지.
- **큰 화면 (태블릿, 폴더블 내부 화면):** 설정 화면 등 9개 화면이 `screenOrientation="portrait"`로 선언되어 있는데, 36에서는 큰 화면에서 이 값이 무시됩니다. 가로나 분할 창에서도 열려도 레이아웃이 깨지지 않는지.
- **뒤로 가기:** 첫 시작 가이드와 설정 화면에서 뒤로 가기 동작 (예측형 뒤로 가기가 켜져 있습니다).
- **떠 있는 키보드:** 버튼·제스처 탐색에서 키보드를 띄웠을 때 하단 바가 투명해지고 아이콘이 뒤의 앱과 구분되는지, 키보드 밖을 누르면 뒤의 앱이 눌리는지, 손잡이로 옮기고 오른쪽 모서리로 크기를 바꿀 때 끊기지 않고 놓은 자리에서 튀지 않는지, 화면 아래 끝까지 끌어 놓으면 아래 키보드로 돌아가는지, 크기를 바꾸는 동안 카드 안이 흐려지는지, 카드 윤곽선이 글자 키 옆에서도 보이는지, 흐릴 때 도구 막대와 자판 사이에 어두운 띠가 생기지 않는지, 화면을 돌리거나 폴더블을 펼칠 때 화면마다 띄운 상태가 따로 남는지, 옮긴 자리와 크기가 화면 방향마다 남고 화면을 돌려도 키보드가 상태 표시줄 아래에 들어가는지, 키보드가 올라오고 내려가는 움직임이 어색하지 않은지.
