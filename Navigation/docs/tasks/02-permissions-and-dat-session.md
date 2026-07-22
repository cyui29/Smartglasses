# Task 02 — 권한, DAT 초기화와 Display 세션

## 선행 작업

- Task 01 완료

## 목표

권한과 등록 상태를 안전하게 처리하고, 사용자가 선택한 display-capable 기기에 올바른 순서로 Display를 연결한다.

## 범위

- Bluetooth·오디오·위치 권한 UI
- DAT 초기화, 등록, 기기 선택, 세션과 Display 수명주기
- 펌웨어 및 안경 DAT 앱 업데이트 오류 처리
- 내비게이션 기능 자체는 포함하지 않음

## 구현 항목

1. 권한을 용도별로 요청하고 거부, 영구 거부, 정밀 위치 미허용 상태를 UI에 노출한다.
2. 요구 권한 확인 뒤 `Wearables.initialize(context)`를 앱 수명 동안 한 번만 호출한다.
3. 기존 `WearablesRepository`의 등록·기기·메타데이터 관찰 구조를 유지한다.
4. 연결되고 호환되는 display-capable 기기만 선택 가능하게 하고 `SpecificDeviceSelector`를 사용한다.
5. 등록 완료 후 세션을 만들고 `DeviceSessionState.STARTED`에서만 `addDisplay()`를 호출한다.
6. `DisplayState.STARTED` 전에는 내비게이션 시작 동작을 비활성화한다.
7. `registrationErrorStream`, `session.errors`, `addDisplay()` 실패를 UI 오류로 변환한다.
8. 펌웨어 업데이트와 `DAT_APP_ON_THE_GLASSES_UPDATE_REQUIRED`에 각각 알맞은 업데이트 동작을 제공한다.
9. 종료 시 Display를 제거하고 세션을 중지한다. `STOPPED` 세션은 재사용하지 않는다.

## 완료 기준

- 권한 승인부터 Display 준비까지 상태가 순서대로 UI에 보인다.
- Display는 세션 STARTED 이후에만 연결되고, 콘텐츠는 Display STARTED 이후에만 허용된다.
- 단말 분리나 terminal stop 뒤 새 세션을 만들 수 있다.
- [Task 02 체크리스트](../checklist/02-permissions-and-dat-session.md)를 통과한다.

