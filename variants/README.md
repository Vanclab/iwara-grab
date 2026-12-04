# 两种构建的账号层

`MainActivity` 只通过 `AccountProvider` 接口调用账号功能，具体实现放在
`src/com/eni/iwara/AccountProviderImpl.java`，由构建脚本按变体替换：

- `./build.sh`       → 无登录版（复制 `variants/AccountProviderNoLogin.java`）
- `./build.sh login` → 登录版（复制 `variants/AccountProviderLogin.java`）

## 日常更新怎么做

通用功能（搜索、排行、播放器、下载、标签、设置等）全部改在 `MainActivity.java`
或其他普通文件里，两边共用，合并时不会冲突。

账号相关只改这两个变体文件：

- 改无登录行为 → `variants/AccountProviderNoLogin.java`
- 改登录行为   → `variants/AccountProviderLogin.java`

接口方法在 `src/com/eni/iwara/AccountProvider.java`，新增账号能力时同时修改
接口和两份实现，然后两边都编译一次：

```
./build.sh && ./build.sh login
```

## 注意

- `./build.sh login` 会把登录实现复制进 src，构建完想继续用无登录版再跑一次 `./build.sh`。
- 版本号仍然在 `AndroidManifest.xml` 和 `build.sh` 两处改。
