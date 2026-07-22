# Checklist 02 — 권한, DAT 초기화와 Display 세션

대응 Task: [Task 02](../tasks/02-permissions-and-dat-session.md)

- [x] Bluetooth·마이크·위치 권한 상태가 각각 UI에 보인다.
- [x] 거부와 정밀 위치 미허용 상태에 사용자 조치가 제공된다.
- [x] `Wearables.initialize()`가 권한 확인 뒤 한 번만 호출된다.
- [x] 등록 완료 전에는 세션을 만들지 않는다.
- [x] 연결되고 호환되는 display-capable 기기만 선택 가능하다.
- [x] 사용자 선택 기기에 `SpecificDeviceSelector`를 사용한다.
- [x] `DeviceSessionState.STARTED` 전에는 `addDisplay()`가 호출되지 않는다.
- [x] `DisplayState.STARTED` 전에는 내비게이션 시작이 비활성화된다.
- [x] 등록·세션·Display typed 오류가 UI에 표시된다.
- [x] 펌웨어 및 안경 DAT 앱 업데이트 동작이 각각 노출된다.
- [x] 종료 시 observer가 취소되고 Display 제거 후 세션이 정지된다.
- [x] terminal stop 후 기존 세션 대신 새 세션을 만든다.
