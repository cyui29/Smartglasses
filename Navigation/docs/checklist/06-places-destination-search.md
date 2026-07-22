# Checklist 06 — Places API 목적지 검색과 후보 선택

대응 Task: [Task 06](../tasks/06-places-destination-search.md)

- [x] Text Search (New) endpoint를 사용한다.
- [x] API 키와 최소 field mask 헤더를 전달한다.
- [x] 요청에 한국어, 위치 bias, 작은 page size가 있다.
- [x] 좌표가 유효한 응답만 `Destination`으로 변환된다.
- [x] 가까운 요청은 현재 위치 기준 거리로 재정렬된다.
- [x] 결과 0건이 명시적 상태로 표시된다.
- [x] 단일 명확 후보가 목적지로 확정된다.
- [x] 다중 후보는 최대 3개가 선택 UI에 표시된다.
- [x] 위치 미확보와 API 오류가 구분된다.
- [x] 새 검색 실패 후에도 기존 목적지가 유지된다.
