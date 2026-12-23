import unittest

from boundary import compact, evaluate, repeated
from punctuation import ASSETS, load


class BoundaryScoringTest(unittest.TestCase):
    def test_repeat_is_a_signal_not_an_error_label(self):
        event = {"joined": "我说你你好", "confirmed": 3}
        self.assertTrue(repeated(event))
        self.assertEqual(compact(event), "我说你|你好")
        for s in ("识别识别率", "A11", "字，，", "测试"):
            self.assertFalse(repeated({"joined": s, "confirmed": 2}))

    def test_reject_mixed_offsets_and_modified_numbers(self):
        source, trial = [], []
        for spec in load(ASSETS / "punctuation.json"):
            common = dict(case=spec["id"], leadMs=0, text="ASR 3.7秒")
            event = dict(joined=common["text"], confirmed=8, final=True)
            source.append(dict(**common, window="3700", events=[event]))
            trial.append(dict(**common, changes=[], baselineNanos=[900], nanos=[1000]))
        self.assertEqual(evaluate(source, trial)["ticks"], len(source))
        trial[0]["leadMs"] = 340
        with self.assertRaisesRegex(ValueError, "shift"):
            evaluate(source, trial)
        trial[0].update(leadMs=0, text="ASR 3.8秒", changes=[dict(index=0, joined="ASR 3.8秒")])
        with self.assertRaisesRegex(ValueError, "number"):
            evaluate(source, trial)
