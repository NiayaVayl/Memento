# Memento · ASR 模型集成说明

> 状态：**Phase 1 已完成，项目负责人已于 2026-12-15 确认采用方案 A（SenseVoice-Small Q8 LiteRT，分桶 CTC + 滑窗）；Phase 2 音频采集已启动，生产 ASR 集成（Phase 3）尚未开始**。正式 App 目前不包含任何 ASR 运行时或模型；Phase 1 的 LiteRT 2.1.6 仅作为 `androidTest` 依赖用于兼容性验证，模型文件在 `.tools/models/` 中，不随 App 分发。

## Phase 1 已确认的模型契约（方案 A；待 Phase 3 写入正式集成）

- **推荐首选 SenseVoice-Small Q8**（来源/哈希/许可：`phase1/models/README.md`）：
  - 签名 `sv_63 / sv_125 / sv_250 / sv_500`（最多约 3.8 / 7.5 / 15 / 30 s），输入 `args_0 f32 [1,T,560]`（LFR(7,6)+CMVN 的 kaldi fbank）、`args_1 i32 [1]` 实际帧数、`args_2 i32 [1]` 语言（auto 0 / zh 3 / en 4 / yue 7 / ja 11 / ko 12）、`args_3 i32 [1]` 文本正则（withitn 14 / woitn 15）；输出 `[1,T_bucket+4,25055]` CTC logits，前 4 行为 prompt，blank=0。
  - 预处理：16 kHz 单声道 PCM16 → float ×32768 → kaldi fbank（25/10 ms、Hamming、80 bins、dither 0、snip_edges、预加重 0.97、去直流）→ LFR(7,6) → `cmvn.json` shift/scale；完整实现见 `phase1/sensevoice_tflite.py`。
  - 解码：有效行 = `args_1 + 4`；逐行 argmax → 连续重复合并 → 去 blank 0 → `tokens.txt` 还原 + ITN/富文本后处理。
  - 流式：模型非原生流式；需客户端 1 s 步进、尾部 ≤3.7 s 窗口、滑窗合并与跨窗去重；逐窗自动语言检测可用于顺序中英切换，单窗句内混说仍受限（见 MODEL_REPORT §5.3–5.4）。
  - Android 兼容性：LiteRT Android 2.1.6 模拟器验证 `sv_63` 加载 4.58 s / 推理 564 ms / token 一致；正式运行时版本与 ARM64 性能待 Phase 3/7 验证。
- **对照 Whisper-Tiny/Base**（41/77 MB）：`encode [1,80,3000] → [1,1500,D]`、`decode [1,1500,D]+tokens[1,128]+mask[1,1,128,128] → logits [1,128,51865]`；30 s 窗口、BPE tokenizer、贪心解码；中文质量不足，仅备选。
- 其他候选（Qwen3-ASR-0.6B、Nemotron-3.5-ASR-Streaming-0.6B）未选定，契约与风险见 [`docs/MODEL_REPORT.md`](MODEL_REPORT.md)。

以下清单在 Phase 3 以**最终确认的模型**补全（不得将候选直接视为已集成）：

本文件在 Phase 1/3 完成后必须包含：

1. 最终模型来源、版本、哈希、许可证与放置位置（`app/src/main/assets/models/` 或等价路径）。
2. 模型文件打包方式与 ABI / 运行时依赖（TensorFlow Lite / LiteRT 版本）。
3. 输入预处理链路：采样率、声道、PCM 格式、分帧、特征提取、归一化、padding 规则。
4. 输入/输出张量契约（名称、shape、dtype、索引）与状态张量管理。
5. 解码策略与词表（中文、英文、空白符/特殊 token）。
6. 流式状态机：chunk 大小、reset 条件、partial / final 规则、防重复拼接策略。
7. 加载、推理、异常处理、释放；连续多段录音的行为。
8. 实测性能数据（加载耗时、每帧推理耗时、RTF、内存）与设备信息。
9. 模型不可用时的降级/错误提示（仅错误提示，不得伪造识别结果）。

实际内容将在 Phase 1/3 以真实实现与测试结果补全；当前不得将任何候选模型视为已集成。
