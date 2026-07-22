# Task 05 — OpenAI 장소 의도 분석

## 선행 작업

- Task 03 완료
- Task 04 완료

## 목표

최종 음성 문구를 검색 가능한 `PlaceIntent`로만 변환하고, 모델이 실제 장소나 좌표를 꾸며내지 못하게 한다.

## 범위

- Responses API 요청과 Structured Outputs schema
- 응답 재검증, 재시도, 취소, 보안 로깅
- 실제 장소 존재 확인은 포함하지 않음

## 구현 항목

1. final 문구만 API로 보내고 partial 문구는 요청하지 않는다.
2. `searchText`, `placeType`, `localityHint`, `qualifiers`, `needsClarification`만 허용하는 JSON Schema를 적용한다.
3. 장소 검색 의도만 추출하고 좌표나 매장을 생성하지 않도록 시스템 지침을 구성한다.
4. 로컬에서 필수 필드, 길이, 허용 문자와 schema를 다시 검증한다.
5. timeout, 429, 5xx에 제한된 재시도와 취소를 적용한다.
6. API 키, Authorization 헤더, 원문 음성 및 위치가 로그에 남지 않게 한다.

## 완료 기준

- 정상 응답이 `PlaceIntent`로 변환된다.
- 누락·추가·잘못된 타입의 응답은 명시적 오류가 된다.
- 불명확하거나 장소 요청이 아닌 문장은 `needsClarification=true`로 처리된다.
- [Task 05 체크리스트](../checklist/05-openai-place-intent.md)를 통과한다.

