#!/usr/bin/env python3
"""生成 iwara 热门榜静态数据：24 小时榜 300 条、7 天榜 1000 条。

两个文件来自同一次抓取（20 页），只是截取不同深度，Actions 每 3 小时跑一次。
"""
import json, os, sys, time, urllib.request

UA = ("Mozilla/5.0 (Linux; Android 15; Pixel 8) AppleWebKit/537.36 "
      "(KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36")
HEAD = {"User-Agent": UA, "Origin": "https://www.iwara.tv",
        "Referer": "https://www.iwara.tv/", "Accept": "application/json"}
PAGES = 20
LIMIT = 50
DEEP = 1000
SHALLOW = 300
OUT_24H = "data/rank_24h.json"
OUT_7D = "data/rank_7d.json"


def fetch(url):
    for attempt in range(3):
        try:
            req = urllib.request.Request(url, headers=HEAD)
            with urllib.request.urlopen(req, timeout=30) as r:
                return json.loads(r.read().decode("utf-8"))
        except Exception as e:
            print("retry", attempt, url, e, file=sys.stderr)
            time.sleep(2 * (attempt + 1))
    return None


def main():
    os.makedirs("data", exist_ok=True)
    items, seen = [], set()
    for p in range(PAGES):
        d = fetch("https://api.iwara.tv/videos?sort=trending&page=%d&limit=%d" % (p, LIMIT))
        if not d:
            break
        res = d.get("results") or []
        for o in res:
            vid = o.get("id")
            if not vid or vid in seen:
                continue
            seen.add(vid)
            user = o.get("user") or {}
            f = o.get("file") or {}
            th = ""
            if f.get("id"):
                th = "https://files.iwara.tv/image/thumbnail/%s/thumbnail-00.jpg" % f["id"]
            items.append({
                "id": vid,
                "t": o.get("title") or "",
                "u": user.get("name") or "",
                "d": o.get("createdAt") or "",
                "l": o.get("numLikes") or 0,
                "v": o.get("numViews") or 0,
                "th": th,
            })
        if len(res) < LIMIT:
            break

    if len(items) < SHALLOW:
        print("too few items: %d" % len(items), file=sys.stderr)
        return 1

    now = int(time.time() * 1000)
    for path, n in ((OUT_7D, DEEP), (OUT_24H, SHALLOW)):
        payload = {"at": now, "count": min(n, len(items)), "items": items[:n]}
        with open(path, "w", encoding="utf-8") as fh:
            json.dump(payload, fh, ensure_ascii=False, separators=(",", ":"))
        print("wrote %s with %d items" % (path, payload["count"]))
    return 0


if __name__ == "__main__":
    sys.exit(main())
