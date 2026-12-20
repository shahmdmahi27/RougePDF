#!/usr/bin/env python3
"""Mirror store-listing.md strings into Gradle Play Publisher directory layout and verify character limits."""

from __future__ import annotations

import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LISTINGS = ROOT / "app/src/main/play/listings"
NOTES = ROOT / "app/src/main/play/release-notes"

DATA = {
    "en-US": {
        "title": "RougePDF",
        "short": "Offline PDF toolkit: merge, split, organize, compress, protect, and scan.",
        "full": """RougePDF is an offline PDF toolkit for Android built by Shah Md. Mahi. Every tool works locally on your device with no usage caps, no account, no subscription, and no RougePDF watermark on your documents.

Core tools:
- Open PDF: continuous scroll, pinch zoom, jump to page, thumbnails, night mode, and password unlock.
- Merge PDF: select files across folders, arrange order, and combine into one PDF.
- Split PDF: split by page ranges (such as 1-3, 5), every N pages, or extract selected thumbnails.
- Organize pages: reorder, rotate 90 degrees, duplicate, and delete pages.
- Image to PDF: choose photos with the Android Photo Picker, set page size (A4, Letter, Fit image), margins, orientation, and fit mode.
- PDF to images: export selected or all pages as PNG or JPG with quality control.
- Compress: three presets (Light, Balanced, Strong) with exact before and after sizes. If a file does not shrink further, RougePDF tells you and keeps your original unchanged.
- Protect PDF: encrypt with AES-256 passwords and print/copy permission controls.
- Unlock PDF: remove password protection when you supply the valid password (no cracking or bypass).

Additional tools:
- Watermark: text or image watermarks with opacity and position options.
- Page numbers: bottom center, bottom right, or top right with custom start numbers.
- Visual sign: draw or import a signature image and flatten it onto a page (visual only, not a cryptographic digital signature).
- Extract text: save selectable text from text-based PDFs to a .txt file (no OCR for scanned PDFs).
- Scan to PDF: capture pages with CameraX, drag the four corners manually, apply ColorMatrix filters, and build a PDF (no automatic edge detection).
- Edit metadata: inspect and update title, author, subject, keywords, and creator fields.

Privacy and monetization:
- Documents never leave your device. There are no developer servers, analytics SDKs, or crash-reporting SDKs.
- RougePDF uses Google AdMob ads (with Google User Messaging Platform consent management where required) and offers one optional one-time Remove ads purchase through Google Play Billing.""",
        "notes": "Initial release of RougePDF 1.0.0: offline PDF viewer, merge, split, organize, image conversion, compression, AES-256 protect/unlock, watermark, page numbers, visual sign, text extraction, manual camera scan, and metadata editing. Includes English and Bangla interface support.",
    },
    "bn-BD": {
        "title": "RougePDF",
        "short": "অফলাইন পিডিএফ টুলকিট: মার্জ, স্প্লিট, কমপ্রেস, সুরক্ষা, আনলক এবং স্ক্যান।",
        "full": """RougePDF হলো Android-এর জন্য একটি সম্পূর্ণ অফলাইন পিডিএফ টুলকিট। প্রতিটি টুল আপনার ডিভাইসেই কাজ করে এবং কোনো ব্যবহারের সীমা, অ্যাকাউন্ট, সাবস্ক্রিপশন বা ওয়াটারমার্ক নেই।

মূল টুলস:
- পিডিএফ খুলুন: নিরবচ্ছিন্ন স্ক্রল, পিঞ্চ জুম, নির্দিষ্ট পৃষ্ঠায় যাওয়া, থাম্বনেইল, নাইট মোড এবং পাসওয়ার্ড আনলক।
- মার্জ পিডিএফ: একাধিক ফোল্ডার থেকে ফাইল নির্বাচন করে ক্রমানুসারে একত্র করুন।
- স্প্লিট পিডিএফ: পৃষ্ঠা রেঞ্জ, প্রতি N পৃষ্ঠা বা নির্বাচিত পৃষ্ঠা আলাদা করুন।
- পৃষ্ঠা সাজান: ক্রম বদল, ঘোরানো, ডুপ্লিকেট এবং মুছে ফেলা।
- ছবি থেকে পিডিএফ: ফটো পিকার দিয়ে ছবি যোগ করে আকার, মার্জিন ও অরিয়েন্টেশন ঠিক করুন।
- পিডিএফ থেকে ছবি: PNG বা JPG ছবিতে পৃষ্ঠা রপ্তানি করুন।
- কমপ্রেস: তিনটি প্রিসেটসহ আগে ও পরের প্রকৃত আকার দেখানো হয়। ফাইল ছোট না হলে মূল ফাইল অপরিবর্তিত থাকে।
- সুরক্ষিত করুন ও আনলক: AES-256 এনক্রিপশন এবং সঠিক পাসওয়ার্ড দিয়ে আনলক।

আরও টুলস:
- ওয়াটারমার্ক, পৃষ্ঠা নম্বর, ভিজ্যুয়াল স্বাক্ষর (ক্রিপ্টোগ্রাফিক নয়), টেক্সট সংগ্রহ (OCR নেই), ম্যানুয়াল ক্রপসহ স্ক্যান থেকে পিডিএফ, এবং মেটাডেটা সম্পাদনা।

গোপনীয়তা ও বিজ্ঞাপন:
- আপনার ডকুমেন্ট কখনো ডিভাইসের বাইরে যায় না।
- অ্যাপে Google AdMob বিজ্ঞাপন থাকে (প্রয়োজন অনুযায়ী UMP সম্মতিসহ) এবং বিজ্ঞাপন সরানোর জন্য একটি ঐচ্ছিক একবারের কেনাকাটা রয়েছে।""",
        "notes": "RougePDF 1.0.0 প্রথম সংস্করণ: অফলাইন পিডিএফ ভিউয়ার, মার্জ, স্প্লিট, সাজানো, ছবি রূপান্তর, কমপ্রেস, AES-256 সুরক্ষা/আনলক, ওয়াটারমার্ক, পৃষ্ঠা নম্বর, ভিজ্যুয়াল স্বাক্ষর, টেক্সট সংগ্রহ, ম্যানুয়াল স্ক্যান ও মেটাডেটা সম্পাদনা।",
    },
}


def main() -> int:
    for locale, d in DATA.items():
        assert len(d["title"]) <= 30, f"{locale} title too long: {len(d['title'])}"
        assert len(d["short"]) <= 80, f"{locale} short too long: {len(d['short'])}"
        assert len(d["full"]) <= 4000, f"{locale} full too long: {len(d['full'])}"
        assert len(d["notes"]) <= 500, f"{locale} notes too long: {len(d['notes'])}"
        ldir = LISTINGS / locale
        ldir.mkdir(parents=True, exist_ok=True)
        (ldir / "title.txt").write_text(d["title"] + "\n", encoding="utf-8")
        (ldir / "short-description.txt").write_text(d["short"] + "\n", encoding="utf-8")
        (ldir / "full-description.txt").write_text(d["full"] + "\n", encoding="utf-8")
        ndir = NOTES / locale
        ndir.mkdir(parents=True, exist_ok=True)
        (ndir / "default.txt").write_text(d["notes"] + "\n", encoding="utf-8")
        print(f"{locale}: title={len(d['title'])}/30 short={len(d['short'])}/80 full={len(d['full'])}/4000 notes={len(d['notes'])}/500")
    return 0


if __name__ == "__main__":
    sys.exit(main())
