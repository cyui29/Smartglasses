# Task 03 — 도메인 모델과 상태 뼈대

## 선행 작업

- Task 01 완료

## 목표

음성, 장소, 위치, 항법, 지도, DAT 상태를 네트워크 DTO와 분리된 작은 도메인 모델로 정의한다.

## 범위

- `VoiceState`, `VoiceQuery`, `PlaceIntent`, `Destination`, `UserPose`
- `NavigationSnapshot`, `MapState`, `NavigationUiState`
- 계층별 패키지와 ViewModel 상태 결합 구조

## 구현 항목

1. 계획의 도메인 모델을 불변 타입으로 정의하고 단위와 null 가능성을 명확히 한다.
2. `VoiceState`의 허용 전이를 한 곳에서 관리한다.
3. 지도 실패를 항법 실패와 분리할 수 있도록 `MapState`를 별도 sealed 타입으로 둔다.
4. 네트워크 DTO에서 도메인 모델로 변환하는 경계를 정한다.
5. `NavigationUiState`를 읽기 전용으로 노출하고 입력 Flow를 ViewModel에서 결합한다.
6. 장기 작업이 `viewModelScope` 또는 명시적 수명주기에 귀속되도록 인터페이스를 설계한다.

## 완료 기준

- UI와 도메인 코드가 Retrofit/OpenAI/Google 응답 DTO를 직접 참조하지 않는다.
- 지도 실패 상태에서도 유효한 `NavigationSnapshot`을 함께 표현할 수 있다.
- 상태 전이와 기본값을 단위 테스트할 수 있다.
- [Task 03 체크리스트](../checklist/03-domain-models-and-state.md)를 통과한다.

