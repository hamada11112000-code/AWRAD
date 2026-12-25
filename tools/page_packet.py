#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
يجهّز «حزمة صفحات» لوكيل المراجعة، فيقلّ عدد نداءات أدواته كثيرًا.

لماذا: متن الطبعة الصغيرة بخطّين. الخطّ العادي (الترويسة والسند والحكم ورمز
الترضي والعنوان المزخرف) **يخرج من طبقة النصّ صحيحًا** بعد عكس حروف كل كلمة
وترتيبها من اليمين. أما الخطّ العريض الذي فيه **نصّ الذكر** فترميزه مكسور
(cmap تالف) فلا يُقرأ إلا من الصورة — وهو نحو ٤٢٪ من ارتفاع الصفحة.

فيخرج هذا السكربت لكل صفحة:
  * ما أمكن استخراجه نصًّا (عنوان، سند، حكم، رموز ترضٍّ بمحارفها الصحيحة).
  * صورة مقصوصة على منطقة الذكر وحدها، لا الصفحة كلها.

التشغيل:
  python3 tools/page_packet.py 57 66 --out content/qabas/packets/prayerB
"""
from __future__ import annotations

import argparse
import collections
import html
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PDF = ROOT / "قبس-مختار.pdf"
MIN_BAND = 0.45          # أدنى نسبةٍ من ارتفاع الصفحة تُقَصّ
HONOR = {"ﭬ": "رضي الله عنه", "ﭭ": "رضي الله عنهما", "ڤ": "رضي الله عنها"}


def xml_for(page: int) -> str:
    return subprocess.run(
        ["pdftohtml", "-xml", "-f", str(page), "-l", str(page), "-i", "-stdout", str(PDF)],
        check=True, capture_output=True).stdout.decode("utf-8", "replace")


def spans(x: str):
    out = []
    for m in re.finditer(
        r'<text top="(\d+)" left="(\d+)" width="(\d+)" height="(\d+)" font="(\d+)">(.*?)</text>',
        x, re.S,
    ):
        t, l, w, h, f, raw = m.groups()
        txt = re.sub("<[^>]+>", "", html.unescape(raw))
        if txt.strip():
            out.append((int(t), int(l), int(w), int(h), f, txt))
    return out


def page_size(x: str) -> tuple[int, int]:
    m = re.search(r'<page number="\d+"[^>]*height="(\d+)" width="(\d+)"', x)
    return (int(m.group(1)), int(m.group(2))) if m else (510, 340)


def readable(ss) -> str:
    """الخطّ العادي: اعكس حروف كل كلمة ورتّب السطر من اليمين."""
    lines = collections.defaultdict(list)
    for t, l, w, h, f, txt in ss:
        lines[round(t / 6)].append((l, txt))
    out = []
    for k in sorted(lines):
        row = sorted(lines[k], key=lambda p: -p[0])
        s = " ".join(w[::-1] for _, w in row)
        s = re.sub(r"\s+", " ", s).strip()
        if s:
            out.append(s)
    return "\n".join(out)


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("first", type=int)
    ap.add_argument("last", type=int)
    ap.add_argument("--out", required=True)
    ap.add_argument("--dpi", type=int, default=300)
    ap.add_argument("--pad", type=int, default=14, help="هامش حول منطقة الذكر")
    a = ap.parse_args()

    out = ROOT / a.out
    out.mkdir(parents=True, exist_ok=True)
    try:
        from PIL import Image
    except ImportError:
        sys.exit("Pillow مطلوب.")

    md = ["# حزمة صفحات للمراجعة", "",
          "لكل صفحة: ما استُخرج نصًّا (موثوق في الخطّ العادي)، وصورة مقصوصة على",
          "منطقة الذكر (الخطّ العريض، ترميزه مكسور فلا يُقرأ إلا من الصورة).",
          "", "> **التشكيل والحروف تُؤخذ من الصورة وحدها.** وما دونه هنا عونٌ لا حجّة.", ""]

    for p in range(a.first, a.last + 1):
        x = xml_for(p)
        ss = spans(x)
        if not ss:
            continue
        PH, PW = page_size(x)
        chars = collections.Counter()
        for t, l, w, h, f, txt in ss:
            chars[f] += len(txt.strip())
        body_font = chars.most_common(1)[0][0]           # الخطّ العريض: أكثر المحارف
        body = [s for s in ss if s[4] == body_font]
        rest = [s for s in ss if s[4] != body_font]

        y0 = max(0, min(s[0] for s in body) - a.pad)
        y1 = min(PH, max(s[0] + s[3] for s in body) + a.pad)

        # صفحةٌ قليلةُ الخطّ العريض تُقَصّ شريحةً ضيّقة فيضيع معها سطر الحكم أو
        # العنوان المزخرف (حدث في ص١١٩: قُصَّت على ٩٪). فيُفرض حدٌّ أدنى للشريحة.
        if y1 - y0 < MIN_BAND * PH:
            mid = (y0 + y1) / 2
            half = MIN_BAND * PH / 2
            y0, y1 = max(0, mid - half), min(PH, mid + half)
            if y1 - y0 < MIN_BAND * PH:               # قربَ حافّة الصفحة
                y0, y1 = (0, min(PH, MIN_BAND * PH)) if y0 == 0 \
                    else (max(0, PH - MIN_BAND * PH), PH)

        base = out / f"p{p:03d}"
        subprocess.run(["pdftoppm", "-r", str(a.dpi), "-gray", "-png",
                        "-f", str(p), "-l", str(p), str(PDF), str(base)], check=True)
        src = sorted(out.glob(f"p{p:03d}-*.png"))[0]
        im = Image.open(src)
        W, H = im.size
        crop = im.crop((0, int(H * y0 / PH), W, int(H * y1 / PH)))
        dst = out / f"zikr-{p:03d}.png"
        crop.save(dst)
        src.unlink()

        hon = [HONOR[c] for s in ss for c in s[5] if c in HONOR]
        md += [f"## ص{p}", "",
               f"- صورة الذكر: `{dst.relative_to(ROOT)}`  "
               f"(قُصَّت على {int(100*(y1-y0)//PH)}٪ من الصفحة)",
               f"- رموز الترضي بترتيبها: {('، '.join(hon)) if hon else 'لا شيء'}",
               "", "النصّ المستخرج من الخطّ العادي (ترويسة وسند وحكم وعنوان):", "",
               "```", readable(rest)[:1200], "```", ""]

    (out / "PACKET.md").write_text("\n".join(md), encoding="utf-8")
    print(f"كُتب: {(out / 'PACKET.md').relative_to(ROOT)}")
    print(f"صور الذكر: {len(list(out.glob('zikr-*.png')))}")


if __name__ == "__main__":
    main()
