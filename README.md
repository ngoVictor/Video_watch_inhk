# 家看电视

免费、简体中文的 Android 电视直播客户端，支持遥控器、分类、收藏、自动恢复、节目单及既有官方回看。公开构建不带频道或访问凭据，需要在维护页配置 HTTPS JSON 目录。

`main` 开发基线为 **0.6.1-alpha / 22**：支持 v2 混合来源目录、设备内央视频、XMLTV 节目单、按频道选源和持久偏爱。本次同步源码与文档，公开APK更新清单仍为 **0.5.0-alpha / 20**，不创建0.6.1 Release。v2 客户端不读取旧 v1 目录，升级时需要配套目录。

央视频是可选原生模块，普通构建仅有直接播放路径。带模块的本地包支持 ARM 32/64 位及 x86/x86_64；用户的32位盒子已能播放，但起播慢且偶有卡顿，性能优化暂缓。XMLTV只补节目单，不新增回看。

配置 JDK 17、Android SDK 35 / build-tools 35.0.0，以及 JAVA_HOME 和 ANDROID_HOME（或 local.properties 中的 sdk.dir），执行：

```powershell
.\gradlew.bat :core:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

Linux/macOS 使用 `sh ./gradlew`。标准构建不依赖私人频道仓库、原作者签名或父工作区工具；完整央视频构建另见下文。

- [操作与节目单](docs/usage/01-operation.md) · [按频道选源](docs/usage/03-source-selection.md)
- [制作自己的频道清单](docs/usage/04-create-catalog.md)：仅讲方法和虚构示例，不提供现成直播源、实际清单或私人目录。
- [构建、原生模块与发行](docs/development/06-build-and-release.md)
- [目录协议](docs/specification/03-data-contracts.md) · [当前状态](docs/status/05-status.md) · [全部文档](docs/README.md)

自有代码依 LICENSE；第三方许可见 app/src/main/assets/licenses，音频依赖固定源码清单见 publishing/audio-dependency-sources.json。上游央视频模块及资源的公开分发授权尚未确认，当前带模块APK仅作本地验证。

本仓库只维护App及其构建、更新、协议与使用说明。频道搜集、质量审查、实际清单和黑白名单由目录维护者独立负责，不进入公开App仓库。
