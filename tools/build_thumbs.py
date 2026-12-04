#!/usr/bin/env python3
"""把榜单条目的封面缩成小图并打包，供 App 一次下载。

输入 data/rank_24h.json / data/rank_7d.json，输出 data/rank_thumbs_24h.zip 与
data/rank_thumbs_7d.zip，zip 里是 <videoId>.jpg（宽 160，等比）。
"""
import io, json, os, sys, urllib.request, zipfile
from concurrent.futures import ThreadPoolExecutor

from PIL import Image

UA = ("Mozilla/5.0 (Linux; Android 15; Pixel 8) AppleWebKit/537.36 "
      "(KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36")
HEAD = {"User-Agent": UA, "Referer": "https://www.iwara.tv/"}
WIDTH = 160
QUALITY = 72
JOBS = [
    ("data/rank_24h.json", "data/rank_thumbs_24h.zip"),
    ("data/rank_7d.json", "data/rank_thumbs_7d.zip"),
]


def grab(item):
    vid, url = item
    try:
        req = urllib.request.Request(url, headers=HEAD)
        with urllib.request.urlopen(req, timeout=8) as r:
            raw = r.read()
        im = Image.open(io.BytesIO(raw)).convert("RGB")
        w, h = im.size
        if w > WIDTH:
            im = im.resize((WIDTH, max(1, int(h * WIDTH / w))), Image.LANCZOS)
        buf = io.BytesIO()
        im.save(buf, "JPEG", quality=QUALITY, optimize=True)
        return vid, buf.getvalue()
    except Exception as e:
        print("thumb fail", vid, e, file=sys.stderr)
        return vid, None


def build(src, dst):
    if not os.path.exists(src):
        print("missing", src, file=sys.stderr)
        return 1
    items = json.load(open(src, encoding="utf-8"))["items"]
    todo = [(it["id"], it["th"]) for it in items if it.get("id") and it.get("th")]
    got = {}
    with ThreadPoolExecutor(max_workers=32) as ex:
        for vid, data in ex.map(grab, todo):
            if data:
                got[vid] = data
    # 固定大小占位，让相邻条目可以一起下载（zip 顺序无关）
    with zipfile.ZipFile(dst, "w", zipfile.ZIP_STORED) as z:
        for vid, data in got.items():
            z.writestr("%s.jpg" % vid, data)
    print("wrote %s with %d/%d thumbs, %d bytes" % (dst, len(got), len(todo), os.path.getsize(dst)))
    return 0


def main():
    os.makedirs("data", exist_ok=True)
    only = sys.argv[1] if len(sys.argv) > 1 else None
    rc = 0
    for src, dst in JOBS:
        if only == "24h" and "24h" not in dst:
            continue
        if only == "7d" and "7d" not in dst:
            continue
        rc |= build(src, dst)
    return rc


if __name__ == "__main__":
    sys.exit(main())
