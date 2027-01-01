from io import BytesIO
import unittest

from build_pitch import extract, mora_count, page_patterns


class BuildPitchTest(unittest.TestCase):
    def test_document_matches_spelling_and_reading_in_japanese_section(self):
        dump = BytesIO("""<mediawiki xmlns="urn:mediawiki">
          <page><title>今日</title><ns>0</ns><revision><text>
=={{ja}}==
{{ja-pron|きょう|acc=1|acc_ref=NHK}}
{{ja-pron|こんにち|acc=2|acc_ref=DJR}}
=={{zh}}==
{{ja-pron|こんにち|acc=3|acc_ref=DJR}}
          </text></revision></page>
          <page><title>きょう</title><ns>0</ns><revision><text>
=={{ja}}==
{{ja-pron|acc=0|acc_ref=NHK}}
          </text></revision></page>
        </mediawiki>""".encode())
        pairs = {("今日", "きょう"), ("今日", "こんにち"), ("今日", "けふ"), ("きょう", "きょう")}
        self.assertEqual(extract(dump, pairs), {
            ("今日", "きょう"): (1,), ("今日", "こんにち"): (2,), ("きょう", "きょう"): (0,),
        })

    def test_mora_for_small_kana_sokuon_and_long_vowels(self):
        self.assertEqual(mora_count("とっきゅう"), 4)
        self.assertEqual(mora_count("ちょこれーと"), 5)
        section = "==日本語==\n{{ja-pron|ショウ.ジョウ|acc=o|acc_ref=NHK}}"
        self.assertEqual(page_patterns("症状", section), {"しょうじょう": [4]})

    def test_citations_apply_to_individual_variants_and_readings(self):
        section = """=={{ja}}==
{{ja-pron|デンシャ|accent=1|accent_ref=NHK|acc2=0|acc2_ref=DJR}}
{{ja-pron|でんじゃ|でんさ|acc=1|acc_ref=NHK|acc2=2|acc2_ref=DJR}}
"""
        self.assertEqual(page_patterns("電車", section), {"でんしゃ": [0, 1], "でんじゃ": [1], "でんさ": [2]})

    def test_conflicts_sense_qualifiers_and_missing_data_are_omitted(self):
        for calls in (
            "{{ja-pron|acc=1|acc_ref=NHK}}\n{{ja-pron|acc=0|acc_ref=DJR}}",
            "{{ja-pron|acc=1|acc_ref=NHK|acc_note=first sense}}",
            "{{ja-pron|acc=1|acc_ref=NHK|acc_loc=Kyoto}}",
            "{{ja-pron|acc=1|acc_ref=NHK|acc2=0}}",
            "{{ja-pron|acc=1|acc_ref=NHK|acc3=0|acc3_ref=NHK}}",
            "{{ja-pron|acc=1}}",
            "{{ja-pron|acc=1|acc_ref=unknown}}",
            "{{ja-pron|acc=5|acc_ref=NHK}}",
            "{{ja-pron}}",
            "<!--{{ja-pron|acc=1|acc_ref=NHK}}-->",
        ):
            with self.subTest(calls=calls):
                self.assertEqual(page_patterns("かき", "=={{ja}}==\n" + calls), {})


if __name__ == "__main__":
    unittest.main()
