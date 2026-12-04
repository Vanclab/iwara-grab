#!/usr/bin/env python3
"""生成 iwara 热门榜单静态数据，供 App 直接下载（省去逐页请求）。"""
import json, sys, time, urllib.request

UA = ("Mozilla/5.0 (Linux; Android 15; Pixel 8) AppleWebKit/537.36 "
      "(KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36")
HEAD = {"User-Agent": UA, "Origin": "https://www.iwara.tv",
        "Referer": "https://www.iwara.tv/", "Accept": "application/json"}
PAGES = 6          # 每页 50 条，共 300 条
LIMIT = 50
OUT = "data/rank.json"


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
    if len(items) < 20:
        print("too few items: %d" % len(items), file=sys.stderr)
        return 1
    payload = {"at": int(time.time() * 1000), "count": len(items), "items": items}
    with open(OUT, "w", encoding="utf-8") as fh:
        json.dump(payload, fh, ensure_ascii=False, separators=(",", ":"))
    print("wrote %s with %d items" % (OUT, len(items)))
    return 0


if __name__ == "__main__":
    sys.exit(main())
