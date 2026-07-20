# 음식 분석 서버 제작 요청

다음 명세대로 Android 음식 사진 분석 기능을 위한 Python FastAPI 서버를 구현해 주세요.

## 목표와 기술 조건

- Python 3.11 이상과 FastAPI를 사용합니다.
- OpenAI API로 사진을 분석하며, 모델 이름은 `gpt-40-mini`를 사용합니다. API 키는 `OPENAI_API_KEY` 환경 변수에서만 읽고 소스·로그·응답에 노출하지 마세요.
- 실행 진입점, 의존성 목록(`requirements.txt` 또는 동등한 파일), 환경 변수 예시(`.env.example`), 실행 방법을 함께 제공합니다.
- 서비스는 LAN에서 Android 기기가 접속할 수 있도록 `0.0.0.0`에 바인딩할 수 있어야 합니다.
- CORS는 개발용 Android 클라이언트 접속에 필요한 범위로만 설정합니다.

## HTTP 계약

### `POST /v1/food/analyze`

- 요청 본문은 `multipart/form-data`입니다.
- JPEG 파일 필드는 반드시 `image`이며, Android 클라이언트는 파일명을 `capture.jpg`, MIME 타입을 `image/jpeg`로 전송합니다.
- 다른 필드는 요구하지 않습니다.
- 파일 누락·빈 파일·지원하지 않는 MIME 타입은 4xx JSON 오류로 응답합니다.
- OpenAI 호출 실패 등 서버 내부 분석 실패는 5xx 상태와 아래의 실패 JSON 형식을 사용합니다.

Android가 전송하는 요청 예시:

```http
POST /v1/food/analyze HTTP/1.1
Accept: application/json
Content-Type: multipart/form-data; boundary=FoodAnalysis-<uuid>

--FoodAnalysis-<uuid>
Content-Disposition: form-data; name="image"; filename="capture.jpg"
Content-Type: image/jpeg

<JPEG binary bytes>
--FoodAnalysis-<uuid>--
```

음식 분석 성공 시에는 HTTP 200과 정확히 다음 필드를 포함한 JSON을 반환합니다. `recipe`는 Android가 최대 500자로 검증하므로 500자 이하여야 하며, 세 문자열은 공백만으로 구성되면 안 됩니다.

```json
{
  "isFood": true,
  "status": "success",
  "foodName": "김치찌개",
  "recipe": "돼지고기와 김치를 볶은 뒤 물을 붓고 두부와 대파를 넣어 10분간 끓이세요.",
  "ttsText": "김치찌개입니다. 돼지고기와 김치를 볶고 물, 두부, 대파를 넣어 10분간 끓이세요."
}
```

사진에 음식이 없거나 음식으로 판별할 수 없을 때는 HTTP 200으로 아래 JSON을 반환합니다. Android는 `isFood: false` 또는 `status: "not_food"`를 음식 아님으로 처리합니다.

```json
{
  "isFood": false,
  "status": "not_food"
}
```

분석 중 복구할 수 없는 오류가 발생한 경우에는 HTTP 500과 아래 JSON을 반환합니다. Android는 `status: "failed"`를 서버 분석 실패로 처리합니다.

```json
{
  "isFood": false,
  "status": "failed"
}
```

추가 필드는 허용되지만, 위 필드의 이름·대소문자·자료형은 바꾸지 마세요. 응답 `Content-Type`은 `application/json`이어야 합니다.

## OpenAI 분석 동작

- 업로드한 JPEG를 OpenAI의 이미지 입력으로 전달해 음식 여부와 음식명을 판별합니다.
- 음식이면 한국어 `foodName`, 500자 이내의 간결한 한국어 조리/레시피 안내 `recipe`, TTS에 적합한 자연스러운 한국어 `ttsText`를 생성합니다.
- 모델 응답은 서버에서 구조화 JSON으로 강제 또는 엄격히 검증한 후 위 API 계약으로 변환합니다. 모델의 설명문이나 Markdown을 그대로 클라이언트에 전달하지 마세요.
- 모델 결과가 불완전하거나 형식 검증에 실패하면 성공 응답을 만들지 말고 `status: "failed"`로 처리합니다.
- 이미지 데이터·API 키·전체 모델 원문은 로그에 기록하지 마세요. 요청 ID, 처리 시간, 결과 상태 정도만 구조화 로그로 남깁니다.

## Android 서버 주소 설정

Android 앱은 `BuildConfig.ANALYSIS_SERVER_URL`을 사용합니다. 앱 프로젝트 루트의 `local.properties`에서 아래 키를 읽어 이 BuildConfig 필드를 만들도록 Gradle 설정을 구성하거나 수정하세요. `local.properties`는 개인 환경 파일이므로 버전 관리하지 않습니다.

```properties
ANALYZE_SERVER_URL=http://192.168.0.10:8000
```

- 키가 없을 때는 개발에 안전한 명확한 기본값 또는 빌드 실패 방식을 선택하고, 선택한 동작을 문서화하세요.
- Android 클라이언트는 사설 IPv4의 `http` URL만 허용합니다. URL 끝의 슬래시는 있어도 없어도 동작해야 합니다.
- 이 주소에 `/v1/food/analyze`를 붙여 호출합니다.

## 검증 항목

- `curl -F "image=@sample.jpg;type=image/jpeg" http://<host>:8000/v1/food/analyze`로 성공·음식 아님·잘못된 업로드 사례를 확인합니다.
- FastAPI 테스트로 유효한 multipart 업로드, 이미지 누락, 비-JPEG, OpenAI 성공, OpenAI 실패, 음식 아님 응답을 검증합니다. OpenAI 호출은 테스트에서 모킹합니다.
- README에 환경 설정, 서버 시작, LAN IP 확인, curl 검증 방법을 작성합니다.
