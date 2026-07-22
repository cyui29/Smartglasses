# Checklist 04 — Speech and TTS Loop

Task: [Task 04](../tasks/04-speech-and-tts-loop.md)

- [x] On-device STT is preferred with platform recognizer fallback.
- [x] Korean locale and partial results are configured.
- [x] Partial and final phrases have separate callbacks.
- [x] Recognition sessions cannot call `startListening()` concurrently.
- [x] No-match, timeout, and transient errors return to the caller for recovery.
- [x] Busy and transient failures are represented separately.
- [x] STT can be stopped before TTS starts.
- [x] TTS completion and error share one callback path.
- [x] TTS output is not fed back into recognition by lifecycle ownership.
- [x] `stop()` and `release()` clean up recognizer and TTS resources.
