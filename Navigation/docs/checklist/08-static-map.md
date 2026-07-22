# Checklist 08 — 저주기 Static Map 미니맵

대응 Task: [Task 08](../tasks/08-static-map.md)

- [ ] 모든 Static Maps URL 파라미터가 안전하게 인코딩된다.
- [ ] 현재 위치·목적지 marker와 직선 path가 구분되어 표시된다.
- [ ] 목적지 확정/변경 시 즉시 한 번 요청한다.
- [ ] 29m 이동에서는 새 요청이 없다.
- [ ] 30m 이상 이동과 15초 경과를 모두 만족할 때 갱신한다.
- [ ] 동일 quantized center 이벤트가 중복 요청을 만들지 않는다.
- [ ] 메모리/디스크 캐시와 마지막 성공 URI를 재사용한다.
- [ ] HTTP status, content type, 이미지 decode를 검증한다.
- [ ] 실패 시 마지막 성공 지도가 `Stale`로 남는다.
- [ ] 성공 지도 없음에는 placeholder가 표시된다.
- [ ] 지도 실패 중에도 `NavigationSnapshot`이 계속 방출된다.

