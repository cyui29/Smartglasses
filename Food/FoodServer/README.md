# Food Analysis Server

FastAPI service for `POST /v1/food/analyze`. It accepts one JPEG multipart field named `image` and returns the Android food-analysis contract.

`GET /ping` is an unauthenticated health check and returns `{"status":"ok"}`. Use it to confirm LAN connectivity before testing image analysis.

## Setup and start

Requires Python 3.11+. Create a virtual environment, install dependencies, then configure the API key:

```powershell
python -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt
Copy-Item .env.example .env
# Edit .env and set OPENAI_API_KEY
uvicorn main:app --host 0.0.0.0 --port 8000
```

The default model is `gpt-4o-mini`; override it with `OPENAI_MODEL` in `.env`. Do not put secrets in source code or logs.

To permit a web client, set `CORS_ALLOW_ORIGINS` to the exact comma-separated origins required. Native Android does not require CORS.

## LAN address

Find the host IPv4 address with `ipconfig`, then set Android's `ANALYZE_SERVER_URL`, for example:

```properties
ANALYZE_SERVER_URL=http://192.168.0.10:8000
```

Ensure the computer firewall permits inbound TCP port 8000 on the private network.

## Verify

```powershell
curl.exe -F "image=@sample.jpg;type=image/jpeg" http://127.0.0.1:8000/v1/food/analyze
curl.exe http://127.0.0.1:8000/ping
```

Invalid or non-JPEG uploads receive a 4xx JSON error. A model/configuration failure returns HTTP 500 with `{"isFood":false,"status":"failed"}`.
