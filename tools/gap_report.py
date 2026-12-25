#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
يقارن «قبس مختار» بنقل «الصحيح المسند» ويطبع ما في الكبير وليس في قبس.

غرضه ألّا يفوتنا ذكر ولا صيغة ولا فضل. لا يكتب نصًّا، إنما يدلّ على المواضع.
التشغيل: python3 tools/gap_report.py  [--out content/qabas/GAPS.md]
"""
from __future__ import annotations
import argparse, glob, json, re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

# أبوابٌ في الكبير ليست أذكارًا، وقد اختصرها «قبس» عمدًا، فلا تُعدّ نقصًا
PROSE = ("بين يدي الكتاب", "المقدمة", "مقدمة", "تنبيه على مصادر", "الخاتمة",
         "ترجمة", "الفهرس", "فهرس")
H = "ً-ْٰۖ-ۭ"


def quoted(body: str) -> list[str]:
    """ما بين علامتي التنصيص في نقل الكبير: اللفظُ المحكيّ وحده دون سياق الرواية."""
    return [x.strip() for x in re.findall(r"«([^»]{12,})»", body or "")]


# كلماتٌ تدلّ على أنّ اللفظ المحكيّ دعاءٌ أو ذكرٌ يُقال، لا فضلًا ولا حكمًا
DUA_MARKS = ("اللهم", "سبحان", "اعوذ", "الحمد لله", "لا اله الا", "بسم الله",
             "استغفر", "ربنا", "رضيت", "حسبي", "جزاك")


def longest_run(text: str, corpus_words: set, corpus: str) -> int:
    """أطولُ تتابعٍ من كلمات [text] يوجد نصًّا في قبس — مقياسُ حضورِ اللفظ."""
    w = [fold(x) for x in skel_words(text) if len(x) > 3]
    best = 0
    for i in range(len(w)):
        j = i
        while j < len(w) and " ".join(w[i:j + 1]) in corpus:
            j += 1
        best = max(best, j - i)
    return best


def kind_of(body: str) -> str:
    """
    نوعُ المرشَّح: آيةٌ استدلّ بها الكبير، أم كلامُ المؤلف يربط بين الأدلّة،
    أم حديثٌ أو لفظٌ. **والنوعُ الثالث وحده هو الذي قد يكون ذكرًا فائتًا**،
    فالأوّلان ليسا ممّا يُقال، وقبسٌ مختارٌ اختصرهما عمدًا.
    """
    t = body or ""
    if "﴿" in t:
        return "آية"
    if any(k in t for k in ("«", "قال رسول", "قال النبي", "قال ﷺ", "يقول:")) \
            or t.lstrip().startswith(("عن ", "وعن ")):
        return "حديث أو لفظ"
    return "كلام المؤلف"


def skel_words(s: str) -> list[str]:
    return [skel(w) for w in (s or "").split() if skel(w)]


def skel(s: str) -> str:
    s = re.sub(f"[{H}ـ]", "", s or "")
    s = re.sub("[آأإاٱ]", "ا", s)
    s = s.replace("ى", "ي").replace("ة", "ه")
    return re.sub(r"[^ء-ي]", "", s)


def fold(w: str) -> str:
    """يطوي رسمَ المدّ، فيستوي «السموات» و«السماوات» و«إبراهيم» و«ابرهيم»."""
    return re.sub(r"[اوي]", "", skel(w)) or skel(w)


def probes(s: str, n: int = 24, step: int = 8) -> list[str]:
    """مقاطع من النصّ تُبحث كما هي داخل نصّ قبس كلّه، فلا تختلّ المحاذاة."""
    k = skel(s)
    if len(k) < n:
        return []
    return [k[i:i + n] for i in range(0, len(k) - n + 1, step)]


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", default="content/qabas/GAPS.md")
    a = ap.parse_args()

    # نصُّ قبس الذي يُقارَن عليه = الاستخراجُ الآليّ (وفيه المتنُ كاملًا)
    # **مضمومًا إلى المراجعة النهائية** (وفيها ما صحَّحته المراجعة وما وجدته من
    # أبوابٍ سقطت من الاستخراج) **ومضمومًا إلى تمام المتن المنقول في ملفات .md**.
    # وبغير هذا الضمّ تظهر إنذاراتٌ كاذبة لمواضعَ هي في قبس فعلًا.
    parts: list[str] = []
    q = json.loads((ROOT / "content/qabas/raw.json").read_text(encoding="utf-8"))
    parts += [e["matn"] for e in q["entries"]]
    for f in sorted(glob.glob(str(ROOT / "content/qabas/reviewed/bab_*.json"))) + \
             sorted(glob.glob(str(ROOT / "content/qabas/reviewed/kabir_*.json"))):
        b = json.loads(Path(f).read_text(encoding="utf-8"))
        for e in b["entries"]:
            parts += [e.get("zikrVocalized") or "", e.get("fadl") or "",
                      e.get("heading") or ""]
            parts += [fl for fl in e.get("flags", [])]   # وفيها «تمام المتن في الكتاب»
    for f in sorted(glob.glob(str(ROOT / "content/qabas/reviewed/bab_*.md"))) + \
             sorted(glob.glob(str(ROOT / "content/qabas/reviewed/kabir_*.md"))):
        parts.append(Path(f).read_text(encoding="utf-8"))
    # الآياتُ التي يحيل عليها قبس نصُّها في quran.json لا في ملفات المراجعة،
    # فلولا ضمُّها هنا لظهرت كلُّ آيةٍ طبعها الكبيرُ نقصًا. ويُضمّ الرسمُ الإملائيّ
    # أيضًا، لأنّ الكبير منقولٌ به والمصحفُ بالرسم العثماني.
    qr = json.loads((ROOT / "content/qabas/quran.json").read_text(encoding="utf-8"))
    for k, v in qr.items():
        if k.startswith("_"):
            continue
        for ay in v["ayat"]:
            parts += [ay.get("text") or "", ay.get("emlaey") or ""]
    qkey = skel(" ".join(parts))

    missing, total = [], 0
    for f in sorted(glob.glob(str(ROOT / "content/raw/batch_*.json"))):
        d = json.loads(Path(f).read_text(encoding="utf-8"))
        for s in d["sections"]:
            for e in s.get("entries", []):
                body = e.get("zikr") or e.get("matn") or e.get("text") or ""
                if len(skel(body)) < 40:
                    continue
                if any(k in s["heading"] for k in PROSE):
                    continue                       # كلامُ المؤلف لا ذكرٌ
                total += 1
                pr = probes(body)
                if not pr:
                    continue
                hit = sum(1 for x in pr if x in qkey) / len(pr)
                if hit < 0.15:                       # لا يكاد يوجد منه شيء في قبس
                    missing.append({
                        "batch": Path(f).name, "bab": s["heading"],
                        "page": e.get("page"), "num": e.get("num"),
                        "kind": kind_of(body),
                        "text": re.sub(r"\s+", " ", body)[:160],
                        "text_full": body,
                    })

    # أبوابُ قبس المراجَعة، لتمييز «بابٌ ليس في قبس أصلًا» من «بابٌ فيه زيادة».
    # والتمييزُ بمطابقة العنوان على حروفه المجرّدة، فهو دليلٌ لا حكم.
    qbab_titles = []
    for f in sorted(glob.glob(str(ROOT / "content/qabas/reviewed/bab_*.json"))) + \
             sorted(glob.glob(str(ROOT / "content/qabas/reviewed/kabir_*.json"))):
        qbab_titles.append(json.loads(Path(f).read_text(encoding="utf-8"))["bab"])

    qbab_toks: list[set[str]] = []
    STOP = {"باب", "ما", "في", "من", "علي", "عند", "الي", "و", "ال", "به", "بم",
            "لا", "ان", "اذا", "هو", "يقال", "يقول", "يقوله", "فضل", "الحث"}

    def toks(h: str) -> set[str]:
        return {w for w in skel_words(h) if w not in STOP and len(w) > 2}

    def known(heading: str) -> bool:
        """
        أمطابقٌ عنوانُ بابِ الكبير لعنوانِ بابٍ في قبس؟ بتقاطع الكلمات لا بالاحتواء،
        لأنّ الكتابين يختلفان في صياغة العنوان للموضوع الواحد.
        **وهذا دليلٌ ضعيف لا حكم**: فاختلافُ العنوان لا يعني أنّ الموضوع ليس في قبس.
        """
        t = toks(heading)
        if len(t) < 2:
            return False
        return any(len(t & b) / len(t) >= 0.5 for b in qbab_toks if b)

    qbab_toks.extend(toks(x) for x in qbab_titles)

    by_bab: dict[str, list] = {}
    for m in missing:
        by_bab.setdefault(m["bab"], []).append(m)
    extra = {h: v for h, v in by_bab.items() if known(h)}
    absent = {h: v for h, v in by_bab.items() if not known(h)}

    # إنذارٌ كاذبٌ شائع: اللفظُ نفسُه في قبس، والسياقُ يختلف (سندٌ آخر أو روايةٌ
    # أخرى) فتسقط المقارنةُ على المدخل كلِّه. فيُعاد الفحصُ على **اللفظ المحكيّ
    # وحده** بين علامتي التنصيص. وبهذا انكشف أنّ «اللهم لك الحمد ملء السموات»
    # في قبس فعلًا، وكان معدودًا في النواقص.
    # قبسٌ **مختارٌ** من الكبير، فأكثرُ ما لا نظيرَ له فيه اختيارٌ لا نقص.
    # فيُفحص اللفظُ المحكيُّ وحده (بين «») على نصّ قبس بكلماته:
    #   * تتابعٌ طويل منه موجودٌ ⇒ اللفظُ في قبس، والسندُ أو الزيادةُ تختلف ⇒ إنذارٌ كاذب.
    #   * وإلّا، وكان اللفظُ دعاءً أو ذكرًا ⇒ **هذا ما يُنظر فيه**.
    #   * وإلّا فهو فضلٌ أو حكمٌ أو خبرٌ لا صيغةَ فيه.
    qwords = " ".join(fold(x) for x in skel_words(" ".join(parts)))
    for m in missing:
        qs = quoted(m["text_full"])
        m["quoted"] = qs
        m["run"] = max((longest_run(x, set(), qwords) for x in qs), default=0)
        m["is_dua"] = any(
            mk in " ".join(skel_words(" ".join(qs))) for mk in (skel(x) for x in DUA_MARKS)
        )

    echoed = [m for m in missing if m["run"] >= 4]
    rest = [m for m in missing if m["run"] < 4]
    wording = [m for m in rest if m["kind"] == "حديث أو لفظ" and m["is_dua"]]
    no_formula = [m for m in rest if m["kind"] == "حديث أو لفظ" and not m["is_dua"]]
    verses = [m for m in rest if m["kind"] == "آية"]
    prose = [m for m in rest if m["kind"] == "كلام المؤلف"]

    def group(rows: list[dict]) -> dict[str, list]:
        g: dict[str, list] = {}
        for m in rows:
            g.setdefault(m["bab"], []).append(m)
        return g

    L = ["# ما في «الصحيح المسند» وليس في «قبس مختار»", "",
         "مولَّد بـ`tools/gap_report.py` بمقارنةٍ آليّةٍ على الحروف المجرّدة،",
         "على **ما في التطبيق كلِّه**: قبسٌ المراجَع (ص٨–١٨٠) وأبوابُ التعوّذ\nالمنقولةُ من الكبير، ومعها نصُّ الآيات في `quran.json`",
         "برسميها العثماني والإملائي.", "",
         "> ⚠ **قائمةُ مرشَّحين لا قائمةُ نواقص.** المقارنةُ حرفيّة، فتُخطئ حيث",
         "> يختلف سياقُ الرواية أو رسمُ الكلمة. وقد تحقَّق من إنذاراتٍ كاذبة:",
         "> «اللهم ربنا لك الحمد ملء السماوات» عُدَّ ناقصًا وهو في قبس.",
         "> **فيُراجَع كلُّ موضعٍ على الكتابين قبل إضافته.**", "",
         "> ⚠⚠ **ولا يُنقل من `content/raw` حرفٌ واحد.** ذلك نقلٌ آليٌّ للكبير",
         "> **غيرُ مراجَعٍ على الصور**، وفيه أخطاءُ `tools/audit.py` التي أمر",
         "> صاحبُ المشروع بتركها («دي مرجع بس»). فما ثبت نقصُه **يُنسخ من**",
         "> **صور الكبير بالمنهج نفسه الذي نُسخ به قبس**، لا من هذا النقل.", "",
         f"- مداخلُ الكبير المقارَنة: **{total}** (بعد طرح مقدّمة المؤلف)",
         f"- لم يُعثر على نظيرٍ لها في قبس: **{len(missing)}**، وهي ثلاثةُ أنواع:",
         "",
         f"| النوع | العدد | الحكم |",
         f"|---|---|---|",
         f"| **دعاءٌ أو ذكرٌ ليس لفظُه في قبس** | **{len(wording)}** | **هذا وحده ما يُنظر فيه** |",
         f"| حديثٌ لا صيغةَ فيه (فضلٌ أو حكمٌ أو خبر) | {len(no_formula)} | قبسٌ مختارٌ، واختصارُه ليس نقصًا |",
         f"| لفظُه المحكيُّ في قبس، والسندُ أو الزيادةُ تختلف | {len(echoed)} | **إنذارٌ كاذب** |",
         f"| آيةٌ استدلّ بها الكبير | {len(verses)} | ليست ممّا يُقال، وقبسٌ أقلُّ استدلالًا بالآيات |",
         f"| كلامُ المؤلف بين الأدلّة | {len(prose)} | ليس ذكرًا |",
         "", "---", "",
         f"## أوّلًا: أدعيةٌ وأذكارٌ ليس لفظُها في قبس ({len(wording)})",
         "",
         "**ابدأ من هنا، وهي القائمةُ العمليّة.** ولفظُ كلٍّ دعاءٌ أو ذكرٌ يُقال،",
         "ولم يوجد في قبس تتابعٌ طويلٌ من كلماته. فليُنظر في كلٍّ: أيُضاف؟", ""]
    for h, v in sorted(group(wording).items(), key=lambda kv: -len(kv[1])):
        L += [f"### {h} ({len(v)})", ""]
        for m in v:
            L.append(f"- ص{m['page']}: «{m['quoted'][0][:150]}»")
        L += [""]
    L += ["---", "", f"## ثانيًا: أحاديثُ لا صيغةَ فيها ({len(no_formula)})", "",
          "فضلٌ أو حكمٌ أو خبر. وقبسٌ مختارٌ، فاختصارُها ليس نقصًا.", ""]
    for h, v in sorted(group(no_formula).items(), key=lambda kv: -len(kv[1])):
        L += [f"### {h} ({len(v)})", ""]
        L += [f"- ص{m['page']}: {m['text']}" for m in v]
        L += [""]
    L += ["---", "", f"## ثالثًا: آياتٌ استدلّ بها الكبير ({len(verses)})", "",
          "والكبيرُ أكثرُ استدلالًا بالآيات من قبس، وليست ممّا يُقال.", ""]
    for h, v in sorted(group(verses).items(), key=lambda kv: -len(kv[1])):
        L += [f"### {h} ({len(v)})", ""]
        L += [f"- ص{m['page']}: {m['text']}" for m in v]
        L += [""]
    L += ["---", "", f"## رابعًا: كلامُ المؤلف ({len(prose)})", "",
          "يربط به بين الأدلّة، وليس ذكرًا.", ""]
    for h, v in sorted(group(prose).items(), key=lambda kv: -len(kv[1])):
        L += [f"### {h} ({len(v)})", ""]
        L += [f"- ص{m['page']}: {m['text']}" for m in v]
        L += [""]
    L += ["---", "", f"## خامسًا: إنذاراتٌ كاذبة ({len(echoed)})", "",
          "**اللفظُ المحكيُّ منها في قبس**، وإنّما اختلف السندُ أو الروايةُ فسقطت",
          "المقارنةُ على المدخل كلِّه. فلا شيء فيها يُضاف.", ""]
    for h, v in sorted(group(echoed).items(), key=lambda kv: -len(kv[1])):
        L += [f"### {h} ({len(v)})", ""]
        L += [f"- ص{m['page']}: {m['text']}" for m in v]
        L += [""]
    for h, v in sorted(group(prose).items(), key=lambda kv: -len(kv[1])):
        L += [f"### {h} ({len(v)})", ""]
        L += [f"- ص{m['page']}: {m['text']}" for m in v]
        L += [""]

    out = ROOT / a.out
    out.write_text("\n".join(L), encoding="utf-8")
    print(f"مداخل الكبير: {total} | بلا نظير في قبس: {len(missing)} في {len(by_bab)} بابًا")
    print(f"كُتب: {out.relative_to(ROOT)}")
    for bab, items in sorted(by_bab.items(), key=lambda kv: -len(kv[1]))[:12]:
        print(f"  {len(items):3}  {bab}")


if __name__ == "__main__":
    main()
