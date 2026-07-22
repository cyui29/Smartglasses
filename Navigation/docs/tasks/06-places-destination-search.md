# Task 06 — Places API 목적지 검색과 후보 선택

## 선행 작업

- Task 03 완료
- Task 05 완료

현재 위치는 Task 03의 `UserPose`/위치 인터페이스를 입력으로 받으며, 실제 센서 연결은 Task 07에서 완성한다.

## 목표

`PlaceIntent`와 현재 위치로 실제 Places 후보를 찾고, 한 목적지를 안전하게 확정한다.

## 범위

- Places API (New) Text Search
- DTO 변환, 근접 정렬, 0/1/다중 후보 처리
- 기존 안내 보존 정책

## 구현 항목

1. `places:searchText`에 최소 field mask와 Google API 키를 전달한다.
2. `textQuery`, `languageCode=ko`, 현재 위치 중심의 `locationBias.circle`, 작은 `pageSize`를 구성한다.
3. 응답을 `Destination`으로 변환하고 필수 좌표가 없는 항목을 제외한다.
4. 가까운 요청은 앱에서 실제 직선거리를 계산해 다시 정렬한다.
5. 명확한 단일 결과는 확정하고, 유사한 결과는 상위 3개를 탭 또는 음성 선택용으로 제공한다.
6. 위치 미확보, 0건, 네트워크/API 오류를 서로 다른 상태로 표현한다.
7. 새 검색이 실패해도 진행 중인 기존 목적지는 유지한다.

## 완료 기준

- 실제 Places 결과만 목적지 좌표가 된다.
- 0/1/다중 후보 흐름이 각각 동작한다.
- 가까운 요청의 결과가 현재 위치 기준으로 정렬된다.
- [Task 06 체크리스트](../checklist/06-places-destination-search.md)를 통과한다.
