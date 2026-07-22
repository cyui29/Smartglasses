# Checklist 05 — OpenAI 장소 의도 분석

대응 Task: [Task 05](../tasks/05-openai-place-intent.md)

- [x] final 문구만 OpenAI에 전송된다.
- [x] Structured Outputs schema가 허용 필드와 타입을 제한한다.
- [x] 모델 지침이 좌표와 존재하지 않는 장소 생성을 금지한다.
- [x] “근처”는 현재 GPS 사용 조건으로 처리된다.
- [x] schema 누락·추가 필드·잘못된 타입 테스트가 있다.
- [x] 길이·허용 문자·필수 필드의 로컬 검증이 있다.
- [x] 불명확한 문장이 clarification 상태가 된다.
- [x] timeout, 429, 5xx 재시도 횟수가 제한되어 있다.
- [x] 요청 취소가 실제 HTTP 호출에 전달된다.
- [x] 키·Authorization·원문 음성·위치가 로그에 없다.
