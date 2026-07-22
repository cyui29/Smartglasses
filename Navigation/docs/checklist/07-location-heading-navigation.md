# Checklist 07 — 위치·방향 추적과 항법 엔진

대응 Task: [Task 07](../tasks/07-location-heading-navigation.md)

- [x] 초기 위치와 연속 위치 업데이트 경로가 분리되어 있다.
- [x] 위치 주기·최소 이동·정확도 기준을 설정할 수 있다.
- [x] rotation vector와 두 단계 폴백이 구현되어 있다.
- [x] 가능한 경우 자북을 진북으로 보정한다.
- [x] `359° -> 1°`, `1° -> 359°` 경계 테스트가 있다.
- [x] 거리와 target/relative bearing 계산 테스트가 있다.
- [x] smoothing과 sector hysteresis 테스트가 있다.
- [x] 낮은 센서 품질에서도 가능한 안내가 유지된다.
- [x] 도착 임계값과 체류 시간 테스트가 있다.
- [x] 종료 시 위치·센서 listener가 해제된다.
