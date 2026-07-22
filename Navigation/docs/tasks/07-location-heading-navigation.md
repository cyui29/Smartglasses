/# Task 07 — 위치·방향 추적과 항법 엔진

## 선행 작업

- Task 01 완료
- Task 03 완료

## 목표

휴대폰 위치와 진북 heading으로 목적지까지의 직선거리와 상대 방위 sector를 안정적으로 계산한다.

## 범위

- `LocationTracker`, `HeadingTracker`, `NavigationEngine`
- 센서 폴백, 필터링, 도착 판정
- 도로 경로 및 턴바이턴은 제외

## 구현 항목

1. 시작 시 `getCurrentLocation()`, 안내 중 `requestLocationUpdates()`를 사용한다.
2. 1~2초 목표 주기, 2~5m 최소 이동, 30m 정확도 기준을 설정 가능하게 둔다.
3. `TYPE_ROTATION_VECTOR`를 우선하고 가속도계+자기장, 이동 bearing 순으로 폴백한다.
4. 가능할 때 `GeomagneticField`로 자북을 진북으로 보정한다.
5. `bearingTo`, `distanceTo`, `normalizeToMinus180To180`로 상대 방위를 계산한다.
6. circular smoothing과 sector hysteresis를 적용하고 8개 또는 16개 sector로 양자화한다.
7. 낮은 위치/heading 품질을 상태로 노출하되 거리 또는 가능한 안내는 유지한다.
8. 20m 초기 임계값 안에 일정 시간 머물 때 도착 처리하고 추적 리소스를 정리한다.

## 완료 기준

- 0/360도 경계에서도 상대 방위가 연속적으로 계산된다.
- 작은 센서 흔들림으로 화살표 sector가 반복 전환되지 않는다.
- fake 위치/heading 경로로 거리, 방향, 도착을 재현할 수 있다.
- [Task 07 체크리스트](../checklist/07-location-heading-navigation.md)를 통과한다.

