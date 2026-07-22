# Task 01 — 프로젝트 기반 설정과 비밀값 안전성

## 선행 작업

없음.

## 목표

음성, 위치, 네트워크 기능을 추가할 수 있도록 의존성과 Manifest를 준비하고, 개발용 API 키가 저장소나 로그에 노출되지 않게 한다.

## 범위

- 네트워크, 직렬화, 위치, 코루틴 테스트 의존성 추가
- 오디오·위치 권한과 DAT Display 메타데이터 추가
- `local.properties`의 키를 `BuildConfig`에 연결하고 누락 상태 처리
- README와 추적 파일에서 비밀값 제거
- 이 단계에서는 백그라운드/포그라운드 서비스를 구현하지 않음

## 구현 항목

1. Retrofit/OkHttp와 직렬화 라이브러리 하나, `play-services-location`, 코루틴 테스트 라이브러리를 추가한다.
2. `RECORD_AUDIO`, `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`과 `com.meta.wearable.mwdat.DAM_ENABLED=true`를 Manifest에 추가한다.
3. `OPENAI_API_KEY`, `google_maps_api_key`를 로컬 설정에서 읽되 빈 값이면 사용자가 이해할 수 있는 설정 오류로 변환한다.
4. 키와 Authorization 헤더를 로깅하지 않도록 네트워크 로깅 정책을 정한다.
5. 실제 토큰처럼 보이는 기존 값을 자리표시자로 교체하고 필요 시 폐기·재발급 사실을 기록한다.
6. 출시 전에 OpenAI 직접 호출을 인증된 백엔드 프록시로 전환해야 한다는 보안 게이트를 문서화한다.

## 완료 기준

- 키가 없는 개발 환경에서 원인을 알 수 있는 오류가 표시된다.
- 키 문자열과 원문 위치/음성이 Git 및 로그에 남지 않는다.
- 기존 DAT DisplayAccess 연결 코드가 컴파일된다.
- [Task 01 체크리스트](../checklist/01-foundation-and-security.md)를 통과한다.

