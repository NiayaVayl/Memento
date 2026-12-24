"""Score the same recorded passages at aligned glyph boundaries (stdlib only)."""
import argparse
from collections import Counter
import json
from pathlib import Path
from statistics import median
import unicodedata

ASSETS = Path(__file__).resolve().parents[1] / "app/src/androidTest/assets"
END = set("。！？")
MARKS = set("，。！？；：、")
FOLD = str.maketrans(",.!?;:", "，。！？；：")


def load(path):
    return json.loads(path.read_text(encoding="utf8"))


def split(text):
    """Return normalized lexical characters and punctuation at gaps after them."""
    text = unicodedata.normalize("NFKC", text).lower()
    body, marks = [], {}
    for i, ch in enumerate(text):
        if ch.isalnum():
            body.append(ch)
        elif ch.translate(FOLD) in MARKS and body:
            # Decimal, numeric grouping, time, version, internal acronym stop.
            if i and i + 1 < len(text):
                a, b = text[i - 1], text[i + 1]
                if ch in ".,:" and a.isdigit() and b.isdigit():
                    continue
                if ch == "." and a.isascii() and a.isalpha() and b.isascii() and b.isalpha():
                    continue
            marks[len(body)] = ch.translate(FOLD)
    return "".join(body), marks


def align(a, b):
    """Levenshtein path from reference a to hypothesis b. Prefer diagonal on ties."""
    d = [list(range(len(b) + 1))]
    for i, x in enumerate(a, 1):
        row = [i]
        for j, y in enumerate(b, 1):
            row.append(min(d[-1][j-1] + (x != y), row[-1]+1, d[-1][j]+1))
        d.append(row)
    i, j = len(a), len(b)
    mapping, edits = {}, Counter()
    while i or j:
        if i and j and d[i][j] == d[i-1][j-1] + (a[i-1] != b[j-1]):
            mapping[j] = i
            if a[i-1] != b[j-1]:
                edits["sub"] += 1
            i, j = i-1, j-1
        elif i and d[i][j] == d[i-1][j] + 1:
            edits["del"] += 1
            i -= 1
        else:
            edits["ins"] += 1
            j -= 1
    return mapping, edits


def score(ref, hyp, joins):
    a, gold = split(ref)
    b, guess = split(hyp)
    mapping, _ = align(a, b)
    zh_a, zh_b = ("".join(c for c in s if "\u3400" <= c <= "\u9fff") for s in (a, b))
    _, counts = align(zh_a, zh_b)
    counts["han"] = len(zh_a)
    for metric in ("punct", "boundary", "internal", "insidePunct", "comma"):
        def events(marks, alignments):
            result = set()
            for j, mark in marks.items():
                i = alignments.get(j, -j)  # inserted character: no matching reference gap
                if metric in ("boundary", "internal") and mark not in END:
                    continue
                if metric in ("internal", "insidePunct") and i in joins:
                    continue
                if metric == "comma" and mark != "，":
                    continue
                result.add((i, mark if metric in ("punct", "insidePunct") else "*"))
            return result
        truth = events(gold, {i: i for i in gold})
        pred = events(guess, mapping)
        counts[metric+"TP"] = len(truth & pred)
        counts[metric+"Pred"] = len(pred)
        counts[metric+"Ref"] = len(truth)
    return counts


def summarize(counts):
    result = {}
    for key in ("punct", "boundary", "internal", "insidePunct", "comma"):
        denom = counts[key+"Pred"] + counts[key+"Ref"]
        result[key+"F1"] = round(200 * counts[key+"TP"] / denom, 2) if denom else None
    result["cer"] = round(100 * sum(counts[k] for k in ("del", "ins", "sub")) / counts["han"], 2)
    return {**result, **counts}


def references():
    refs = {row["id"]: row["reference"] for row in load(ASSETS / "phase8/manifest.json")}
    for spec in load(ASSETS / "punctuation.json"):
        if spec["id"] == "spoken":  # SEAME has no reference punctuation
            continue
        text, joins = "", set()
        for clip in spec["clips"]:
            text += refs[clip]
            joins.add(len(split(text)[0]))
        yield spec["id"], (text, joins)


def quality(rows):
    by_id = {row["case"]: row for row in rows}
    expected = [row["id"] for row in load(ASSETS / "punctuation.json")]
    if [row["case"] for row in rows] != expected:
        raise ValueError("Incomplete, duplicate or out-of-order sessions")
    total, details = Counter(), {}
    for key, (ref, joins) in references():
        counts = score(ref, by_id[key]["text"], joins)
        details[key] = summarize(counts)
        total.update(counts)
    return dict(micro=summarize(total), cases=details)


def performance(rows):
    paced = next(r for r in rows if r["case"] == "paced")
    return dict(
        firstMs=paced["firstMs"], pacedEndToSaveMs=paced["endToSaveMs"],
        saveMedianMs=median(r["saveMs"] for r in rows),
        saveMaxMs=max(r["saveMs"] for r in rows),
        peakRssKb=max(r["peakRssKb"] for r in rows),
        maxPssKb=max(r["pssKb"] for r in rows),
        maxRetained=max(r["retained"] for r in rows),
        seconds=sum(r["samples"] for r in rows) / 16000,
        rtf=round(sum(r["workMs"] for r in rows)*16 / sum(r["samples"] for r in rows), 4),
    )


def protected_parts(text):
    """Lossless, punctuation-only view. Never normalize case, numbers or whitespace."""
    body, gaps = [], {}
    for i, ch in enumerate(text):
        if (ch in MARKS and 0 < i < len(text)-1 and
                all("一" <= c <= "鿿" for c in (text[i-1], text[i+1]))):
            gaps[len(body)] = ch
        else:
            body.append(ch)
    return "".join(body), gaps


def transfer(snapshot, hint, current):
    """Offline punctuation transfer probe, never a database write. No reference text is an input."""
    if snapshot != current or max(len(snapshot), len(hint)) > 512:
        return current
    a, original = protected_parts(snapshot)
    b, suggested = protected_parts(hint)
    if not a or not b:
        return current
    forward, errors = align(a, b)
    if sum(errors.values()) > 0.2 * min(len(a), len(b)):
        return current
    reverse, _ = align(a[::-1], b[::-1])
    # Both directional paths must agree on the complete four-character anchor.
    # A repeated anchor or an unmatched character on either side makes the gap unsafe.
    numerals = set("零〇一二三四五六七八九十百千万亿两点")
    out = original.copy()
    for j in range(2, len(b)-1):
        i = forward.get(j)
        if i is None or not 2 <= i <= len(a)-2:
            continue
        if a[i-1] in numerals and a[i] in numerals:
            continue
        anchor = b[j-2:j+2]
        if not all("一" <= c <= "鿿" for c in anchor):
            continue
        if a[i-2:i+2] != anchor or any(s.find(anchor) != s.rfind(anchor) for s in (a, b)):
            continue
        if not all(forward.get(j+k) == i+k and
                   reverse.get(len(b)-j-k+1) == len(a)-i-k+1 for k in (-1, 0, 1, 2)):
            continue
        if j in suggested:
            out[i] = suggested[j]
        else:
            out.pop(i, None)
    candidate = "".join(ch + out.get(i, "") for i, ch in enumerate(a, 1))
    return candidate if protected_parts(candidate)[0] == a else current


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("folder", type=Path)
    p.add_argument("--quality-only", action="store_true", help="Ignore unreliable timings")
    args = p.parse_args()
    summary = {}
    lengths = None
    baseline = None
    for mode in ("3700", "7500", "15000", "natural"):
        path = args.folder / (mode+".jsonl")
        if not path.exists():
            continue
        rows = [json.loads(line) for line in path.read_text(encoding="utf-8-sig").splitlines()]
        sizes = [r["samples"] for r in rows]
        if lengths is not None and lengths != sizes:
            raise ValueError("Mismatched sample counts")
        lengths = sizes
        for r in rows:
            last = r["events"][-1]
            if r["window"] != mode or not last["final"] or last["joined"] != r["text"]:
                raise ValueError(f"Incomplete or mismatched replay in {path}")
            if r["retained"] > (15000 if mode == "natural" else int(mode) + 1000) * 16:
                raise ValueError("PCM retention exceeded the configured bound")
        if mode == "3700":
            baseline = rows
        result = quality(rows)
        if not args.quality_only:
            result.update(performance(rows))
        print(mode, {k: v for k, v in result.items() if k != "cases"})
        summary[mode] = result
        if mode != "3700" and baseline:
            corrected = []
            for short, long in zip(baseline, rows, strict=True):
                text = transfer(short["text"], long["text"], short["text"])
                assert protected_parts(text)[0] == protected_parts(short["text"])[0]
                corrected.append({"case": short["case"], "text": text})
            # Offline text replay does not measure a combined runtime.
            trial = quality(corrected)
            summary["probe_"+mode] = dict(**trial, corrected=corrected)
            print("probe_"+mode, trial["micro"])
    if not summary:
        p.error("No replay results")
    (args.folder / "summary.json").write_text(json.dumps(summary, indent=2, ensure_ascii=False)+"\n", encoding="utf8")


if __name__ == "__main__":
    main()
