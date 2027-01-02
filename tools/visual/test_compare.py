import io
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path

from PIL import Image

from compare import compare


class CompareTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.enterContext(redirect_stdout(io.StringIO()))
        self.expected, self.actual, self.report = [
            Path(temp.name) / name for name in ("expected", "actual", "report")
        ]
        self.expected.mkdir()
        self.actual.mkdir()

    def write_image(self, directory, name="gallery.png", size=(2, 2)):
        with Image.new("RGBA", size, (99, 34, 122, 0)) as image:
            image.save(directory / name)

    def test_both_empty_fails(self):
        self.assertEqual(compare(self.expected, self.actual, self.report), 1)

    def test_same_pixels_in_different_encodings_pass(self):
        self.write_image(self.expected)
        with Image.open(self.expected / "gallery.png") as image:
            image.save(self.actual / "gallery.png", compress_level=0)
        self.assertEqual(compare(self.expected, self.actual, self.report), 0)
        self.assertFalse((self.report / "diff").exists())

    def test_alpha_difference_writes_three_images(self):
        self.write_image(self.expected)
        with Image.open(self.expected / "gallery.png") as image:
            image.putpixel((0, 0), (99, 34, 122, 128))
            image.save(self.actual / "gallery.png")
        self.assertEqual(compare(self.expected, self.actual, self.report), 1)
        for name in ("expected", "actual", "diff"):
            self.assertTrue((self.report / name / "gallery.png").is_file())
        self.assertIn("1 differing pixels", (self.report / "comparison.txt").read_text())

    def test_missing_and_extra_captures_fail(self):
        self.write_image(self.expected, "missing.png")
        self.write_image(self.actual, "extra.png")
        self.assertEqual(compare(self.expected, self.actual, self.report), 1)
        diff_files = {path.name for path in (self.report / "diff").glob("*.png")}
        self.assertEqual(diff_files, {"missing.png", "extra.png"})

    def test_resized_captures_fail_even_if_transparent(self):
        self.write_image(self.expected)
        self.write_image(self.actual, size=(3, 2))
        self.assertEqual(compare(self.expected, self.actual, self.report), 1)
        self.assertIn("2 differing pixels", (self.report / "comparison.txt").read_text())


if __name__ == "__main__":
    unittest.main()
