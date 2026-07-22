# Checklist 03 — Domain Models and State

Task: [Task 03](../tasks/03-domain-models-and-state.md)

- [x] Navigation domain models represent voice, intent, destination, pose, and snapshot data.
- [x] Distance, bearing, accuracy, and coordinate fields have explicit units and validation.
- [x] `VoiceState` transitions are centralized and tested.
- [x] Network DTOs are separated from domain models through mapping boundaries.
- [x] UI state does not reference network DTOs directly.
- [x] `MapState` represents map failures independently from navigation state.
- [x] `NavigationUiState` is exposed as a read-only `StateFlow`.
- [x] Long-running work is owned by `viewModelScope` and cancellable with the ViewModel.
