# FoodClient 초기화 설정 실행 계획

## 1. 목표와 범위

- Meta CameraAccess 샘플의 등록, 세션, 스트리밍, 촬영, MockDeviceKit 구조를 유지하면서 음식 분석 흐름을 확장한다.
- 스트리밍 중 STT로 `"사진 찍어줘"`를 인식하면 화면의 촬영 버튼과 동일한 `capturePhoto()` 경로로 사진을 촬영한다.
- 마지막 STT 인식 문구와 음식명/조리법을 스마트폰 UI에 표시하고, 조리법을 포함한 안내를 TTS로 재생한다.
- 조리법은 공백을 포함해 최대 500자로 제한한다.
- 앱은 OpenAI API와 API 키를 전혀 포함하지 않고 로컬 분석 서버만 호출한다.
- 1차 검증은 MockDeviceKit으로 수행하고, 합격 후 동일 흐름을 실제 Meta 스마트글래스로 확장한다.

이번 초기화 task의 산출물은 구현 코드가 아니라 위 요구를 이후 task에서 순서대로 구현하고 검증할 수 있는 계획 문서다.

## 2. 현재 코드 기준점

| 파일/영역 | 현재 책임 | 확장 방향 |
|---|---|---|
| `MainActivity.kt` | Android 권한 요청, `Wearables.initialize()` | `RECORD_AUDIO` 권한 요청과 거부 상태 처리 |
| `WearablesViewModel.kt` | 등록, 기기 선택, DAT 카메라 권한 | 기존 DAT 흐름 유지 |
| `StreamViewModel.kt` | 세션/스트림 수명주기, 프레임 수신, `capturePhoto()` | 촬영 완료 이미지를 분석 흐름에 전달하고 전체 상태 조정 |
| `StreamUiState.kt` | 스트림, 프레임, 촬영 상태 | STT, 분석, TTS 상태 추가 |
| `StreamScreen.kt` | 프리뷰, 정지/촬영 버튼 | 인식 문구, 리스닝/분석 상태, 결과 텍스트 표시 |
| `mockdevicekit/*` | 가상 안경, 영상 피드, 캡처 이미지 설정 | 고정 입력으로 음성 촬영부터 결과 표시까지 반복 검증 |

현재 `capturePhoto()`는 `StreamState.STREAMING`일 때만 실행되고 중복 촬영도 차단한다. 버튼과 음성 명령은 이 공개 함수 하나만 호출해 기존 보호 로직을 공유한다.

## 3. 설계 원칙

### 3.1 역할 분리

- `stream`: DAT 세션/스트림, 프레임, 사진 촬영과 `PhotoData` 변환을 담당한다.
- `voice`: Android `SpeechRecognizer`를 감싼 `SpeechRecognitionController`가 인식 시작/중지와 결과 이벤트만 제공한다.
- `analysis`: `FoodAnalysisRepository`가 이미지 업로드와 서버 응답 변환을 담당한다.
- `tts`: Android `TextToSpeech`를 감싼 `TtsController`가 재생 시작/완료/오류 이벤트를 제공한다.
- `StreamViewModel`: 위 구성 요소를 조정하고 단일 `StreamUiState`를 갱신한다. UI와 네트워크 구현 세부사항을 직접 갖지 않는다.

외부 의존성은 인터페이스로 주입해 STT, 분석 서버, TTS 없이도 ViewModel 상태 전이를 단위 테스트할 수 있게 한다.

### 3.2 단일 촬영 경로

```text
촬영 버튼 ─┐
           ├─> StreamViewModel.capturePhoto()
음성 명령 ─┘
```

- STT 문자열은 앞뒤 공백, 연속 공백, 일반 문장부호를 정규화한 뒤 `"사진 찍어줘"` 명령인지 판정한다.
- 부분 인식 결과는 UI에만 표시하고, 최종 인식 결과에서만 촬영을 실행한다.
- `isCapturing` 또는 `analysisInFlight`인 동안 같은 명령을 무시해 중복 촬영/업로드를 막는다.
- 인식기가 같은 최종 결과를 반복 전달하는 경우를 대비해 짧은 명령 재실행 방지 시간을 둔다.

## 4. 상태 모델과 수명주기

`StreamUiState`에 다음 필드를 추가한다.

- `recognizedSpeech: String`: 화면에 표시할 최신 부분/최종 인식 문구.
- `isListening: Boolean`: STT가 실제로 듣는 중인지 표시.
- `isSpeaking: Boolean`: TTS 재생 상태.
- `analysisInFlight: Boolean`: 서버 요청 진행 상태.
- `foodName: String`: 인식된 음식명.
- `recipeText: String`: 500자 이하 조리법.
- `voiceError: String?`, `analysisError: String?`: 사용자에게 복구 가능한 오류 표시.

정상 상태 전이는 다음으로 고정한다.

```text
StreamState.STREAMING
  -> STT 시작/유지
  -> "사진 찍어줘" 최종 인식
  -> capturePhoto()
  -> 캡처 이미지 분석 서버 업로드
  -> 음식명/조리법 UI 반영
  -> STT 일시정지
  -> TTS 재생
  -> TTS 완료/오류
  -> 스트림이 여전히 STREAMING이면 STT 재시작
```

- `SpeechRecognizer`의 한 세션이 결과 또는 복구 가능한 오류로 끝나면 짧은 지연 후 다시 시작해 스트리밍 동안 상시 리스닝처럼 동작시킨다.
- TTS 시작 전에 STT를 중지해 TTS 음성이 다시 촬영 명령으로 인식되는 피드백을 차단한다.
- `StreamState`가 `STREAMING`이 아니거나 화면을 벗어나면 STT를 중지한다.
- 세션 `PAUSED -> STARTED` 복귀 시 기존 DAT 스트림 재개 정책을 유지하고, 실제 `STREAMING` 상태를 다시 확인한 후 STT를 재개한다.
- `stopStream()`과 `onCleared()`에서 STT, TTS, 분석 작업을 취소/해제하고 종료된 DAT 세션은 재사용하지 않는다.

## 5. 분석 서버 계약

앱은 개발 설정에 주입된 `http://<사설IP>:<port>` 주소의 분석 서버만 호출한다. 예시는 다음과 같다.

```http
POST /v1/food/analyze
Content-Type: multipart/form-data

image=<captured image>
```

```json
{
  "foodName": "김치볶음밥",
  "recipe": "재료와 조리 순서를 포함한 500자 이하 설명",
  "ttsText": "김치볶음밥입니다. ..."
}
```

- 캡처된 `Bitmap`은 회전/반전 보정 후 JPEG로 압축해 multipart 이미지로 전송한다.
- 서버가 OpenAI 호출, 프롬프트, 비밀 키 보관, 음식 판별과 500자 제한을 책임진다.
- 앱도 응답의 필수 필드와 길이를 검증하고 500자를 초과한 조리법은 오류 응답으로 처리한다.
- 비음식 이미지, 분석 실패, 잘못된 JSON, 타임아웃, 연결 실패를 구분해 사용자 메시지와 재시도 동작을 제공한다.
- 서버 기본 URL은 소스에 고정하지 않고 `BuildConfig` 필드나 Gradle 속성으로 주입한다. 로그에 이미지 바이트, 서버 원문, 비밀 값을 남기지 않는다.

## 6. Android 설정

- `AndroidManifest.xml`에 `android.permission.RECORD_AUDIO`를 선언하고 런타임 권한 요청 목록에 포함한다.
- 마이크 권한이 거부되어도 수동 촬영과 DAT 스트리밍은 계속 사용할 수 있게 한다.
- `INTERNET` 권한은 현재 선언을 유지한다.
- 로컬 사설 IP의 `http://` 접속은 debug 빌드에서만 허용한다. `src/debug/AndroidManifest.xml` 또는 debug 전용 network security config로 cleartext를 열고 release 빌드는 기본 차단 상태로 둔다.
- 개발 서버 IP/포트 변경은 로컬 Gradle 속성만 바꾸도록 구성하고 자격 증명과 실제 로컬 주소는 버전 관리에 넣지 않는다.

## 7. 구현 단계

### 단계 1. 상태와 테스트 가능한 경계

1. `StreamUiState`에 STT/분석/TTS 상태를 추가한다.
2. `SpeechRecognitionController`, `FoodAnalysisRepository`, `TtsController` 인터페이스를 정의한다.
3. 음성 명령 정규화/판정 함수와 상태 전이 단위 테스트를 작성한다.

완료 조건: 버튼과 명령이 같은 촬영 함수를 사용하고, 중복 명령/비명령 발화가 단위 테스트로 구분된다.

### 단계 2. STT와 UI

1. 마이크 권한 선언, 요청, 거부 UI를 추가한다.
2. Android `SpeechRecognizer` 구현을 연결하고 부분/최종 문구를 상태로 전달한다.
3. 스트리밍 화면에 최신 인식 문구와 리스닝 상태를 표시한다.
4. 스트림 및 화면 수명주기에 맞춰 인식 세션을 재시작/해제한다.

완료 조건: Mock 스트리밍 중 인식 문구가 갱신되고 `"사진 찍어줘"` 한 번당 촬영 한 번만 시작된다.

### 단계 3. 분석 서버 연결

1. debug용 분석 서버 기본 URL과 cleartext 설정을 추가한다.
2. 이미지 multipart 업로드와 JSON 응답 모델을 구현한다.
3. 캡처 성공 뒤 분석 요청을 시작하고 진행/성공/실패 상태를 UI에 연결한다.
4. 음식명과 500자 이하 조리법을 화면에 표시한다.

완료 조건: 앱에 OpenAI 키/직접 호출 코드가 없고, Mock 캡처 이미지가 사설 IP 서버를 통해 분석되어 결과가 표시된다.

### 단계 4. TTS와 리스닝 조정

1. 분석 결과를 `TextToSpeech`로 재생한다.
2. 재생 시작 직전에 STT를 멈추고 완료/오류 콜백에서 재개한다.
3. 스트림 종료 중에는 완료 콜백이 와도 STT를 재시작하지 않게 한다.

완료 조건: TTS 음성이 STT에 재입력되지 않고, TTS 종료 뒤 사용자의 다음 명령을 다시 받을 수 있다.

### 단계 5. MockDeviceKit 통합 검증

1. Debug 메뉴에서 mock 기기를 enable/pair/power on/unfold/don 한다.
2. `app/src/androidTest/assets/plant.mp4`를 영상 피드, `plant.png`를 캡처 이미지로 설정한다.
3. 정상 흐름과 마이크 거부, 서버 중단, 중복 명령, 스트림 중단 시나리오를 검증한다.
4. 가능한 시나리오는 fake 구성 요소 단위 테스트와 MockDeviceKit 계측 테스트로 자동화한다.

완료 조건: 실기기 없이 음성 촬영부터 UI/TTS/리스닝 재개까지 반복 재현할 수 있다.

### 단계 6. 실제 스마트글래스 확장

1. Developer Mode, 등록, DAT 카메라 권한, Bluetooth 권한을 확인한다.
2. 실제 기기에서 캡처 이미지 방향/크기, Bluetooth 지연, 세션 `PAUSED/STARTED`, 연결 해제를 재검증한다.
3. 네트워크 지연 중 세션이 중단되거나 앱이 백그라운드로 가는 경우의 취소/복구를 확인한다.

완료 조건: Mock에서 합격한 사용자 흐름이 실제 Meta 스마트글래스에서도 중복 촬영이나 리스닝 누락 없이 동작한다.

## 8. 검증 명령

각 구현 단계에서 다음 순서로 검증한다.

```powershell
.\gradlew.bat test
.\gradlew.bat lint
.\gradlew.bat assembleDebug
```

MockDeviceKit 계측 테스트가 추가된 뒤에는 연결된 에뮬레이터/기기에서 다음도 실행한다.

```powershell
.\gradlew.bat connectedDebugAndroidTest
```

## 9. 예상 실행 결과

- 이번 task 실행 직후에는 앱 기능이 바뀌지 않고, 이후 구현 범위와 순서, 인터페이스, 서버 계약, 완료 조건이 확정된다.
- 구현 완료 후 스트리밍 화면은 계속 음성을 듣고 최신 인식 문구를 보여준다.
- 사용자가 `"사진 찍어줘"`라고 말하면 촬영 버튼과 같은 경로로 한 번 촬영하고, 이미지를 로컬 분석 서버에 전송한다.
- 음식명과 500자 이하 조리법이 스마트폰 UI에 표시되고 TTS로 재생된다.
- TTS 중에는 리스닝이 멈추고 종료 후 자동 재개된다.
- 앱 APK와 소스에는 OpenAI API 키나 OpenAI 직접 호출 코드가 포함되지 않는다.

## 10. 사용자 테스트 절차

### MockDeviceKit 1차 테스트

1. 분석 서버를 같은 네트워크의 사설 IP에서 `http://<사설IP>:<port>`로 실행하고 앱의 debug 서버 주소를 맞춘다.
2. Android 기기/에뮬레이터에서 앱을 실행해 Bluetooth, 카메라, 마이크 권한을 허용한다.
3. Debug 메뉴에서 MockDeviceKit을 활성화하고 Ray-Ban Meta mock 기기를 페어링한다.
4. mock 기기에 Power On, Unfold, Don을 순서대로 적용한다.
5. mock 영상과 캡처 이미지를 지정하고 스트리밍 화면에 진입한다.
6. 리스닝 상태가 표시되는지 확인하고 `"사진 찍어줘"`라고 말한다.
7. 인식 문구가 UI에 표시되고 촬영이 정확히 한 번 실행되는지 확인한다.
8. 분석 진행 상태 뒤 음식명과 500자 이하 조리법이 표시되는지 확인한다.
9. TTS 재생 중 리스닝이 멈추고 완료 후 자동 재개되는지 확인한다.
10. 다시 명령해 두 번째 촬영이 가능하고, 서버를 중단했을 때 오류와 재시도 경로가 보이는지 확인한다.
11. 마이크 권한을 거부한 상태에서도 화면 촬영 버튼은 계속 동작하는지 확인한다.

### 스마트글래스 2차 테스트

1. Meta AI 앱에서 Developer Mode를 켜고 앱 등록과 카메라 권한을 완료한다.
2. 실제 안경을 연결하고 스트리밍에 진입해 Mock과 같은 음성 촬영/분석/TTS 절차를 반복한다.
3. 안경을 벗거나 접어 세션을 일시 중단한 뒤 복귀했을 때 스트림과 리스닝이 정상 재개되는지 확인한다.
4. Bluetooth를 끊거나 앱을 종료했을 때 STT, TTS, 분석 작업과 DAT 세션이 정리되는지 확인한다.
