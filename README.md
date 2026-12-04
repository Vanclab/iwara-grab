# Iwara 扒片 (iwara-grab)

[![Release](https://img.shields.io/github/v/release/Vanclab/iwara-grab?label=release)](https://github.com/Vanclab/iwara-grab/releases/latest)
[![License](https://img.shields.io/github/license/Vanclab/iwara-grab?label=license)](LICENSE)
[![Stars](https://img.shields.io/github/stars/Vanclab/iwara-grab?label=stars)](https://github.com/Vanclab/iwara-grab/stargazers)
[![Downloads](https://img.shields.io/github/downloads/Vanclab/iwara-grab/total?label=downloads)](https://github.com/Vanclab/iwara-grab/releases)

[![Android](https://img.shields.io/badge/Android-6.0%2B-3DDC84?logo=android&logoColor=white)](#)
[![size](https://img.shields.io/badge/size-%3C100_KB-blue)](#)
[![Java](https://img.shields.io/badge/pure_Java-no_dependencies-orange)](#)
[![arch](https://img.shields.io/badge/CPU-any_arch-lightgrey)](#)
[![build](https://img.shields.io/badge/build-aapt2_%2B_dx-informational)](#)
[![DNS](https://img.shields.io/badge/DNS-pollution-bypassed-success)](#)
[![VPN](https://img.shields.io/badge/VPN-not_required-brightgreen)](#)
[![root](https://img.shields.io/badge/root-not_required-brightgreen)](#)

一个极其轻量的 Android 小工具（不到 200 KB）：粘贴 iwara.tv 链接就能下载或在线播放，**不用改 DNS、不用 root、不用代理**。

之所以做得出来，是因为它不信任系统的域名解析——App 自己直连 Cloudflare 边缘节点、自己完成 TLS，所以运营商级别的 DNS 污染对它无效。

> ⚠️ **18+ 内容**：本工具用于访问成人向内容站点。请确认你已成年，并遵守所在地法律。
>
> ⚠️ 仅供个人使用。下载内容请勿传播；尊重原作者与平台条款。

---

## 两个版本，按需选择

本仓库同时维护两条产品线，功能核心一样（下载、播放、搜索、排行），差别只在「账号」：

| | **无登录版**（推荐给没有 iwara 账号的人） | **登录版**（推荐给有 iwara 账号的人） |
|---|---|---|
| 登录 | 不需要，也没有登录入口 | 用邮箱密码登录（只换 token，不存密码） |
| 收藏 / 点赞 | **只保存在本机**，换设备或重装后不保留 | 同步到你的 iwara 账号 |
| 关注作者 | **只保存在本机** | 同步到账号 |
| 私有 / 隐藏视频 | 看不到 | 登录后可看 |
| 适合 | 只想下载、只想本地收藏 | 有自己的收藏夹、关注列表 |

- **无登录版**：下载 [`no-login` 分支的 Release](https://github.com/Vanclab/iwara-grab/releases/latest)（当前 Latest 就是它）
- **登录版**：见 [`login-dev` 分支](https://github.com/Vanclab/iwara-grab/tree/login-dev) 下的预发布 Release

**两条线共用同一份界面代码。** 账号能力抽成了 `AccountProvider` 接口：

```
src/com/eni/iwara/AccountProvider.java        接口
variants/AccountProviderNoLogin.java          无登录实现
variants/AccountProviderLogin.java            登录实现
```

`build.sh` 会把对应实现复制成 `src/com/eni/iwara/AccountProviderImpl.java` 再编译：

```bash
./build.sh          # 无登录版
./build.sh login    # 登录版
```

所以同步两个分支时，通用功能只改 `MainActivity`，账号功能只改变体文件，冲突面很小。


> 两个版本的包名相同、签名相同，**可以互相覆盖安装**，但无登录版的本地收藏不会带到登录版里。

---

## 功能

- **下载**：粘贴链接 → 选画质 → 存到 `Download/Idownload/`（可在设置里改），自动扫进相册
- **在线播放**：内置本地转发（127.0.0.1），播放器只连本地地址，出站由 App 走自己的 TLS 通道
- **画质选择**：Source（原画）/ 540 / 360，按钮右段可直接切换；所选档位不存在时自动降一档
- **断点续传**：下载中断后再点一次，从断点接着走（`.part` 文件落盘，完成才改名）
- **批量队列**：一次粘贴多个链接，自动去重排着下
- **下载通知**：通知栏实时显示进度
- **已下载列表**：自动抽取视频帧当封面，点一下播放，长按可删除/打开文件夹
- **设置页**：自定义下载目录（系统文件选择器）、缓存查看/清理、同时下载数（1–5）、版本更新检查
- **搜索页**：按标题关键词（`/search` 接口，相关性排序）/ Tag / 作者名 / 作者主页链接检索，结果分页（10 条/页，页数按接口返回的总数）
- **多选下载**：搜索结果长按进入多选，可全选当前页批量入队
- **封面加载**：连接复用（一条 TLS 连接连取多张）+ 按可见行按需加载，滚动到哪抓到哪
- **排行页**：热门 24 小时 / 热门 7 天 × 按点赞 / 按播放；榜单由 GitHub Actions 每 3 小时预计算，App 直接下载静态数据（秒开）；长按多选批量下载，底部「显示更多」按需续抓
- **播放器**：横屏视频竖屏居中、旋转画面、播放中切换画质（续播不丢进度）
- **应用内更新**：直接下载 Release 里的 APK 并拉起系统安装器，不用跳浏览器
- **播放器**：TextureView 渲染，旋转即切换系统横屏；长按 3 倍速（有提示）、左右滑动调进度、倍速/画质弹窗随画面旋转
- **在线缓存**：边播边存盘，保留最近 3 部，拖动已缓存区间即时定位
- **Tags**：播放页显示作品标签（分类/角色/来源/普通按类型淡色区分），点一下跳到搜索页直接搜该标签
- **夜间模式**：顶栏一键切换，原地换色不重载，播放不中断
- **多节点容错**：启动时用 DoH（`doh.pub`）拿真实 IP，失败回退内置节点池
- **端口回退**：443 → 2053 → 8443，应对只封部分端口的网络

## 安装

在 [Releases](https://github.com/Vanclab/iwara-grab/releases) 里下载最新 APK 直接安装（无登录版为 Latest）。

- 自签证书，安装时需要允许「未知来源」
- 最低 Android 6.0（API 23），targetSdk 29
- 纯 Java，无 native 库，不区分 CPU 架构

## 构建

不需要 Gradle。本仓库用最原始的工具链，依赖只有 Android SDK 的 `aapt2`、`dx`、`apksigner`、`zipalign` 与 JDK 8+。

```sh
./build.sh
```

脚本会依次执行：`aapt2 compile` → `aapt2 link` → `javac` → `dx` → 打包 → `zipalign` → `apksigner`，产物在 `iwara-grab.apk`。

首次构建会自动生成签名用的 `eni.keystore`（口令 `enipass`）——**自己发布请换成你自己的密钥**。

## 原理（为什么能绕过 DNS 污染）

1. **直连 IP**：iwara 全站在 Cloudflare 后面。App 不查 DNS，直接把域名映射到 Cloudflare 边缘 IP，TLS 握手里的 SNI 照写真实域名。
2. **DoH 动态解析**：启动时向 `doh.pub` 查一次真实 IP，拿到后替换内置节点池；查不到就用内置的 7 个节点兜底。
3. **握手纳入重试**：TCP 连上后立刻做 TLS 握手，握手失败（证书不对/被重置）就换下一个节点，不会把流量交给可疑 IP。
4. **手写 HTTP/1.1**：没有引入 OkHttp 等任何依赖，自己处理 301/302、`Transfer-Encoding: chunked`、`Content-Encoding: gzip`、`Range`。
5. **本地转发**：在线播放时在 `127.0.0.1` 起一个最小 HTTP 服务，把 `Range` 请求原样转给上游并把结果流式吐回，播放器全程只见本地地址。
6. **图床绕过**：`files.iwara.tv` 在部分网络被按 SNI 阻断，App 用 `api.iwara.tv` 的服务器名完成握手、请求头仍写 `Host: files.iwara.tv`，封面照常可取。

## 已知限制

- 校园网 / 企业网如果按 **SNI 域名**做拦截，本工具无法绕过（这不是 IP 封锁，换节点也没用）
- 不支持字幕、投屏
- 自签证书，无法通过应用商店更新

## English

**iwara-grab** is a tiny Android client for downloading and streaming videos from iwara.tv — **no VPN, no root, no system DNS change**. The APK is under 200 KB and contains no third-party libraries.

It works because it never trusts the system resolver: the app connects straight to Cloudflare edge IPs, performs TLS itself with the real SNI, and hand-rolls HTTP/1.1 (including chunked transfer, gzip and Range requests). DNS poisoning therefore has nothing to poison.

> ⚠️ **Adult content.** This tool accesses an 18+ video site. Make sure you are of legal age and comply with your local laws.
>
> ⚠️ **Personal use only.** Do not redistribute downloaded material; respect the creators and the platform's terms.

### Features

- **Download** — paste a link, pick a quality (`Source / 540 / 360`), files land in `Download/Idownload/` (configurable) and are indexed by the gallery.
- **Resumable** — writes to a `.part` file; interrupted downloads continue from where they stopped.
- **Queue** — paste several links at once; downloads run concurrently (default 3, adjustable 1–5).
- **Streaming** — a local `127.0.0.1` proxy feeds the player, so playback bypasses the poisoned DNS too. Quality can be switched while playing without losing progress.
- **Search & ranking** — browse by title, tag, author name or profile URL; the ranking page shows trending 24 h / 7 d lists sorted by likes or views, precomputed every three hours by GitHub Actions and shipped as static data.
- **Notifications**, per-frame thumbnails, custom download directory, cache management, in-app update check against GitHub Releases.

### Install

Grab the latest APK from [Releases](https://github.com/Vanclab/iwara-grab/releases/latest) and sideload it. The APK is self-signed, so you will have to allow installation from unknown sources.

- Android 6.0+ (API 23), targetSdk 29
- Pure Java, no native libraries — works on any CPU architecture

### Build

No Gradle required. You only need the Android SDK's `aapt2`, `dx`, `apksigner`, `zipalign` and a JDK:

```sh
./build.sh
```

The script runs `aapt2 compile` → `aapt2 link` → `javac` → `dx` → package → `zipalign` → `apksigner`. A keystore (`eni.keystore`, password `enipass`) is generated on first build — **replace it with your own key before publishing anything**.

### How it defeats DNS poisoning

1. Resolve the real IPs via DNS-over-HTTPS (`doh.pub`) at startup; fall back to seven built-in Cloudflare edge IPs.
2. Connect to the IP directly and run the TLS handshake with the genuine SNI — certificate validation still applies.
3. Try `443 → 2053 → 8443` and every edge IP until one completes the handshake.
4. Parse HTTP/1.1 by hand: redirects, `Transfer-Encoding: chunked`, `Content-Encoding: gzip`, `Range`.
5. For streaming, serve the upstream bytes through a minimal local HTTP server so the player only ever talks to `127.0.0.1`.
6. Thumbnails sit behind SNI filtering on some networks; the app completes the handshake with `api.iwara.tv`'s name while sending `Host: files.iwara.tv`, which Cloudflare routes correctly.

### Known limitations

- Cannot bypass **SNI-based** blocking (e.g. a campus network filtering `pixiv.net`). That is a different layer and requires a tunnel.
- No subtitles or casting.
- Self-signed certificate: no store updates, sideload only.

## 更新日志

见 [CHANGELOG.md](CHANGELOG.md)。

## License

MIT，见 [LICENSE](LICENSE)。
