"""Compare rendered pixels and write review images for failures."""

import argparse
import shutil
from pathlib import Path

from PIL import Image, ImageChops, ImageOps


def pngs(directory):
    return {path.name: path for path in directory.glob("*.png") if path.is_file()}


def rgba(path):
    if path is None:
        return None
    with Image.open(path) as image:
        return image.convert("RGBA")


def difference(expected, actual):
    images = [image for image in (expected, actual) if image is not None]
    size = tuple(max(lengths) for lengths in zip(*(image.size for image in images)))

    def padded(image):
        pixels = Image.new("RGBA", size)
        bounds = Image.new("L", size)
        if image is not None:
            pixels.paste(image)
            bounds.paste(255, (0, 0, *image.size))
        return pixels, bounds

    before, before_bounds = padded(expected)
    after, after_bounds = padded(actual)
    mask = ImageChops.difference(before_bounds, after_bounds)
    for channel in ImageChops.difference(before, after).split():
        mask = ImageChops.lighter(mask, channel)
    mask = mask.point([0] + [255] * 255)
    base = ImageOps.colorize(ImageOps.grayscale(after), "#505050", "#d0d0d0")
    result = Image.composite(Image.new("RGB", size, "#ff004c"), base, mask)
    return result, mask.histogram()[255]


def compare(expected_dir, actual_dir, report_dir):
    expected_files = pngs(expected_dir)
    actual_files = pngs(actual_dir)
    names = sorted(expected_files.keys() | actual_files.keys())
    report_dir.mkdir(parents=True, exist_ok=True)
    messages = []
    failures = 0
    for name in names:
        expected_path = expected_files.get(name)
        actual_path = actual_files.get(name)
        expected, actual = rgba(expected_path), rgba(actual_path)
        if (
            expected is not None and actual is not None
            and expected.size == actual.size and expected.tobytes() == actual.tobytes()
        ):
            messages.append(f"PASS {name}")
            continue

        failures += 1
        diff, changed = difference(expected, actual)
        for label, path in (("expected", expected_path), ("actual", actual_path)):
            if path is not None:
                destination = report_dir / label
                destination.mkdir(exist_ok=True)
                shutil.copyfile(path, destination / name)
        diff_dir = report_dir / "diff"
        diff_dir.mkdir(exist_ok=True)
        diff.save(diff_dir / name)
        before = "missing" if expected is None else f"{expected.width}x{expected.height}"
        after = "missing" if actual is None else f"{actual.width}x{actual.height}"
        messages.append(f"FAIL {name}: {changed} differing pixels (expected {before}, actual {after})")

    if not names:
        messages.append("FAIL no PNG captures or baselines found")
        failures += 1
    summary = "\n".join(messages) + "\n"
    (report_dir / "comparison.txt").write_text(summary, encoding="utf-8")
    print(summary, end="")
    return 1 if failures else 0


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("expected", type=Path)
    parser.add_argument("actual", type=Path)
    parser.add_argument("report", type=Path, help="empty directory for comparison artifacts")
    args = parser.parse_args()
    if args.report.exists() and any(args.report.iterdir()):
        parser.error("choose an empty report directory")
    return compare(args.expected, args.actual, args.report)


if __name__ == "__main__":
    raise SystemExit(main())
