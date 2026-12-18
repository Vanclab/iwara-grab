/**
 * iwara-grab 更新检查 Worker
 *
 *   GET /update?channel=stable      → 最新正式版信息（JSON）
 *   GET /update?channel=login       → 最新预发布版信息（JSON）
 *   GET /apk?channel=stable         → 302 到 APK 下载地址（Worker 代下，客户端只连这里）
 *   GET /health                     → 存活检查
 *
 * 意义：客户端不再直连 api.github.com / github.com（国内时通时不通），
 * 改由 Worker 去问 GitHub 并代下 APK。
 *
 * 绑定变量（可选）：
 *   GH_REPO   默认 Vanclab/iwara-grab
 *   GH_TOKEN  GitHub token，提高配额（不加也够用）
 */

const UA = "iwara-grab-update/1.0";

function json(obj, status = 200) {
  return new Response(JSON.stringify(obj), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "public, max-age=60",
      "Access-Control-Allow-Origin": "*",
    },
  });
}

function pickRelease(rels, channel) {
  const prerelease = channel === "login";
  for (const r of rels) {
    if (Boolean(r.prerelease) === prerelease && !r.draft) return r;
  }
  return null;
}

function findApk(rel) {
  const assets = rel.assets || [];
  for (const a of assets) {
    if (String(a.name || "").toLowerCase().endsWith(".apk")) {
      return { name: a.name, size: a.size, url: a.browser_download_url };
    }
  }
  return null;
}

async function fetchReleases(env) {
  const repo = env.GH_REPO || "Vanclab/iwara-grab";
  const headers = { "User-Agent": UA, "Accept": "application/vnd.github+json" };
  if (env.GH_TOKEN) headers["Authorization"] = `Bearer ${env.GH_TOKEN}`;
  const res = await fetch(`https://api.github.com/repos/${repo}/releases?per_page=30`, {
    headers,
    cf: { cacheTtl: 300, cacheEverything: true },
  });
  if (!res.ok) throw new Error("github " + res.status);
  return await res.json();
}

function apkProxyUrl(origin, tag) {
  return origin + "/apk?tag=" + encodeURIComponent(tag);
}

export default {
  async fetch(request, env, ctx) {
    const url = new URL(request.url);
    const path = url.pathname;

    if (path === "/" || path === "/health") {
      return json({ ok: true, service: "iwara-grab-update" });
    }

    if (path === "/update") {
      const channel = url.searchParams.get("channel") || "stable";
      let rels;
      try {
        rels = await fetchReleases(env);
      } catch (e) {
        return json({ error: String((e && e.message) || e) }, 502);
      }
      const rel = pickRelease(rels, channel);
      if (!rel) return json({ error: "no-release", channel }, 404);
      const apk = findApk(rel);
      return json({
        tag: rel.tag_name,
        name: rel.name || rel.tag_name,
        prerelease: !!rel.prerelease,
        html_url: rel.html_url,
        published_at: rel.published_at,
        apk_url: apk ? apkProxyUrl(url.origin, rel.tag_name) : null,
        apk_name: apk ? apk.name : null,
        apk_size: apk ? apk.size : 0,
      });
    }

    if (path === "/apk") {
      const tag = url.searchParams.get("tag") || "";
      let rels;
      try {
        rels = await fetchReleases(env);
      } catch (e) {
        return json({ error: String((e && e.message) || e) }, 502);
      }
      let rel = null;
      for (const r of rels) {
        if (tag && r.tag_name === tag) { rel = r; break; }
      }
      if (!rel) rel = pickRelease(rels, "stable");
      const apk = rel ? findApk(rel) : null;
      if (!apk) return json({ error: "no-apk", tag }, 404);
      return Response.redirect(apk.url, 302);
    }

    return json({ error: "not found" }, 404);
  },
};
