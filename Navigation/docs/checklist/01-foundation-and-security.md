# Checklist 01 — 프로젝트 기반 설정과 비밀값 안전성

대응 Task: [Task 01](../tasks/01-foundation-and-security.md)

- [x] 네트워크·직렬화·위치·코루틴 테스트 의존성이 선언되어 있다.
- [x] Manifest에 오디오와 위치 권한이 있다.
- [x] Manifest의 `<application>`에 `DAM_ENABLED=true`가 있다.
- [x] 키가 비어 있을 때 크래시 대신 이해 가능한 설정 오류가 표시된다.
- [x] 실제 API 키나 토큰이 추적 파일에 없다.
- [x] HTTP 로그가 API 키와 Authorization 값을 출력하지 않는다.
- [x] 원문 음성 및 정밀 위치를 디버그 로그에 남기지 않는다.
- [x] OpenAI 직접 호출의 개발 전용 제한과 출시 전 프록시 전환 조건이 문서화되어 있다.
- [x] 기존 DisplayAccess 흐름이 컴파일된다.
