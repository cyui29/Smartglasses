# TASK 02 체크리스트. 스트리밍 중 상시 리스닝과 TTS 중 일시정지/재개

- [x] `RECORD_AUDIO` 권한이 manifest와 런타임 요청에 추가됐다.
- [x] 마이크 권한 거부 시 수동 촬영과 DAT 스트리밍은 계속 동작한다.
- [x] `SpeechRecognitionController`와 `TtsController`가 Android 구현 세부사항을 분리한다.
- [x] 스트림이 `STREAMING` 상태가 되면 STT 리스닝이 자동 시작된다.
- [x] 최종 결과 또는 복구 가능한 오류 후 리스닝 세션이 지연 재시작된다.
- [x] 스트림이 중단되면 STT 리스닝이 정리된다.
- [x] 화면 이탈 시 STT 리스닝이 정리된다.
- [x] TTS 재생 직전에 STT 리스닝이 일시 중지된다.
- [x] TTS 완료 후 스트리밍 중이면 STT 리스닝이 자동 재개된다.
- [x] TTS 실패 후에도 스트리밍 중이면 STT 리스닝이 자동 재개된다.
- [x] `isListening` 상태가 UI와 실제 리스닝 상태를 일관되게 반영한다.
- [x] `isSpeaking` 상태가 TTS 완료 또는 실패 후 `false`로 돌아온다.
- [x] 화면 이탈 뒤 늦게 도착한 TTS 콜백이 리스닝을 다시 켜지 않는다.
- [x] `stopStream()`과 `onCleared()`에서 STT/TTS 자원과 콜백이 해제된다.
- [x] fake 컨트롤러 상태 전이 단위 테스트가 통과한다.
- [ ] MockDeviceKit에서 TTS 중 리스닝 pause/resume을 확인했다.

