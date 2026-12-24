"""Compare Android boundary replays without treating intentional repeats as errors."""
import argparse
import json
import re
from pathlib import Path
from statistics import median

from punctuation import quality


def read(path):
    return [json.loads(line) for line in path.read_text(encoding="utf-8-sig").splitlines()]


def seam(event):
    n = event["confirmed"]
    s = event["joined"]
    return s[:n], s[n:]


def repeated(event):
    left, right = seam(event)
    return bool(left and right and "一" <= right[0] <= "鿿" and left[-1] == right[0])


def compact(event):
    left, right = seam(event)
    return left[-7:] + "|" + right[:9]


def evaluate(source, trial):
    if not source or len(source) != len(trial):
        raise ValueError("Incomplete replay")
    result = {}
    for label, data in (("baseline", source), ("trial", trial)):
        scores = quality(data)["micro"]
        result[label] = {key: scores.get(key, 0) for key in
                         ("han", "sub", "del", "ins", "cer", "punctF1", "boundaryF1")}
        result[label]["sameHan"] = 0
    lead = source[0]["leadMs"]
    baseline_times, timing, observations, finals = [], [], [], {}
    for control, candidate in zip(source, trial, strict=True):
        case = control["case"]
        if (control["window"] != "3700" or candidate["case"] != case or
                control["leadMs"] != lead or candidate["leadMs"] != lead):
            raise ValueError("Different case, shift or configuration")
        events = control["events"]
        edits = {c["index"]: c for c in candidate["changes"]}
        if len(candidate["nanos"]) != sum(not e.get("preview") for e in events):
            raise ValueError("Missing timing")
        if len(edits) != len(candidate["changes"]) or not events:
            raise ValueError("Duplicate event index or empty replay")
        if len(candidate["baselineNanos"]) != len(candidate["nanos"]):
            raise ValueError("Missing control timing")
        baseline_times.extend(candidate["baselineNanos"])
        timing.extend(candidate["nanos"])
        for i, old in enumerate(events):
            new = edits.pop(i, old)
            if old["final"] or old.get("preview"):
                continue
            result["baseline"]["sameHan"] += int(repeated(old))
            result["trial"]["sameHan"] += int(repeated(new))
            if repeated(old) or repeated(new) or seam(old)[1] != seam(new)[1]:
                observations.append(dict(case=case, atMs=old["at"] / 16,
                                         before=compact(old), after=compact(new), raw=old.get("raw")))
        if edits or not events[-1]["final"] or new["joined"] != candidate["text"]:
            raise ValueError("Incomplete final or invalid event index")
        before, after = control["text"], candidate["text"]
        if re.findall(r"[A-Za-z0-9]+", before) != re.findall(r"[A-Za-z0-9]+", after):
            raise ValueError(f"Latin or number changed in {case}")
        if before != after or case == "spoken":
            finals[case] = dict(before=before, after=after)
    for name, values in (("baseline", baseline_times), ("trial", timing)):
        values.sort()
        result[name].update(medianUs=round(median(values)/1000, 1),
                            p95Us=round(values[(len(values)*95-1)//100]/1000, 1))
    result.update(leadMs=lead, ticks=len(timing),
                  finals=finals, observations=observations)
    return result


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("trial", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    report = evaluate(read(args.source), read(args.trial))
    args.output.write_text(json.dumps(report, ensure_ascii=False, indent=2)+"\n", encoding="utf8")
    print({k: v for k, v in report.items() if k not in ("observations", "finals")})
