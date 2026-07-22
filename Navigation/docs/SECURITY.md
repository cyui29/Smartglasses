# Security policy for external APIs

## Sensitive data

Treat all of the following as sensitive:

- OpenAI API keys and `Authorization` headers
- Google Maps Platform keys and `X-Goog-Api-Key` headers
- GitHub package tokens and Meta application credentials
- exact user location, raw speech text, and API request/response bodies containing either

Sensitive values must not be committed, logged, included in exception messages, attached to analytics, or copied into screenshots and issue reports. HTTP request/response body logging is disabled. If diagnostic logging is introduced later, it must use an explicit allowlist of nonsensitive metadata; header redaction alone is insufficient because locations and speech can be present in URLs or bodies.

## Local development

- Keep credentials only in the ignored root `local.properties` file or an approved environment secret store.
- `AppConfiguration` may report missing property names, but never their values.
- Restrict the Google key to Places API (New) and Maps Static API, and configure quotas and billing alerts.
- Revoke and replace any credential that has appeared in a tracked file, shared output, or other uncontrolled location.

## Release gate

Embedding a secret in `BuildConfig` does not make it secret; values can be extracted from an APK. Direct OpenAI calls from this Android client are therefore development-only.

Before a production or externally distributed build:

1. Route OpenAI requests through an authenticated application backend.
2. Keep the long-lived OpenAI credential only on that backend.
3. Add per-user authorization, request validation, rate limits, quotas, abuse monitoring, and key rotation.
4. Review Google Maps Platform key restrictions for both enabled web-service APIs and use a backend proxy if the chosen restriction model cannot safely authorize mobile REST traffic.
5. Add an automated secret scan and a release check that rejects non-placeholder credentials in tracked files.

A release does not pass this gate while a long-lived OpenAI API key is embedded in the app.
