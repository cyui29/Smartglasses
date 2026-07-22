# Checklist 10 — 오류 복구와 최종 검증

대응 Task: [Task 10](../tasks/10-recovery-and-release-verification.md)

## 자동 테스트

- [ ] OpenAI schema 정상/누락/오류 테스트가 통과한다.
- [ ] Places 0/1/다중 후보와 거리 정렬 테스트가 통과한다.
- [ ] 방위 경계, sector, hysteresis, 도착 테스트가 통과한다.
- [ ] 지도 29m/30m 및 15초 경계 테스트가 통과한다.
- [ ] TTS 완료/오류 뒤 STT 1회 재개 테스트가 통과한다.
- [ ] timeout, 429, 5xx, malformed body 통합 테스트가 통과한다.
- [ ] 위치 이벤트 폭주 시 지도·Display 요청 상한 테스트가 통과한다.
- [ ] `./gradlew test`가 성공한다.
- [ ] `./gradlew lint`가 성공한다.
- [ ] `./gradlew assembleDebug`가 성공한다.

## 사용자 수동 테스트

- [ ] “근처 스타벅스 매장 알려줘”가 UI에 표시되고 실제 후보가 나온다.
- [ ] 후보 선택 후 휴대폰 회전에 맞춰 안경 화살표가 변한다.
- [ ] TTS 중 STT가 멈추고 완료 후 자동 재개된다.
- [ ] 30m 미만 이동 또는 15초 미경과 시 지도 요청이 없다.
- [ ] Static Maps 장애 중에도 거리와 방향이 계속 갱신된다.
- [ ] GPS/heading 품질 저하가 경고로 표시되고 가능한 안내는 유지된다.
- [ ] 안경 분리·접기·재연결 후 새 세션으로 복구된다.
- [ ] 앱 background/foreground 전환에서 중복 observer가 생기지 않는다.
- [ ] 30분 동안 배터리·네트워크 요청·전송 성공률을 기록했다.
- [ ] 로그와 Git에 키, Authorization, 원문 음성·위치가 없다.

