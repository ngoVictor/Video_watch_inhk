# 构建与发行

标准构建见根 README。公开构建默认 0.6.0-alpha / 21，可用 appVersionCode/appVersionName 覆盖。私用构建需显式传 -PprivateCatalogDir=<绝对路径>，该目录提供 channels.json、catalog-config.json（catalogUrl 字段）及 private-update-token.txt；路径、内容、产物均不得提交或公开。普通公开构建不读取这些文件。

保留包名 hk.jiakan.tv。自建发行者使用自己的签名密钥；原作者家庭覆盖安装使用既有原签名。签名由 JIAKAN_KEYSTORE / JIAKAN_STORE_PASSWORD 环境变量输入，绝不入 Git。`scripts/release.ps1` 为原作者本地发行助手，普通开发构建不需要它。

公共 APK 使用 App 仓库 Releases；发布工具检查 APK 没有私人资产/非空频道，上传 APK 后再生成 publishing/update.json。私用 APK 通过 U 盘交付，禁止上传公开 Release；之后可安装同签名公开更新，已保存在设备上的目录配置、凭据和缓存保留。用户改成自己的更新服务器时应继续使用同一签名。

Python 工具：`python -m unittest discover -s scripts/tests`、`python scripts/check-docs.py`。源码打包工具需要将 publishing/audio-dependency-sources.json 所列未修改第三方源码置于 artifacts/source-dependencies 并核对散列，以履行分发对应源码要求。

本仓库不包含频道发现、检测和维护任务；协议兼容的目录更新无需重新构建 APK。当前目录来源切换仍遵循契约中 revision 限制。

0.6 的混合来源构建需额外编译设备内央视频模块。先取得 `publishing/yangshipin-runtime-sources.json` 固定的上游提交，再执行：

```powershell
python scripts/build-provider.py --upstream-dir <上游源码绝对路径> --work-dir <忽略的构建目录> --ndk <NDK目录>
./gradlew.bat -PproviderNativeDir=<构建目录>/jniLibs :core:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

脚本核对上游逐文件散列，默认构建 arm64-v8a 与 x86_64；Rust/NDK 版本见固定清单。上游实现和资源只进入指定忽略目录，不把私人频道或第三方源码隐式复制进公开仓库。省略 providerNativeDir 时仍可构建直接播放版本，央视频来源会明确失败并自动尝试其余线路。维护页显示设备实际 ABI 和模块加载结果；64 位 CPU 不代表 Android 系统一定支持 arm64，UBOX9 尚未实机确认。当前上游快照没有 LICENSE 文件；带模块的 APK 仅用于本地验证，公开分发还需确认上游及所附资源的授权。

本地主界面验收可加 `-PlocalIntegration=true`，生成独立包名 hk.jiakan.tv.localtest，不替换家庭安装。`scripts/release.ps1 -ProviderNativeDir <jniLibs绝对路径>` 支持相同模块输入。Release 检查与签名 APK 构建不等于上传发布；线上清单仍单独维护。v2 App 不读取 v1 目录，正式切换需同时准备两仓产物。

公开源码包也检查内置频道为空，拒绝 .private 与私用配置。`github-release.py --dry-run` 只预览元数据、不执行上传，不能替代正式发布检查。0.5.0 完整源码已分卷发布，可从 Release 下载 restore-source.py 自动下载并校验还原。
