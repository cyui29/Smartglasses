# Task 10 — 오류 복구와 최종 검증

## 선행 작업

- Task 01~09 완료

## 목표

네트워크·센서·DAT 장애에서 가능한 기능을 유지하고, 자동·수동 테스트로 최종 인수 조건을 증명한다.

## 범위

- 오류별 사용자 메시지와 자동 복구 정책
- 단위, 통합, 에뮬레이터, 실기기/안경 테스트
- 빌드·lint·보안 최종 점검

## 구현 항목

1. STT, OpenAI, Places, GPS, heading, Static Map, Display/session 실패를 서로 다른 사용자 조치로 매핑한다.
2. Mock 서버로 timeout, 429, 5xx, malformed body를 시험한다.
3. fake 위치와 heading으로 방향 경계, hysteresis, 도착 판정을 시험한다.
4. 위치 이벤트 폭주 시 지도 요청과 Display 전송 횟수를 검증한다.
5. session pause/stop, 기기 분리·접기·재연결에서 observer와 리소스 정리를 검증한다.
6. 30분 실기기 테스트에서 배터리, 요청 수, `sendContent()` 성공률을 기록한다.
7. 로그와 Git에 키, Authorization 헤더, 원문 음성·위치가 없는지 확인한다.
8. 테스트, lint, debug 빌드를 실행한다.

## 완료 기준

- 계획의 최종 인수 조건을 모두 재현한다.
- 지도 또는 새 검색 실패가 기존 거리·방향 안내를 중단하지 않는다.
- terminal stop 뒤 죽은 세션을 재사용하지 않고 정상 재연결한다.
- `./gradlew test`, `./gradlew lint`, `./gradlew assembleDebug`가 성공한다.
- [Task 10 체크리스트](../checklist/10-recovery-and-release-verification.md)를 통과한다.

