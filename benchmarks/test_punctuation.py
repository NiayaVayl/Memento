import unittest

from punctuation import align, protected_parts, score, transfer


class PunctuationTest(unittest.TestCase):
    def test_repeated_word_is_not_an_overlap(self):
        old = "如果等一句话说完，再识别识别率高，但延迟大"
        new = "如果等一句话说完再识别，识别率高，但延迟大"
        self.assertEqual(transfer(old, new, old), new)
        self.assertEqual(transfer(old, new, old + "。"), old + "。")

    def test_ambiguous_anchors_and_foreign_text(self):
        old = "这些文字反复出现这些文字反复出现"
        self.assertEqual(transfer(old, old.replace("文字", "文字，"), old), old)
        self.assertEqual(transfer(old, "内容完全不同。", old), old)

    def test_numbers_acronyms_and_edited_body_are_immutable(self):
        old = "版本V1.2在ASR上，延迟为3.75秒。原文原文保留。"
        hint = "版本V1.3在asr上，延迟为37.5秒。原文，保留。"
        self.assertEqual(protected_parts(transfer(old, hint, old))[0], protected_parts(old)[0])
        self.assertEqual(transfer(old, hint, "手写标题和正文"), "手写标题和正文")

    def test_chinese_number_and_oversized_passage(self):
        old = "时间是二零二四年年底"
        self.assertEqual(transfer(old, "时间是二零，二四年年底", old), old)
        long = old + "字" * 512
        self.assertEqual(transfer(long, long.replace("时间", "时间，"), long), long)

    def test_match_is_not_enough_if_hint_also_changes_words(self):
        old = "今晚我们回家吃饭晚上早点睡觉"
        hint = "今晚我们回家吃饭，晚上早点睡吧"
        self.assertEqual(transfer(old, hint, old), "今晚我们回家吃饭，晚上早点睡觉")

    def test_alignment_and_boundary_scoring(self):
        self.assertEqual(align("识别识别率", "识别率")[1]["del"], 2)
        c = score("甲，乙。丙！", "甲乙。丙？", {3})
        self.assertEqual((c["punctTP"], c["boundaryTP"], c["internalTP"]), (1, 2, 1))
        self.assertEqual((c["insidePunctTP"], c["insidePunctRef"]), (1, 2))
        self.assertEqual(score("3.75秒，ASR。", "3.75秒，ASR。", set())["punctRef"], 2)
