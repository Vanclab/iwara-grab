# Iwara 扒片 (iwara-grab)

一个 21–33 KB 的 Android 小工具：粘贴 iwara.tv 链接就能下载或在线播放，**不用改 DNS、不用 root、不用代理**。

之所以做得出来，是因为它不信任系统的域名解析——App 自己直连 Cloudflare 边缘节点、自己完成 TLS，所以运营商级别的 DNS 污染对它无效。

> ⚠️ **18+ 内容**：本工具用于访问成人向内容站点。请确认你已成年，并遵守所在地法律。
>
> ⚠️ 仅供个人使用。下载内容请勿传播；尊重原作者与平台条款。

---

## 功能

- **下载**：粘贴链接 → 选画质 → 存到 `Download/DSH-Go/`，自动扫进相册
- **在线播放**：内置本地转发（127.0.0.1），播放器只连本地地址，出站由 App 走自己的 TLS 通道
- **画质选择**：Source（原画）/ 540 / 360，按钮右段可直接切换；所选档位不存在时自动降一档
- **已下载列表**：自动抽取视频帧当封面，点一下播放，长按可删除/打开文件夹
- **多节点容错**：启动时用 DoH（`doh.pub`）拿真实 IP，失败回退内置节点池
- **端口回退**：443 → 2053 → 8443，应对只封部分端口的网络

## 安装

下载 [release/iwara-grab-2.4.apk](release/iwara-grab-2.4.apk) 直接安装。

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

## 已知限制

- 校园网 / 企业网如果按 **SNI 域名**做拦截，本工具无法绕过（这不是 IP 封锁，换节点也没用）
- 不支持倍速、字幕、投屏
- 自签证书，无法通过应用商店更新

## License

MIT，见 [LICENSE](LICENSE)。
