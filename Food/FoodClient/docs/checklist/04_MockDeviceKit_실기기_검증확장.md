# TASK 04 체크리스트. MockDeviceKit 우선 검증과 스마트글래스 실기기 확장

- [ ] MockDeviceKit에서 Ray-Ban Meta mock device를 페어링했다.
- [ ] `plant.mp4` mock 카메라 피드와 `plant.png` 캡처 이미지를 설정했다.
- [ ] MockDeviceKit에서 스트리밍 화면 진입을 확인했다.
- [ ] MockDeviceKit에서 STT 인식 문구 UI 표시를 확인했다.
- [ ] MockDeviceKit에서 `"사진 찍어줘"` 명령이 `capturePhoto()`를 호출하는지 확인했다.
- [ ] MockDeviceKit에서 캡처 이미지 분석 서버 업로드를 확인했다.
- [ ] MockDeviceKit에서 분석 결과 UI 표시를 확인했다.
- [ ] MockDeviceKit에서 TTS 중 리스닝 일시정지와 종료 후 재개를 확인했다.
- [ ] 마이크 권한 거부, 중복 명령, 분석 서버 중단, 스트림 중단 시나리오를 확인했다.
- [ ] fake 구성 요소 JVM 단위 테스트가 통과했다.
- [ ] 연결된 환경에서 `connectedDebugAndroidTest`가 통과했다.
- [ ] 실제 스마트글래스 검증 전 Developer Mode를 확인했다.
- [ ] 실제 스마트글래스에서 등록 상태와 권한 요청을 확인했다.
- [ ] 실제 스마트글래스에서 세션 `STARTED`, `PAUSED`, `STOPPED` 전환 중 리스닝 상태를 확인했다.
- [ ] terminal `STOPPED` 세션을 재사용하지 않고 새 세션을 생성한다.
- [ ] 실제 스마트글래스에서 촬영, 분석, TTS 전체 흐름을 재검증했다.
- [ ] 실기기에서 발생한 등록, 권한, 블루투스, 세션 중단 오류가 로그와 사용자 메시지로 구분된다.
