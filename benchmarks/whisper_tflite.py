"""Whisper Tiny/Base TFLite runner for Memento Phase 1 (ASR model validation).

This module is a desktop validation harness, not the Android implementation. It runs the
official LiteRT-community Whisper TFLite models (`encode` / `decode` signatures) with the
same front-end and decoding contract described in the model card and LiteRT ASR sample:

    audio (any rate, mono) -> 16 kHz -> 30 s zero-padded -> 80-bin Whisper log-mel
      -> encode signature -> greedy decoder with causal mask -> BPE detokenization

References (all Apache-2.0 unless noted):
  * Model card: https://huggingface.co/litert-community/whisper-tiny (weight license Apache-2.0,
    upstream model openai/whisper-tiny is MIT)
  * Model card: https://huggingface.co/litert-community/whisper-base
  * LiteRT ASR sample: google-ai-edge/litert-samples/samples/litert/speech_recognition
  * OpenAI Whisper log-mel definition: openai/whisper (MIT)

Dependencies: numpy, scipy, tokenizers, ai-edge-litert (see benchmarks/requirements.txt).
"""

from __future__ import annotations

import math
import time
from dataclasses import dataclass, field
from pathlib import Path

import numpy as np
from scipy.io import wavfile
from scipy.signal import resample_poly
from tokenizers import Tokenizer
from ai_edge_litert.interpreter import Interpreter

SAMPLE_RATE = 16_000
N_FFT = 400
HOP_LENGTH = 160
N_MELS = 80
N_FRAMES = 3000
WINDOW_SAMPLES = SAMPLE_RATE * 30  # Whisper works on 30 s windows.
CONTEXT_TOKENS = 128

EOS_TOKEN = 50257
START_OF_TRANSCRIPT = 50258
TRANSCRIBE_TOKEN = 50359
NO_TIMESTAMPS = 50363
LANGUAGE_TOKENS = {
    "en": 50259,
    "zh": 50260,
    "de": 50261,
    "es": 50262,
    "ru": 50263,
    "ko": 50264,
    "fr": 50265,
    "ja": 50266,
    "pt": 50267,
    "tr": 50268,
    "pl": 50269,
    "ca": 50270,
    "nl": 50271,
    "ar": 50272,
    "sv": 50273,
    "it": 50274,
    "id": 50275,
    "hi": 50276,
    "fi": 50277,
    "vi": 50278,
}
LANGUAGE_BY_TOKEN = {v: k for k, v in LANGUAGE_TOKENS.items()}


# --------------------------------------------------------------------------------------
# Audio + Whisper log-mel front-end
# --------------------------------------------------------------------------------------


def load_audio_16k(path: str | Path) -> tuple[np.ndarray, int]:
    """Load a WAV file as mono float32 at 16 kHz. Returns (samples, original_sr)."""
    original_sr, data = wavfile.read(str(path))
    x = np.asarray(data)
    if x.ndim > 1:
        x = x.mean(axis=1)
    if np.issubdtype(x.dtype, np.integer):
        info = np.iinfo(x.dtype)
        x = x.astype(np.float32) / float(max(abs(info.min), info.max))
    else:
        x = x.astype(np.float32)
    if original_sr != SAMPLE_RATE:
        g = math.gcd(int(original_sr), SAMPLE_RATE)
        x = resample_poly(x, SAMPLE_RATE // g, int(original_sr) // g).astype(np.float32)
    return np.ascontiguousarray(x, dtype=np.float32), int(original_sr)


def _hz_to_mel_slaney(frequencies: np.ndarray) -> np.ndarray:
    f_min = 0.0
    f_sp = 200.0 / 3.0
    min_log_hz = 1000.0
    min_log_mel = (min_log_hz - f_min) / f_sp
    logstep = np.log(6.4) / 27.0
    freqs = np.asarray(frequencies, dtype=np.float64)
    mels = (freqs - f_min) / f_sp
    log_t = freqs >= min_log_hz
    mels[log_t] = min_log_mel + np.log(freqs[log_t] / min_log_hz) / logstep
    return mels


def _mel_to_hz_slaney(mels: np.ndarray) -> np.ndarray:
    f_min = 0.0
    f_sp = 200.0 / 3.0
    min_log_hz = 1000.0
    min_log_mel = (min_log_hz - f_min) / f_sp
    logstep = np.log(6.4) / 27.0
    mels = np.asarray(mels, dtype=np.float64)
    freqs = f_min + f_sp * mels
    log_t = mels >= min_log_mel
    freqs[log_t] = min_log_hz * np.exp(logstep * (mels[log_t] - min_log_mel))
    return freqs


def whisper_mel_filters(sr: int = SAMPLE_RATE, n_fft: int = N_FFT, n_mels: int = N_MELS) -> np.ndarray:
    """Slaney-normalised mel filter bank matching librosa/Whisper defaults (0–8 kHz)."""
    n_freqs = 1 + n_fft // 2
    fft_freqs = np.linspace(0.0, sr / 2.0, n_freqs, dtype=np.float64)
    mel_pts = _mel_to_hz_slaney(
        np.linspace(_hz_to_mel_slaney(np.array([0.0]))[0], _hz_to_mel_slaney(np.array([sr / 2.0]))[0], n_mels + 2)
    )
    fdiff = np.diff(mel_pts)
    ramps = np.subtract.outer(mel_pts, fft_freqs)
    weights = np.zeros((n_mels, n_freqs), dtype=np.float64)
    for i in range(n_mels):
        lower = -ramps[i] / fdiff[i]
        upper = ramps[i + 2] / fdiff[i + 1]
        weights[i] = np.maximum(0.0, np.minimum(lower, upper))
    enorm = 2.0 / (mel_pts[2 : n_mels + 2] - mel_pts[:n_mels])
    weights *= enorm[:, None]
    return weights.astype(np.float32)


_MEL_FILTERS = whisper_mel_filters()
_HANN_WINDOW = (0.5 - 0.5 * np.cos(2.0 * np.pi * np.arange(N_FFT, dtype=np.float64) / N_FFT)).astype(np.float32)


def pad_or_trim(audio: np.ndarray, length: int = WINDOW_SAMPLES) -> np.ndarray:
    if audio.size >= length:
        return audio[:length]
    return np.pad(audio, (0, length - audio.size))


def log_mel_spectrogram(audio_16k: np.ndarray) -> np.ndarray:
    """Return the Whisper 80 x 3000 log-mel spectrogram (float32) for up to 30 s audio."""
    audio = pad_or_trim(np.asarray(audio_16k, dtype=np.float32))
    # Whisper/STFT: center=True with reflect padding, drop the final frame.
    padded = np.pad(audio, (N_FFT // 2, N_FFT // 2), mode="reflect")
    frames = np.lib.stride_tricks.sliding_window_view(padded, N_FFT)[::HOP_LENGTH]
    frames = frames[:N_FRAMES]
    spectrum = np.fft.rfft(frames * _HANN_WINDOW, axis=1)
    power = (spectrum.real.astype(np.float32) ** 2 + spectrum.imag.astype(np.float32) ** 2).T  # (201, 3000)
    mel = _MEL_FILTERS @ power
    log_spec = np.log10(np.maximum(mel, 1e-10))
    log_spec = np.maximum(log_spec, log_spec.max() - 8.0)
    log_spec = (log_spec + 4.0) / 4.0
    return log_spec.astype(np.float32)


# --------------------------------------------------------------------------------------
# TFLite model
# --------------------------------------------------------------------------------------


@dataclass
class TranscriptionResult:
    text: str
    tokens: list[int]
    language_detected: str | None
    language_requested: str
    audio_duration_s: float
    encode_ms: float
    decode_ms: float
    total_ms: float
    decode_calls: int
    generated_tokens: int
    first_text_latency_ms: float | None
    extra: dict = field(default_factory=dict)

    def to_dict(self) -> dict:
        return {
            "text": self.text,
            "tokens": self.tokens,
            "language_detected": self.language_detected,
            "language_requested": self.language_requested,
            "audio_duration_s": round(self.audio_duration_s, 3),
            "encode_ms": round(self.encode_ms, 2),
            "decode_ms": round(self.decode_ms, 2),
            "total_ms": round(self.total_ms, 2),
            "decode_calls": self.decode_calls,
            "generated_tokens": self.generated_tokens,
            "first_text_latency_ms": None if self.first_text_latency_ms is None else round(self.first_text_latency_ms, 2),
            **self.extra,
        }


class WhisperTflite:
    def __init__(self, model_path: str | Path, tokenizer_path: str | Path, num_threads: int = 4):
        t0 = time.perf_counter()
        self.model_path = str(model_path)
        self.interpreter = Interpreter(model_path=str(model_path), num_threads=num_threads)
        self.interpreter.allocate_tensors()
        self._encode = self.interpreter.get_signature_runner("encode")
        self._decode = self.interpreter.get_signature_runner("decode")
        self.tokenizer = Tokenizer.from_file(str(tokenizer_path))
        self.load_ms = (time.perf_counter() - t0) * 1000.0
        self.num_threads = num_threads
        # Causal attention mask: 0 for allowed positions, large negative for future tokens.
        neg = np.float32(-0.7 * np.finfo(np.float32).max)
        mask = np.zeros((1, 1, CONTEXT_TOKENS, CONTEXT_TOKENS), dtype=np.float32)
        for row in range(CONTEXT_TOKENS):
            mask[0, 0, row, row + 1 :] = neg
        self._causal_mask = mask

    def encode(self, mel: np.ndarray) -> tuple[np.ndarray, float]:
        t0 = time.perf_counter()
        out = self._encode(args_0=mel[None, :, :].astype(np.float32))
        encoder_hidden = out["output_0"]
        return encoder_hidden, (time.perf_counter() - t0) * 1000.0

    def decode_greedy(
        self,
        encoder_hidden: np.ndarray,
        prefix: list[int],
        max_new_tokens: int = CONTEXT_TOKENS,
    ) -> tuple[list[int], list[int], float, float | None, int]:
        """Greedy decode. Returns (generated_ids, all_ids, decode_ms, first_text_ms, calls)."""
        tokens = np.zeros((1, CONTEXT_TOKENS), dtype=np.int32)
        tokens[0, : len(prefix)] = prefix
        generated: list[int] = []
        decode_ms = 0.0
        first_text_ms: float | None = None
        calls = 0
        remaining = max_new_tokens - max(0, len(prefix) - 1)
        for position in range(len(prefix) - 1, CONTEXT_TOKENS - 1):
            if remaining <= 0:
                break
            t0 = time.perf_counter()
            out = self._decode(args_0=encoder_hidden, args_1=tokens, args_2=self._causal_mask)
            decode_ms += (time.perf_counter() - t0) * 1000.0
            calls += 1
            logits = out["output_0"][0, position]
            next_id = int(np.argmax(logits))
            if next_id == EOS_TOKEN:
                break
            generated.append(next_id)
            tokens[0, position + 1] = next_id
            if first_text_ms is None and next_id < EOS_TOKEN:
                first_text_ms = decode_ms
            remaining -= 1
        return generated, list(prefix) + generated, decode_ms, first_text_ms, calls

    def transcribe(
        self,
        audio_16k: np.ndarray,
        language: str = "auto",
        max_new_tokens: int = CONTEXT_TOKENS,
        mel: np.ndarray | None = None,
    ) -> TranscriptionResult:
        if language not in ("auto", *LANGUAGE_TOKENS.keys()):
            raise ValueError(f"Unsupported language: {language}")
        duration_s = float(audio_16k.size) / SAMPLE_RATE
        t_total = time.perf_counter()
        if mel is None:
            mel = log_mel_spectrogram(audio_16k)
        encoder_hidden, encode_ms = self.encode(mel)
        if language == "auto":
            prefix = [START_OF_TRANSCRIPT]
            forced_language = None
        else:
            prefix = [START_OF_TRANSCRIPT, LANGUAGE_TOKENS[language], TRANSCRIBE_TOKEN, NO_TIMESTAMPS]
            forced_language = language
        generated, all_ids, decode_ms, first_text_decode_ms, calls = self.decode_greedy(
            encoder_hidden, prefix, max_new_tokens
        )
        total_ms = (time.perf_counter() - t_total) * 1000.0
        # Auto mode: the first generated token is normally a language token. Forced mode:
        # the requested language is used directly.
        if language == "auto":
            detected = None
            if generated and generated[0] in LANGUAGE_BY_TOKEN:
                detected = LANGUAGE_BY_TOKEN[generated[0]]
        else:
            detected = forced_language
        text = self.detokenize(generated)
        first_text_ms = None
        if first_text_decode_ms is not None:
            first_text_ms = encode_ms + first_text_decode_ms
        return TranscriptionResult(
            text=text,
            tokens=generated,
            language_detected=detected,
            language_requested=language,
            audio_duration_s=duration_s,
            encode_ms=encode_ms,
            decode_ms=decode_ms,
            total_ms=total_ms,
            decode_calls=calls,
            generated_tokens=len(generated),
            first_text_latency_ms=first_text_ms,
        )

    def detokenize(self, token_ids: list[int]) -> str:
        # Whisper special/control tokens are >= 50257; keep only text tokens.
        text_ids = [t for t in token_ids if t < EOS_TOKEN]
        if not text_ids:
            return ""
        return self.tokenizer.decode(text_ids, skip_special_tokens=True).strip()


def transcribe_file(
    model: WhisperTflite,
    path: str | Path,
    language: str = "auto",
    max_new_tokens: int = CONTEXT_TOKENS,
) -> TranscriptionResult:
    audio, _ = load_audio_16k(path)
    if audio.size > WINDOW_SAMPLES:
        audio = audio[:WINDOW_SAMPLES]
    return model.transcribe(audio, language=language, max_new_tokens=max_new_tokens)
