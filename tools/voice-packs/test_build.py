#!/usr/bin/env python3
"""python3 tools/voice-packs/test_build.py"""
import unittest

import build


class Sound(unittest.TestCase):
    def test_a_spelling_equals_its_moras(self):
        for kana, moras in [("わたし は がくせい です。", "ワタシワガクセエデス"), ("とうきょう へ いきます", "トオキョオエイキマス"),
                            ("コーヒー を のみます", "コオヒイオノミマス"), ("おおきい つづき", "オオキイツズキ")]:
            self.assertEqual(build.sound(kana), build.sound(moras), kana)

    def test_a_misreading_differs(self):
        for kana, moras in [("じゅっぷん です", "ジュウブンデス"), ("いちば の いてん", "シジョオノイテン"), ("ちず を かきました", "チズオエガキマシタ")]:
            self.assertNotEqual(build.sound(kana), build.sound(moras), kana)

    def test_clip_name_matches_the_app(self):
        """The same name is asserted in VoicePackTest.kt."""
        self.assertEqual(build.clip_name("おはよう。"), "cabb4cb5593d3031b36d851bf04c8256.opus")


if __name__ == "__main__":
    unittest.main()
