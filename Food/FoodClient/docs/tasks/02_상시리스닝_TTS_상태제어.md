# TASK 02. 스트리밍 중 상시 리스닝과 TTS 중 일시정지/재개

## 목표
- 스트리밍이 시작되면 STT 리스닝을 자동으로 시작한다.
- TTS 재생 중에는 STT가 자신의 음성을 다시 듣지 않도록 리스닝을 잠시 멈춘다.
- TTS 종료 후에는 스트리밍이 유지 중인 경우 리스닝을 자동으로 다시 시작한다.

## 작업 범위
- `AndroidManifest.xml`에 `RECORD_AUDIO` 권한을 선언하고 런타임 권한 요청과 거부 UI를 추가한다.
- 마이크 권한이 거부돼도 수동 촬영과 DAT 스트리밍은 계속 사용할 수 있게 한다.
- Android `SpeechRecognizer`를 감싼 `SpeechRecognitionController`와 `TextToSpeech`를 감싼 `TtsController`를 정의해 수명주기와 콜백을 UI에서 분리한다.
- 스트림 상태가 `STREAMING`에 들어가면 STT 리스닝을 시작한다.
- 한 인식 세션이 최종 결과 또는 복구 가능한 오류로 끝나면 짧은 지연 후 재시작한다.
- 스트림이 중단되거나 화면을 벗어나면 STT 리스닝을 정리한다.
- TTS 재생 직전에는 리스닝을 일시 중지한다.
- TTS 완료 콜백 또는 실패 콜백에서 스트리밍 상태를 확인한 뒤 리스닝을 재개한다.
- `isListening`, `isSpeaking`, `voiceError` 상태를 UI와 연결한다.
- 분석 성공 시 서버의 `ttsText`를 우선 사용하고, 없으면 음식명과 조리법으로 읽을 문구를 구성한다.

## 상태 전이 규칙
- `STREAMING -> listening start`
- `TTS start -> listening pause`
- `TTS completed -> listening resume`
- `TTS failed -> listening resume if stream is still active`
- `stream stopped or screen disposed -> listening stop`

## 구현 메모
- 리스닝 시작/중지 호출은 중복 호출에 안전해야 한다.
- TTS 중지나 실패가 발생해도 `isSpeaking`이 계속 `true`로 남지 않게 한다.
- 화면을 벗어난 뒤 TTS 콜백이 늦게 들어와도 리스닝이 다시 켜지지 않도록 현재 스트림 상태를 확인한다.
- `stopStream()`과 `onCleared()`에서 STT/TTS 콜백과 자원을 해제한다.
- STT와 TTS의 Android 구현은 컨트롤러에 두고 `StreamViewModel`은 상태 전이만 조정한다.

## 완료 기준
- 스트리밍 화면 진입 후 리스닝 상태가 UI에 표시된다.
- 분석 결과 TTS가 재생되는 동안 리스닝 상태가 일시 중지로 바뀐다.
- TTS 종료 후 리스닝이 자동으로 재개된다.
- 스트리밍 종료 또는 화면 이탈 시 리스닝이 정리된다.
- 마이크 권한 거부와 늦은 TTS 콜백을 포함한 상태 전이가 fake 컨트롤러 단위 테스트로 검증된다.

## 사용자 테스트
1. MockDeviceKit으로 스트리밍을 시작한다.
2. UI에서 리스닝 상태가 켜지는지 확인한다.
3. 분석 결과가 TTS로 재생되도록 촬영과 분석 흐름을 실행한다.
4. TTS 재생 중 리스닝이 잠시 멈추는지 확인한다.
5. TTS 종료 후 리스닝이 다시 켜지는지 확인한다.
