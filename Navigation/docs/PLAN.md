# 음성 기반 목적지 방향 안내 앱 구현 계획

## 1. 목표와 범위

현재 Meta Wearables DAT Android `DisplayAccess` 샘플을 기반으로 다음 경험을 구현한다.

1. 사용자가 휴대폰 마이크에 "근처 스타벅스 매장 알려줘"처럼 목적지를 말한다.
2. 앱은 STT 중간/최종 인식 문구를 휴대폰 UI에 표시하고, 최종 문구를 OpenAI API로 분석한다.
3. 분석된 검색어를 현재 위치와 함께 Places API (New)에 전달하여 실제 장소와 좌표를 확정한다.
4. 휴대폰의 GPS와 방향 센서를 결합해 목적지까지의 직선거리와 상대 방위를 계산한다.
5. Meta Ray-Ban Display에는 방향 인디케이터, 거리, 목적지명, Google Maps Static API 기반 저주기 미니맵을 표시한다.
6. TTS가 안내를 읽는 동안 STT를 일시 정지하고, TTS가 끝나면 자동으로 듣기를 재개한다.

이 단계의 내비게이션은 **도로 경로 기반 턴바이턴이 아니라 목적지를 향한 방위·직선거리 안내**다. Places API (New)와 Maps Static API만으로는 보행/도로 경로와 회전 지시를 만들 수 없다. 추후 턴바이턴이 필요하면 Google Routes API와 경로 이탈/재탐색 정책을 별도 단계로 추가한다.

센서 입력은 DAT가 아닌 **휴대폰의 Fused Location Provider와 회전 벡터 센서**를 사용한다. 현재 적용 중인 공개 DAT Display API에서 안경 GPS/IMU 데이터는 전제로 삼지 않는다.

## 2. 현재 프로젝트에서 유지할 기반

- `WearablesRepository`의 등록 상태, 기기 목록, 기기 메타데이터 관찰 구조를 유지한다.
- 사용자가 고른 기기는 `SpecificDeviceSelector`로 연결한다.
- `DeviceSessionState.STARTED` 이후에만 `session.addDisplay()`를 호출한다.
- `DisplayState.STARTED`가 된 이후에만 내비게이션 콘텐츠 전송을 시작한다.
- `session.errors`, `addDisplay()`, `sendContent()`의 `DatResult` 실패를 UI 상태로 노출한다.
- `STOPPED` 세션은 재사용하지 않고 새 세션을 만든다.
- `Display.sendContent`는 매 호출마다 이전 루트 콘텐츠 전체를 교체한다는 전제로 전송을 조절한다.

초기 정리 항목:

- `AndroidManifest.xml`의 `<application>`에 `com.meta.wearable.mwdat.DAM_ENABLED=true`를 추가한다.
- 기존 자동차 정비 데모 콘텐츠를 내비게이션 화면으로 교체하되, 세션/기기 선택 코드는 가능한 한 보존한다.
- `README.md`에 실제 토큰처럼 보이는 값이 있다면 즉시 폐기·재발급하고 예시 자리표시자로 교체한다. 비밀값은 Git에 커밋하지 않는다.

## 3. 권장 아키텍처

단일 `DisplayViewModel`에 기능을 계속 추가하지 않고, 입력·검색·항법·표시를 독립 계층으로 나눈다.

```text
Android STT ──> SpeechController ──> VoiceQuery
                                      │
                                      v
                              OpenAiPlaceParser
                                      │ PlaceIntent
                                      v
GPS ─────────────────────────> PlacesRepository ──> Destination
 │                                                    │
 ├──> NavigationEngine <── RotationVectorSensor       │
 │         │ NavigationSnapshot <─────────────────────┘
 │         ├──────────────> DisplayRenderer ──> DAT Display
 │         └──────────────> NavigationViewModel ──> Phone Compose UI
 │
 └──> StaticMapRepository ──> cached map URI/state ──> DisplayRenderer

TtsController ── speaking state ──> SpeechController pause/resume
```

핵심 원칙:

- `NavigationSnapshot` 생성은 지도 네트워크 요청과 독립적으로 계속된다.
- 지도 실패는 `MapState`에만 반영하고 `NavigationState`를 실패로 바꾸지 않는다.
- ViewModel은 각 Flow를 `combine`하되, 안경 전송 직전에 `distinctUntilChanged`와 전송 제한을 적용한다.
- 네트워크 DTO, 도메인 모델, UI 상태를 분리한다.
- 모든 장기 작업은 `viewModelScope`/구조화된 코루틴에 귀속하고 세션 종료 시 위치·센서·STT 작업을 해제한다.

### 제안 패키지 구조

```text
.../navigation/
├── audio/
│   ├── SpeechController.kt
│   └── TtsController.kt
├── data/
│   ├── openai/OpenAiPlaceParser.kt
│   ├── places/PlacesRepository.kt
│   └── maps/StaticMapRepository.kt
├── location/
│   ├── LocationTracker.kt
│   └── HeadingTracker.kt
├── domain/
│   ├── NavigationEngine.kt
│   └── NavigationModels.kt
├── display/
│   ├── NavigationDisplayRenderer.kt
│   └── DisplayViewModel.kt
└── ui/
    ├── NavigationScreen.kt
    └── NavigationUiState.kt
```

## 4. 상태와 데이터 모델

### 음성 상태

```kotlin
enum class VoiceState {
    IDLE, LISTENING, PROCESSING, SPEAKING, RETRY_WAIT, ERROR
}
```

허용 전이는 다음과 같다.

```text
IDLE -> LISTENING -> PROCESSING -> LISTENING
                    PROCESSING -> SPEAKING -> LISTENING
LISTENING -> RETRY_WAIT -> LISTENING
모든 상태 -> ERROR 또는 IDLE(사용자 중지/수명주기 종료)
```

### 도메인 모델

- `VoiceQuery(partialText, finalText, confidence)`
- `PlaceIntent(searchText, placeType, localityHint, qualifiers, needsClarification)`
- `Destination(placeId, name, address, latitude, longitude)`
- `UserPose(location, locationAccuracyM, trueHeadingDeg, headingAccuracy)`
- `NavigationSnapshot(destination, distanceM, targetBearingDeg, relativeBearingDeg, arrowSector, arrived)`
- `MapState.Idle | Loading | Ready(uri, anchorLocation, generatedAt) | Stale(uri) | Failed(lastGoodUri, reason)`
- `NavigationUiState`는 음성 문구, 처리 상태, 목적지 후보, 내비게이션 값, 지도 상태, DAT 연결 상태를 합친 읽기 전용 상태다.

## 5. 단계별 구현

### Phase 0 — 설정과 안전 기준

1. Gradle 의존성을 추가한다.
   - Retrofit/OkHttp와 Kotlin serialization 또는 Moshi
   - `play-services-location`
   - 코루틴 테스트 라이브러리
2. Manifest에 다음을 추가한다.
   - `RECORD_AUDIO`
   - `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`
   - DAT의 `DAM_ENABLED=true`
3. 1차 구현은 앱이 전면에 있고 Display 세션이 활성화된 동안만 STT와 위치 추적을 수행한다.
4. 화면이 꺼져도 계속 안내하는 요구가 확정되면 별도 단계에서 location/microphone foreground service, 사용자 알림, 최신 Android의 `FOREGROUND_SERVICE_LOCATION` 및 `FOREGROUND_SERVICE_MICROPHONE` 제약을 적용한다. 백그라운드 마이크를 암묵적으로 활성화하지 않는다.
5. `local.properties` 값을 Gradle에서 읽어 `BuildConfig`로 노출한다.

```properties
OPENAI_API_KEY=...
google_maps_api_key=...
```

- Places API (New)와 Maps Static API는 요구사항대로 동일한 `google_maps_api_key`를 사용한다.
- Google Cloud에서 두 API만 허용하고 쿼터/결제 알림을 설정한다.
- 빈 키일 때는 빌드 또는 앱 시작 시 이해 가능한 설정 오류를 표시한다.
- 릴리스 APK의 `BuildConfig` 비밀값은 추출할 수 있다. 특히 OpenAI는 공식 권고상 모바일 앱에 장기 API 키를 배포하면 안 된다. **직접 호출은 개발용 요구사항으로 구현하되, 배포 전에는 앱 인증이 적용된 백엔드 프록시와 단기 자격 증명 방식으로 전환하는 보안 게이트를 둔다.**

### Phase 1 — 권한, DAT 초기화, 세션 준비

1. Bluetooth, 오디오, 위치 런타임 권한을 용도별로 요청하고 거부/정밀 위치 미허용 상태를 UI에 표시한다.
2. DAT가 요구하는 권한 확인 후 `Wearables.initialize(context)`를 한 번만 호출한다.
3. 등록 완료와 연결된 display-capable 기기를 확인한다.
4. 세션과 Display capability를 현재 샘플 순서대로 연결한다.
5. 펌웨어 업데이트 필요와 안경의 DAT 앱 업데이트 필요 오류를 기존 동작대로 유지한다.
6. `DisplayState.STARTED` 전에는 내비게이션 시작 버튼을 비활성화한다.

### Phase 2 — STT/TTS 루프

1. `SpeechRecognizer` 지원 여부를 확인하고 가능하면 `createOnDeviceSpeechRecognizer()`를 우선 사용한다. 불가능하면 기본 recognizer로 폴백한다.
2. `RecognizerIntent`에 한국어 locale, partial result, 자유 발화 모델을 설정한다.
3. `onPartialResults`와 `onResults`를 휴대폰 Compose UI에 즉시 반영한다. 안경에는 최종 문구 또는 짧게 잘린 상태 문구만 저주기로 보낸다.
4. Android `SpeechRecognizer`는 진정한 무제한 스트리밍 API가 아니므로 한 recognition session이 끝난 뒤에만 다음 `startListening()`을 호출한다.
5. `onResults`, `ERROR_NO_MATCH`, `ERROR_SPEECH_TIMEOUT` 뒤에는 짧은 지연 후 재시작한다. `ERROR_RECOGNIZER_BUSY`와 네트워크 오류에는 지수 백오프와 최대 지연을 적용한다.
6. TTS 직전 `SpeechController.pauseForTts()`로 recognizer를 정상 중지하고 결과/오류 콜백이 끝날 때까지 기다린다.
7. `UtteranceProgressListener.onDone/onError`에서 STT를 한 번만 재개한다. TTS 출력이 STT 입력으로 재인식되는 에코 루프를 막는다.
8. 화면/세션 종료 시 `SpeechRecognizer.destroy()`와 `TextToSpeech.shutdown()`을 호출한다.

TTS 사용 시점:

- 목적지 후보 확인: "가장 가까운 스타벅스 강남점으로 안내할까요?"
- 목적지 확정 및 도착
- 위치/네트워크 오류 중 사용자의 조치가 필요한 경우

### Phase 3 — OpenAI 장소 의도 분석

1. 최종 STT 문구만 OpenAI Responses API로 보낸다. partial 문구는 보내지 않는다.
2. Structured Outputs의 JSON Schema로 다음 값만 반환하도록 제한한다.

```json
{
  "searchText": "스타벅스",
  "placeType": "cafe",
  "localityHint": null,
  "qualifiers": ["nearest"],
  "needsClarification": false
}
```

3. 시스템 지침에는 다음 규칙을 둔다.
   - 사용자 발화에서 장소 검색 의도만 추출한다.
   - 임의의 위도·경도나 존재하지 않는 매장을 생성하지 않는다.
   - "근처"는 텍스트로 좌표화하지 않고 앱의 현재 GPS를 사용한다.
   - 목적지가 불명확하거나 장소 요청이 아니면 `needsClarification=true`로 반환한다.
4. 응답 JSON을 로컬 schema로 다시 검증하고 길이·허용 문자·필수 필드를 검사한다.
5. 타임아웃, 429, 5xx에 제한된 재시도를 적용하고 취소 가능한 요청으로 만든다.
6. 원문 음성 기록과 위치 좌표를 로그에 남기지 않는다. 디버그 로그에도 API 키/Authorization header를 마스킹한다.

OpenAI는 장소 문장을 검색 가능한 구조로 바꾸는 역할만 담당하고, 실제 장소 존재 여부와 좌표는 Places가 결정한다.

### Phase 4 — Places API (New) 목적지 검색

1. `POST https://places.googleapis.com/v1/places:searchText`를 사용한다.
2. 헤더에 동일 Google key와 최소 field mask를 전달한다.

```text
X-Goog-Api-Key: <google_maps_api_key>
X-Goog-FieldMask: places.id,places.displayName,places.formattedAddress,places.location
```

3. 요청에는 OpenAI가 만든 `textQuery`, `languageCode=ko`, 현재 GPS 중심의 `locationBias.circle`, 작은 `pageSize`를 넣는다.
4. "근처/가까운" 요청은 현재 위치와 각 결과의 거리를 앱에서 다시 계산해 가까운 순으로 정렬한다.
5. 결과가 하나이고 명확하면 목적지로 확정한다. 유사한 후보가 여러 개면 상위 3개를 휴대폰 UI에 표시하고 음성 또는 탭으로 선택하게 한다.
6. 결과 0건, 위치 미확보, API 오류를 각각 구분한다. 기존 내비게이션이 진행 중이면 새 검색 실패 때문에 기존 목적지를 지우지 않는다.

### Phase 5 — 위치와 방향 계산

1. `FusedLocationProviderClient`에서 시작 시 `getCurrentLocation()`으로 초기 위치를 얻고, 안내 중에는 `requestLocationUpdates()`를 사용한다.
2. 보행 기준 초기값:
   - 위치 갱신 목표: 1~2초
   - 최소 이동 거리: 2~5m
   - 허용 정확도: 예를 들어 30m 이하; 그보다 나쁘면 UI에 "위치 정확도 낮음" 표시
3. heading은 raw gyroscope 적분값이 아니라 `TYPE_ROTATION_VECTOR`를 우선 사용한다. 회전 벡터가 없으면 가속도계+자기장 센서 조합으로 폴백하고, 둘 다 없으면 이동 중 `Location.bearing`을 제한적으로 사용한다.
4. 계산식:

```text
targetBearing = currentLocation.bearingTo(destination)
relativeBearing = normalizeToMinus180To180(targetBearing - trueHeading)
distance = currentLocation.distanceTo(destination)
```

5. 자북 heading을 진북 기준으로 보정할 수 있으면 `GeomagneticField`의 declination을 적용한다.
6. 센서 노이즈에는 low-pass/circular smoothing을 적용하고, 경계에서 화살표가 떨리지 않도록 sector hysteresis를 둔다.
7. 상대 방위를 8개 또는 16개 sector로 양자화한다. Display DSL에서 임의 회전 애니메이션을 전제로 하지 않고 검증된 텍스트 화살표/방향별 HTTPS 이미지 자산을 사용한다.
8. 거리 임계값(초기 20m, 현장 튜닝) 안에 일정 시간 머물면 도착 처리하고 STT/TTS 및 위치 추적을 정리한다.

### Phase 6 — 저주기 Maps Static 미니맵

1. 지도 URL은 `https://maps.googleapis.com/maps/api/staticmap`에 다음을 포함한다.
   - 현재 위치 중심 또는 현재/목적지가 모두 보이는 viewport
   - 현재 위치와 목적지 marker
   - MVP에서는 두 지점을 잇는 직선 path(도로 경로로 오해되지 않도록 UI 문구 구분)
   - 안경 화면에 맞춘 `size`, `scale`, `language=ko`, `key`
2. URL parameter는 모두 안전하게 인코딩한다.
3. 지도 생성 정책의 초기값:
   - 최초 목적지 확정 시 즉시 1회
   - 마지막 지도 anchor에서 30m 이상 이동했을 때만
   - 마지막 성공 후 최소 15초가 지나야 함
   - 목적지 또는 zoom 모드가 바뀌면 즉시
   - 위치 이벤트는 `debounce`하고 동일한 quantized center는 `distinctUntilChanged`
4. HTTP client의 메모리/디스크 캐시와 마지막 성공 URI를 재사용한다. 같은 지도 URI는 화살표 갱신 때 재생성하지 않는다.
5. 지도 요청 상태와 내비게이션 계산 상태를 분리한다.
   - 요청 실패: 마지막 성공 지도를 `Stale`로 계속 표시
   - 성공 지도 없음: 지도 영역 대신 "지도 불러오기 실패"를 표시
   - 어느 경우든 방향, 거리, 목적지명 갱신은 계속 수행
6. HTTP status, content type, 이미지 decode 가능 여부를 확인한 후에만 `Ready`로 교체한다.

### Phase 7 — 휴대폰 UI와 안경 UI

휴대폰 Compose 화면:

- DAT 등록/기기/Display 준비 상태
- 마이크와 위치 권한 상태
- 현재 STT partial/final 문구
- OpenAI 분석/Places 검색 진행 상태
- 목적지 후보 목록과 선택/취소
- 현재 목적지, 거리, 위치 정확도, heading 품질
- STT 듣기/일시정지, 목적지 취소, 재검색 버튼
- 사용자 조치가 가능한 오류 메시지

안경 화면은 하나의 `flexBox` 루트로 구성한다.

```text
┌──────────────────────────────┐
│ 스타벅스 강남점       320 m  │
│             ↗                │
│      [저주기 미니맵 이미지]   │
│ 듣는 중… / "근처 스타벅스"   │
└──────────────────────────────┘
```

전송 정책:

- 화살표 sector 변경, 거리 표시 구간 변경, 음성/오류 상태 변경 시에만 새 콘텐츠를 만든다.
- heading 원시 센서 주기대로 `sendContent()`하지 않는다.
- 기본 최대 전송률을 1~2Hz로 제한하고 현장 측정 후 낮춘다.
- 지도 URI는 지도 갱신 정책이 발동할 때만 바꾼다.
- 오래 걸리는 작업은 Display callback에서 실행하지 않고 ViewModel event로 전달한다.
- `sendContent` 실패는 제한적으로 재시도하되 위치/방향 계산 Flow는 취소하지 않는다.

## 6. 오류 및 복구 정책

| 실패 지점 | 사용자 표시 | 자동 복구 | 기존 안내 유지 |
|---|---|---|---|
| STT timeout/no match | 듣는 중 상태 유지 | 짧은 지연 후 재시작 | 예 |
| STT 권한 거부 | 권한 요청 안내 | 사용자 조치 필요 | 위치 안내는 유지 |
| OpenAI 오류/invalid JSON | 문장 분석 실패 | 제한 재시도 또는 다시 말하기 | 예 |
| Places 0건 | 후보 없음 | 더 구체적인 문구 요청 | 예 |
| GPS 일시 손실 | 마지막 위치/정확도 경고 | 위치 업데이트 대기 | 제한적으로 예 |
| heading 센서 불량 | 방향 신뢰도 낮음 | 이동 bearing 폴백 | 거리 안내 유지 |
| Static Map 실패 | 마지막 지도 또는 placeholder | 다음 지도 trigger에서 재시도 | **예** |
| `sendContent` 실패 | 휴대폰 snackbar | backoff 후 최신 snapshot 재전송 | 계산은 유지 |
| Display/session 정지 | 연결 끊김 | terminal stop이면 새 세션 필요 | 휴대폰 상태 보존 |

## 7. 테스트 계획

### 단위 테스트

- OpenAI structured output 정상/누락/잘못된 schema 파싱
- Places DTO 변환, 0/1/다중 후보, 거리 정렬
- 방위 정규화: `359° -> 1°`, `1° -> 359°` 경계
- 8/16 sector 분류와 hysteresis
- heading smoothing과 위치 정확도 필터
- 도착 판정
- 지도 갱신: 29m/30m 경계, 15초 제한, 목적지 변경
- 지도 실패 시 `NavigationSnapshot`이 계속 방출되는지 검증
- TTS 종료/오류 후 STT가 정확히 한 번 재시작되는지 검증

### 통합 테스트

- Mock OpenAI/Places/Static Maps 서버로 timeout, 429, 5xx, malformed body 시험
- fake location route와 fake heading Flow로 화살표 전환 검증
- 동일 위치 이벤트 폭주 시 Static Maps 요청 횟수 및 Display 전송 횟수 검증
- Android emulator의 가상 위치/센서로 이동 및 회전 시험
- DAT Display 연결/일시정지/종료 후 observer와 resource 정리 검증

### 실기기/안경 테스트

- 실외 GPS 정확도와 자기장 간섭 환경에서 방향 안정성 측정
- TTS 음성이 STT로 재인식되지 않는지 확인
- 30분 안내 동안 배터리, 네트워크 요청 수, `sendContent` 성공률 기록
- 지도 서버 장애 중에도 화살표와 거리가 계속 갱신되는지 확인
- 안경 분리/접기/재연결 및 앱 background/foreground 전환 확인

## 8. 구현 순서와 완료 기준

1. **기반 설정 완료**: 의존성·Manifest·키 검증 후 앱이 기존 DisplayAccess 흐름으로 연결된다.
2. **음성 루프 완료**: STT 문구가 UI에 나오고 TTS 중 정지/종료 후 재개된다.
3. **목적지 검색 완료**: 음성 문구가 OpenAI schema를 거쳐 Places의 실제 좌표로 변환된다.
4. **항법 엔진 완료**: fake/실제 위치와 heading으로 거리와 화살표 sector가 안정적으로 나온다.
5. **안경 표시 완료**: Display에 목적지, 화살표, 거리, STT 상태가 제한된 전송률로 표시된다.
6. **미니맵 완료**: 동일 Google key로 Static Map이 표시되고 이동 임계값/최소 주기를 만족한다.
7. **복구 완료**: 지도 실패, 네트워크 실패, 세션 중단 테스트를 통과한다.
8. `./gradlew test`, `./gradlew lint`, `./gradlew assembleDebug`가 성공하고 수동 체크리스트를 통과한다.

최종 인수 조건:

- "근처 스타벅스 매장 알려줘" 발화가 휴대폰 UI에 보이고 실제 Places 후보로 연결된다.
- 목적지 선택 후 휴대폰 방향 변화에 맞춰 안경 화살표가 갱신된다.
- TTS 재생 중 STT가 멈추고 완료 후 자동 재개된다.
- 위치가 30m 미만 변하거나 15초가 지나지 않으면 새 Static Maps 요청이 발생하지 않는다.
- Static Maps를 강제로 실패시켜도 방향/거리 안내는 멈추지 않는다.
- API 키, Authorization header, 원문 위치/음성이 로그 또는 Git에 남지 않는다.

## 9. 참고 문서

- [Meta DisplayAccess sample](https://github.com/facebook/meta-wearables-dat-android/tree/main/samples/DisplayAccess)
- [Meta Wearables DAT Android reference](https://wearables.developer.meta.com/docs/reference/android/dat/0.8)
- [OpenAI Structured Outputs](https://developers.openai.com/api/docs/guides/structured-outputs)
- [OpenAI API key safety](https://help.openai.com/en/articles/5112595-best-practices-for-api-key-safety)
- [Places API (New) Text Search](https://developers.google.com/maps/documentation/places/web-service/text-search)
- [Maps Static API](https://developers.google.com/maps/documentation/maps-static/start)
- [Android SpeechRecognizer](https://developer.android.com/reference/android/speech/SpeechRecognizer)
- [Android location updates](https://developer.android.com/develop/sensors-and-location/location/request-updates)
- [Android rotation vector sensor](https://developer.android.com/develop/sensors-and-location/sensors/sensors_motion)
