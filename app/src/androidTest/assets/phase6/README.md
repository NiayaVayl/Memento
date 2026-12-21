# Phase 6 instrumentation fixtures

- `fleurs_en_01.wav`: Google FLEURS `en_us` test split (speaker 1904), 16 kHz mono PCM16, CC-BY-4.0
  (Conneau et al., 2022, arXiv:2205.12446). Used only to exercise the real offline SenseVoice
  pipeline in instrumentation tests; attribution also lives in `benchmarks/audio/SOURCES.md`.
- `cosyvoice_zh.wav` remains under `assets/phase3/` and is referenced by the Phase 6 expectations.
- The test-only WAV input adapter feeds recorded PCM through the production RecordingViewModel ->
  AudioRecorder/chunk callback -> SenseVoice engine -> NoteAutoSaver -> Room path. It is not used
  by the production app, which always records through Android AudioRecord.
