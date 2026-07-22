# Task 08 — 저주기 Static Map 미니맵

## 선행 작업

- Task 03 완료
- Task 06 완료
- Task 07 완료

## 목표

현재 위치와 목적지를 보여 주는 미니맵을 낮은 요청 빈도로 생성하고, 지도 장애가 항법 안내를 중단하지 않게 한다.

## 범위

- Static Maps URL과 이미지 검증
- 30m/15초 갱신 정책, 캐시, stale/failed 상태
- 지도에는 직선 path만 표시하며 도로 경로로 표현하지 않음

## 구현 항목

1. 현재/목적지 marker, viewport, 직선 path, 화면 크기, `language=ko`, key를 안전하게 URL 인코딩한다.
2. 목적지 확정 시 최초 1회, 목적지·zoom 변경 시 즉시 요청한다.
3. 일반 이동은 anchor에서 30m 이상이고 마지막 성공 후 15초 이상일 때만 요청한다.
4. 위치 이벤트를 debounce하고 quantized center를 중복 제거한다.
5. HTTP 메모리/디스크 캐시와 마지막 성공 URI를 재사용한다.
6. status, content type, 이미지 decode 가능 여부를 확인한 후 `Ready`로 바꾼다.
7. 실패 시 마지막 성공 지도를 `Stale`로 유지하고, 없으면 placeholder와 `Failed`를 표시한다.
8. 지도 요청과 `NavigationSnapshot` Flow를 분리한다.

## 완료 기준

- 29m 이동 또는 15초 미만에는 새 요청이 없다.
- 30m 이상 이동하고 최소 시간이 지난 뒤 한 번 갱신된다.
- 지도 서버 실패 중에도 거리와 방위 snapshot이 계속 나온다.
- [Task 08 체크리스트](../checklist/08-static-map.md)를 통과한다.

