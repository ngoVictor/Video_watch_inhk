# 构建与发行

标准构建见根 README；当前本地main为开发基线，公开更新清单仍是0.5.0/20。公开构建默认 0.6.1-alpha / 22，可用 appVersionCode/appVersionName 覆盖。私用构建需显式传 -PprivateCatalogDir=<绝对路径>，该目录提供 channels.json、catalog-config.json（catalogUrl 字段）及 private-update-token.txt；路径、内容、产物均不得提交或公开。普通公开构建不读取这些文件。

保留包名 hk.jiakan.tv。自建发行者使用自己的签名密钥；原作者家庭覆盖安装使用既有原签名。签名由 JIAKAN_KEYSTORE / JIAKAN_STORE_PASSWORD 环境变量输入，绝不入 Git。`scripts/release.ps1` 为原作者本地发行助手，普通开发构建不需要它。

公共 APK 使用 App 仓库 Releases；发布工具检查 APK 没有私人资产/非空频道，上传 APK 后再生成 publishing/update.json。私用 APK 通过 U 盘交付，禁止上传公开 Release；之后可安装同签名公开更新，已保存在设备上的目录配置、凭据和缓存保留。用户改成自己的更新服务器时应继续使用同一签名。

Python 工具：`python -m unittest discover -s scripts/tests`、`python scripts/check-docs.py`。签名助手默认读取本仓库忽略目录.tools/signing，也可显式传-SigningDirectory；本机实际材料保留在父工作区，不能假定默认路径已安装。build.ps1在本仓库存在本地JDK时优先使用它，否则要求JAVA_HOME；未安装本仓库本地Gradle时使用wrapper。构建缓存可重建，不随源码提交。

源码打包工具需要将 publishing/audio-dependency-sources.json 所列未修改第三方源码置于 artifacts/source-dependencies 并核对散列，以履行分发对应源码要求。

本仓库不包含频道发现、检测和维护任务；协议兼容的目录更新无需重新构建 APK。当前目录来源切换仍遵循契约中 revision 限制。

0.6 的混合来源构建需额外编译设备内央视频模块。先取得 `publishing/yangshipin-runtime-sources.json` 固定的上游提交，再执行：

```powershell
python scripts/build-provider.py --upstream-dir <上游源码绝对路径> --work-dir <忽略的构建目录> --ndk <NDK目录> --abi armeabi-v7a --abi arm64-v8a --abi x86_64 --abi x86
./gradlew.bat -PproviderNativeDir=<构建目录>/jniLibs :core:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

脚本核对上游逐文件散列，需要Rust 1.98.0及相应Android目标和Android NDK；本地已验证NDK 27.2.12479018。不传--abi时默认构建armeabi-v7a、arm64-v8a、x86_64；只传--abi x86就仅构建x86，覆盖默认列表。上例显式列出四种ABI，才包含32位模拟器路径。64位保留Wasmtime，32位使用固定Wasmi解释器，由wasmi_adaptation.py适配构建副本API；依赖见固定清单和Cargo.lock。`--target-dir`可将Cargo缓存放到空间充足的磁盘。上游实现和资源只进入显式构建目录，不把私人频道或第三方源码隐式复制进公开仓库。省略providerNativeDir仍可构建直接播放版本，模块缺失会明确提示并自动回退。用户盒子实际系统已确认仅armeabi-v7a/armeabi；32位x86 Android取流/解码通过；用户ARM盒子已能播放，但起播慢并偶有卡顿，家庭性能验收未通过，相关优化暂缓。维护页显示实际ABI与模块状态。当前上游快照没有LICENSE；带模块APK仅用于本地验证，公开分发仍需确认上游及资源授权。

本地主界面验收可加 `-PlocalIntegration=true`，生成独立包名 hk.jiakan.tv.localtest，不替换家庭安装。`scripts/release.ps1 -ProviderNativeDir <jniLibs绝对路径>` 支持相同模块输入。Release 检查与签名 APK 构建不等于上传发布；线上清单仍单独维护。v2 App 不读取 v1 目录，正式切换需同时准备两仓产物。

公开源码包也检查内置频道为空，拒绝 .private 与私用配置。`github-release.py --dry-run` 只预览元数据、不执行上传，不能替代正式发布检查。0.5.0 完整源码已分卷发布，可从 Release 下载 restore-source.py 自动下载并校验还原。
