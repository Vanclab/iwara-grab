#!/usr/bin/env python3
"""爬取 iwara 全量视频索引，生成随机推荐候选池。

用法：
  python3 tools/build_index.py --mode auto --max-pages 800 --dir state

mode:
  auto         没有建完全量时继续 full 爬取，建完后做增量
  incremental  只抓最新几页（新发布的视频）
  full         继续从游标抓全量（按 sort=date 翻页）

产出：
  state/index.json.gz  全量索引（meta + items）
  state/pool.json.gz   App 用的候选池（分数最高的 8000 条 + 随机 4000 条）
"""
import argparse
import gzip
import json
import math
import os
import random
import sys
import time
import urllib.request
from datetime import datetime, timezone

API = "https://api.iwara.tv"
HEADERS = {
    "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
                  "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
    "Accept": "application/json, text/plain, */*",
    "Origin": "https://www.iwara.tv",
    "Referer": "https://www.iwara.tv/",
}


def fetch(page, limit=50):
    url = f"{API}/videos?limit={limit}&sort=date&page={page}"
    for attempt in range(4):
        try:
            req = urllib.request.Request(url, headers=HEADERS)
            with urllib.request.urlopen(req, timeout=30) as r:
                return json.loads(r.read().decode("utf-8"))
        except Exception as e:
            print(f"[warn] page {page} try {attempt + 1}: {e}", file=sys.stderr)
            time.sleep(2 + attempt * 3)
    return None


def slim(it):
    """只保留 App 渲染和打分需要的字段，保持与 /videos 列表项结构一致"""
    u = it.get("user") or {}
    f = it.get("file") or {}
    return {
        "id": it.get("id"),
        "title": it.get("title") or "",
        "createdAt": it.get("createdAt") or "",
        "numLikes": it.get("numLikes") or 0,
        "numViews": it.get("numViews") or 0,
        "user": {"name": u.get("name") or ""},
        "file": ({"id": f.get("id")} if f.get("id") else None),
        "tags": [{"id": t.get("id")} for t in (it.get("tags") or []) if t.get("id")],
    }


def load(gz_path):
    items = {}
    meta = {"cursor": 0, "fullDone": False, "updated": 0}
    if os.path.exists(gz_path) and os.path.getsize(gz_path) > 0:
        try:
            with gzip.open(gz_path, "rt", encoding="utf-8") as f:
                data = json.load(f)
            for it in data.get("items", []):
                if it.get("id"):
                    items[it["id"]] = it
            meta.update(data.get("meta", {}))
        except Exception as e:
            print("load index fail:", e, file=sys.stderr)
    return items, meta


def save(gz_path, items, meta):
    meta["updated"] = int(time.time())
    tmp = gz_path + ".tmp"
    with gzip.open(tmp, "wt", encoding="utf-8") as f:
        json.dump({"meta": meta, "items": list(items.values())}, f,
                  ensure_ascii=False, separators=(",", ":"))
    os.replace(tmp, gz_path)


def score(it, now):
    try:
        ts = datetime.strptime(it["createdAt"][:19], "%Y-%m-%dT%H:%M:%S") \
            .replace(tzinfo=timezone.utc).timestamp()
    except Exception:
        ts = now
    days = max(0.0, (now - ts) / 86400.0)
    F = 0.30 + 0.70 * math.exp(-days / 90.0)
    P = min(1.0, math.log10(1 + max(0, it.get("numViews") or 0)) / 6.0)
    L = min(1.0, math.log10(1 + max(0, it.get("numLikes") or 0)) / 5.0)
    return 0.35 * F + 0.35 * P + 0.30 * L


def build_pool(items, meta, pool_path, top_n=8000, rand_n=4000):
    now = time.time()
    scored = [(score(it, now), it) for it in items.values()]
    scored.sort(key=lambda x: -x[0])
    top = [it for _, it in scored[:top_n]]
    rest = [it for _, it in scored[top_n:]]
    random.shuffle(rest)
    pool = top + rest[:rand_n]
    with gzip.open(pool_path, "wt", encoding="utf-8") as f:
        json.dump({"updated": meta["updated"], "items": pool}, f,
                  ensure_ascii=False, separators=(",", ":"))
    return len(pool)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--mode", choices=["auto", "incremental", "full"], default="auto")
    ap.add_argument("--max-pages", type=int, default=800)
    ap.add_argument("--sleep", type=float, default=1.2)
    ap.add_argument("--dir", default="state")
    args = ap.parse_args()

    os.makedirs(args.dir, exist_ok=True)
    gz_path = os.path.join(args.dir, "index.json.gz")
    pool_path = os.path.join(args.dir, "pool.json.gz")
    items, meta = load(gz_path)

    mode = args.mode
    if mode == "auto":
        mode = "incremental" if meta.get("fullDone") else "full"
    print(f"index size {len(items)} mode={mode} cursor={meta.get('cursor')} "
          f"fullDone={meta.get('fullDone')}", flush=True)

    max_ts = ""
    if mode == "incremental":
        for it in items.values():
            c = it.get("createdAt") or ""
            if c > max_ts:
                max_ts = c

    page = meta.get("cursor", 0) if mode == "full" else 0
    added = 0
    pages = 0
    empty = False
    while pages < args.max_pages:
        data = fetch(page)
        if data is None:
            print(f"[warn] fetch failed at page {page}, stop", file=sys.stderr)
            break
        res = data.get("results") or []
        if not res:
            empty = True
            print(f"page {page} empty -> fullDone", flush=True)
            break
        stop = False
        for it in res:
            s = slim(it)
            if not s.get("id"):
                continue
            if mode == "incremental" and max_ts and s.get("createdAt", "") <= max_ts:
                stop = True
            if s["id"] not in items:
                added += 1
            items[s["id"]] = s
        pages += 1
        page += 1
        if pages % 20 == 0:
            print(f"  page {page} added {added} total {len(items)}", flush=True)
        if mode == "incremental" and stop:
            break
        time.sleep(args.sleep)

    meta["cursor"] = page
    if mode == "full":
        meta["fullDone"] = empty
    save(gz_path, items, meta)
    n_pool = build_pool(items, meta, pool_path)
    print(f"done: total {len(items)} added {added} pages {pages} "
          f"fullDone {meta.get('fullDone')} pool {n_pool}", flush=True)


if __name__ == "__main__":
    main()
