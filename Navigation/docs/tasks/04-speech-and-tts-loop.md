# Task 04 — STT/TTS 연속 루프

## 선행 작업

- Task 02 완료
- Task 03 완료

## 목표

한국어 음성을 반복 인식하고, TTS 출력 중에는 인식을 멈춘 뒤 완료 또는 오류 후 정확히 한 번 재개한다.

## 범위

- `SpeechController`, `TtsController`
- partial/final 문구와 음성 상태
- 오류별 재시작·백오프와 리소스 정리

## 구현 항목

1. 지원 시 on-device recognizer를 사용하고 미지원 시 기본 recognizer로 폴백한다.
2. 한국어 locale, partial result, 자유 발화 모델로 `RecognizerIntent`를 구성한다.
3. partial과 final 결과를 휴대폰 UI 상태에 즉시 반영한다.
4. recognition session 종료 콜백 이후에만 다음 `startListening()`을 호출한다.
5. timeout/no-match에는 짧은 지연, busy/네트워크 오류에는 제한된 지수 백오프를 적용한다.
6. TTS 직전에 recognizer를 정상 중지하고 콜백 정리가 끝난 뒤 발화한다.
7. TTS `onDone`과 `onError`를 단일 재개 경로로 합쳐 STT가 한 번만 재개되게 한다.
8. 화면 또는 세션 종료 시 recognizer와 TTS를 해제하고 예약된 재시작 작업을 취소한다.

## 완료 기준

- partial/final 문구가 UI에 구분되어 표시된다.
- TTS 음성이 STT로 재인식되지 않는다.
- timeout 뒤 자동 복구하며 중복 recognizer가 생성되지 않는다.
- [Task 04 체크리스트](../checklist/04-speech-and-tts-loop.md)를 통과한다.

