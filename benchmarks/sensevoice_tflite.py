"""SenseVoice-Small LiteRT (dynamic-int8, bucketed CTC) runner for Phase 1 validation.

Candidate: https://huggingface.co/Luigi/sensevoice-litert
Upstream: FunAudioLLM/SenseVoiceSmall (https://huggingface.co/FunAudioLLM/SenseVoiceSmall)
Conversion repo license tag: Apache-2.0. Upstream model license: FunASR MODEL_LICENSE
(see docs/MODEL_REPORT.md — needs legal review before shipping).

Contract (from the conversion model card):
  signatures sv_63 / sv_125 / sv_250 / sv_500 (max LFR frames ~3.8 / 7.5 / 15 / 30 s)
  args_0 [1,T,560] f32 LFR(7,6)-stacked CMVN kaldi fbank
  args_1 [1] i32 true LFR length
  args_2 [1] i32 language id: auto 0, zh 3, en 4, yue 7, ja 11, ko 12
  args_3 [1] i32 textnorm id: withitn 14, woitn 15
  output_0 [1,T_bucket+4,25055] f32 CTC logits (4 prompt rows first, blank id 0,
  valid rows = args_1 + 4, one row = 60 ms)

Front end follows FunAudioLLM/SenseVoice utils/frontend.py:
  waveform * 32768 -> kaldi-native-fbank (25/10 ms, Hamming, 80 bins) -> LFR(7,6) -> CMVN.
"""

from __future__ import annotations

import json
import math
import re
import time
from dataclasses import dataclass
from pathlib import Path

import numpy as np
import kaldi_native_fbank as knf
from ai_edge_litert.interpreter import Interpreter

SAMPLE_RATE = 16_000
FRAME_LENGTH_MS = 25.0
FRAME_SHIFT_MS = 10.0
LFR_M = 7
LFR_N = 6
BUCKETS = (63, 125, 250, 500)
LANGUAGE_IDS = {"auto": 0, "zh": 3, "en": 4, "yue": 7, "ja": 11, "ko": 12}
TEXTNORM_IDS = {"withitn": 14, "woitn": 15}
SPECIAL_TAG = re.compile(r"<\|[^|]*\|>")


@dataclass
class SenseVoiceResult:
    text: str
    token_ids: list[int]
    language_requested: str
    language_detected: str | None
    signature: str
    audio_duration_s: float
    feature_ms: float
    inference_ms: float
    total_ms: float
    lfr_frames: int

    def to_dict(self) -> dict:
        return {
            "text": self.text,
            "token_ids": self.token_ids,
            "language_requested": self.language_requested,
            "language_detected": self.language_detected,
            "signature": self.signature,
            "audio_duration_s": round(self.audio_duration_s, 3),
            "feature_ms": round(self.feature_ms, 2),
            "inference_ms": round(self.inference_ms, 2),
            "total_ms": round(self.total_ms, 2),
            "lfr_frames": self.lfr_frames,
        }


def apply_lfr(inputs: np.ndarray, lfr_m: int = LFR_M, lfr_n: int = LFR_N) -> np.ndarray:
    """Official SenseVoice LFR splicing (utils/frontend.py::WavFrontend.apply_lfr)."""
    outputs = []
    frames = inputs.shape[0]
    out_frames = int(math.ceil(frames / lfr_n))
    left_padding = np.tile(inputs[0], ((lfr_m - 1) // 2, 1))
    padded = np.vstack((left_padding, inputs))
    total = frames + (lfr_m - 1) // 2
    for i in range(out_frames):
        if lfr_m <= total - i * lfr_n:
            outputs.append(padded[i * lfr_n : i * lfr_n + lfr_m].reshape(1, -1))
        else:
            num_padding = lfr_m - (total - i * lfr_n)
            frame = padded[i * lfr_n :].reshape(-1)
            for _ in range(num_padding):
                frame = np.hstack((frame, padded[-1]))
            outputs.append(frame)
    return np.vstack(outputs).astype(np.float32)


def kaldi_fbank(audio_16k: np.ndarray, dither: float = 0.0) -> np.ndarray:
    """Kaldi fbank as configured by SenseVoice (Hamming window, 80 bins, 25/10 ms)."""
    waveform = (np.asarray(audio_16k, dtype=np.float32) * (1 << 15))
    opts = knf.FbankOptions()
    opts.frame_opts.samp_freq = float(SAMPLE_RATE)
    opts.frame_opts.dither = float(dither)
    opts.frame_opts.window_type = "hamming"
    opts.frame_opts.frame_shift_ms = FRAME_SHIFT_MS
    opts.frame_opts.frame_length_ms = FRAME_LENGTH_MS
    opts.frame_opts.remove_dc_offset = True
    opts.frame_opts.preemph_coeff = 0.97
    opts.frame_opts.snip_edges = True
    opts.mel_opts.num_bins = 80
    opts.mel_opts.low_freq = 20.0
    opts.mel_opts.high_freq = 0.0
    opts.energy_floor = 0.0
    opts.use_log_fbank = True
    opts.use_power = True
    opts.mel_opts.debug_mel = False

    fbank = knf.OnlineFbank(opts)
    fbank.accept_waveform(float(SAMPLE_RATE), waveform.tolist())
    fbank.input_finished()
    frames = fbank.num_frames_ready
    if frames <= 0:
        return np.zeros((0, 80), dtype=np.float32)
    feats = np.empty((frames, 80), dtype=np.float32)
    for i in range(frames):
        feats[i, :] = fbank.get_frame(i)
    return feats


class SenseVoiceTflite:
    def __init__(
        self,
        model_path: str | Path,
        tokens_path: str | Path,
        cmvn_path: str | Path,
        num_threads: int = 4,
    ):
        self.model_path = str(model_path)
        t0 = time.perf_counter()
        self.interpreter = Interpreter(model_path=str(model_path), num_threads=num_threads)
        self.interpreter.allocate_tensors()
        self.runners = {
            f"sv_{bucket}": self.interpreter.get_signature_runner(f"sv_{bucket}") for bucket in BUCKETS
        }
        self.cmvn_shift, self.cmvn_scale = self._load_cmvn(cmvn_path)
        self.id_to_token = self._load_tokens(tokens_path)
        self.load_ms = (time.perf_counter() - t0) * 1000.0

    @staticmethod
    def _load_cmvn(path: str | Path) -> tuple[np.ndarray, np.ndarray]:
        data = json.loads(Path(path).read_text(encoding="utf-8"))
        shift = np.asarray(data["shift"], dtype=np.float32)
        scale = np.asarray(data["scale"], dtype=np.float32)
        if shift.shape != (560,) or scale.shape != (560,):
            raise ValueError(f"unexpected cmvn shapes: {shift.shape}, {scale.shape}")
        return shift, scale

    @staticmethod
    def _load_tokens(path: str | Path) -> dict[int, str]:
        mapping: dict[int, str] = {}
        for line in Path(path).read_text(encoding="utf-8").splitlines():
            if not line.strip():
                continue
            token, idx = line.rsplit(" ", 1)
            mapping[int(idx)] = token
        return mapping

    def features(self, audio_16k: np.ndarray) -> tuple[np.ndarray, float, np.ndarray]:
        t0 = time.perf_counter()
        fbank = kaldi_fbank(audio_16k)
        if fbank.shape[0] == 0:
            raise ValueError("audio too short for fbank")
        lfr = apply_lfr(fbank, LFR_M, LFR_N)
        lfr = (lfr + self.cmvn_shift[None, :]) * self.cmvn_scale[None, :]
        feature_ms = (time.perf_counter() - t0) * 1000.0
        return lfr.astype(np.float32), feature_ms, fbank

    def transcribe(
        self,
        audio_16k: np.ndarray,
        language: str = "auto",
        textnorm: str = "woitn",
        features: np.ndarray | None = None,
        validate_length: bool = True,
    ) -> SenseVoiceResult:
        if language not in LANGUAGE_IDS:
            raise ValueError(f"unsupported language: {language}")
        if textnorm not in TEXTNORM_IDS:
            raise ValueError(f"unsupported textnorm: {textnorm}")
        if features is None:
            lfr, feature_ms, _ = self.features(audio_16k)
        else:
            lfr = features
            feature_ms = 0.0
        frames = lfr.shape[0]
        bucket = next((b for b in BUCKETS if frames <= b), None)
        if bucket is None:
            raise ValueError(f"audio too long for exported buckets: {frames} LFR frames (>500 ~ 30 s)")
        signature = f"sv_{bucket}"
        args_0 = np.zeros((1, bucket, 560), dtype=np.float32)
        args_0[0, :frames, :] = lfr
        args_1 = np.array([frames], dtype=np.int32)
        args_2 = np.array([LANGUAGE_IDS[language]], dtype=np.int32)
        args_3 = np.array([TEXTNORM_IDS[textnorm]], dtype=np.int32)
        t0 = time.perf_counter()
        out = self.runners[signature](args_0=args_0, args_1=args_1, args_2=args_2, args_3=args_3)
        logits = out["output_0"][0]  # [bucket + 4, 25055]
        valid_rows = min(frames + 4, logits.shape[0])
        ids = np.argmax(logits[:valid_rows], axis=-1).tolist()
        inference_ms = (time.perf_counter() - t0) * 1000.0
        # CTC greedy: collapse consecutive duplicates, then drop blank (id 0).
        collapsed = []
        prev = None
        for token_id in ids:
            if token_id != prev:
                collapsed.append(token_id)
                prev = token_id
        token_ids = [t for t in collapsed if t != 0]
        pieces = [self.id_to_token.get(t, "") for t in token_ids]
        tagged = "".join(pieces)
        detected = None
        for tag, name in (("<|zh|>", "zh"), ("<|en|>", "en"), ("<|yue|>", "yue"),
                          ("<|ja|>", "ja"), ("<|ko|>", "ko"), ("<|zh/en|>", "zh/en"), ("<|en/zh|>", "en/zh")):
            if tag in tagged:
                detected = name
                break
        if detected is None and language != "auto":
            detected = language
        text = self.clean_text(tagged)
        text = self.merge_cjk_spaces(text)
        total_ms = feature_ms + inference_ms
        return SenseVoiceResult(
            text=text,
            token_ids=token_ids,
            language_requested=language,
            language_detected=detected,
            signature=signature,
            audio_duration_s=audio_16k.size / SAMPLE_RATE,
            feature_ms=feature_ms,
            inference_ms=inference_ms,
            total_ms=total_ms,
            lfr_frames=frames,
        )

    @staticmethod
    def clean_text(tagged: str) -> str:
        text = tagged.replace("\u2581", " ")
        text = SPECIAL_TAG.sub("", text)
        text = text.replace("<unk>", "").replace("<s>", "").replace("</s>", "")
        text = re.sub(r"\s+", " ", text).strip()
        return text

    @staticmethod
    def merge_cjk_spaces(text: str) -> str:
        # SenseVoice tokens are prefixed with U+2581; remove the resulting spaces between CJK
        # characters and around CJK punctuation while keeping Latin word boundaries.
        cjk = r"\u3400-\u4dbf\u4e00-\u9fff\uf900-\ufaff"
        text = re.sub(rf"(?<=[{cjk}])\s+(?=[{cjk}])", "", text)
        text = re.sub(rf"\s+(?=[{cjk}，。！？、；：])", "", text)
        text = re.sub(rf"(?<=[{cjk}，。！？、；：])\s+", "", text)
        return text.strip()


def transcribe_file(
    model: SenseVoiceTflite,
    path: str | Path,
    language: str = "auto",
    textnorm: str = "woitn",
    **kwargs,
) -> SenseVoiceResult:
    try:
        from benchmarks.whisper_tflite import load_audio_16k
    except ImportError:  # when run directly from the benchmarks directory
        from whisper_tflite import load_audio_16k

    audio, _ = load_audio_16k(path)
    return model.transcribe(audio, language=language, textnorm=textnorm, **kwargs)
