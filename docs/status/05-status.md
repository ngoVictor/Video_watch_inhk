# 当前基线

2026-11-13 用户明确采用整合央视频与32位兼容的0.6.1-alpha/22作为新开发基线；本地main已从5fd15d5快进合并codex/armv7-provider（20604cf），原开发分支保留。央视频、ARMv7/x86及原64位支持、XMLTV、按频道选源/偏爱和自动回退全部保留；盒子起播慢与偶发卡顿仍是已知限制，暂停该性能专项，后续重点转向既有普通直播源的扩充。此次只有分支整合和状态记录，运行代码沿用已验证版本；App工具Python18与文档检查重新通过，既有core/Android单测、Lint、APK及MuMu证据继续适用，未重新构建或开展实机测试。不推送GitHub，不发布新版，不改公开更新清单或正式频道目录；其切换另行安排。

2026-11-13 用户要求暂停本轮后续开发及性能优化，保留现有分支与安装包。0.6.1-alpha/22 已由用户在32位盒子复测：央视频可以起播，但加载时间过长，播放后偶尔停顿或卡顿，家庭观看性能尚未通过验收。该反馈更新了此前“目标盒子待复测”的状态；MuMu的成功不代表ARM盒子性能达标。尚未取得盒子上各阶段耗时或持续处理吞吐数据，未实施新的性能优化。已完成的XMLTV、混合来源、按频道选源/偏爱与自动回退保留；正式目录、公开更新清单与线上版本未变。功能代码基线7dbe0b1，本次仅补状态记录。

2026-11-13 [32位盒子适配与失败反馈](../reviews/2026-11-13-armv7-provider.md)已完成本地实现，0.6.1-alpha/22：用户照片确认系统仅armeabi-v7a/armeabi，原64位央视频模块未加载。新增ARMv7/x86解释器模块，64位路径保留；选源列表显示连接/播放/上次失败，模块缺失不再冒充超时。core40、Android JVM两变体各119、工具Python18、Lint Debug0/17及Release0/9、Debug/测试/原签名Release通过。MuMu强制32位：模块缺失回退4断言、真实央视频选源11断言、重启偏爱3断言通过，1080p/AAC持续推进。ARMv7仅编译，目标盒子新包仍待复测，未由Agent操作家庭设备；正式目录和线上版本保持。

2026-11-12 [主App混合来源与按频道偏爱](../reviews/2026-11-12-mixed-sources-and-preferences.md)已完成本地开发：v2目录、设备内央视频、XMLTV主节目单、临时选源/持久偏爱及原自动换源。core40、Android Debug/Release JVM各117、工具Python18；Debug Lint0错误/17警告、Release0/9，Debug/测试/原签名Release通过。MuMu主App11项选源与3项跨进程偏爱断言通过，真实1080p/AAC与8秒推进成功；候选目录整包启动通过。arm64仅编译、UBOX9实际ABI/家庭长时未测，32位央视频模块未提供。线上仍0.5.0/20、正式目录未切换；自动审批要求先批准具体来源生产发布，候选包已就绪。上游模块公开分发授权尚待确认，当前仅本地验证。

2026-11-12 [Android内置取流与混合来源原型](../reviews/2026-11-12-ondevice-mixed-demo.md)完成，分支codex/ondevice-mixed-demo，开工3cbc591、规范检查点95a0ca2。新v2实验目录支持同频道http/yangshipin独立自动择源；按稳定来源配置匹配偏好，45秒可取消准备，JNI只监听Android本机且随会话释放。MuMu无ADB reverse/电脑媒体服务，两轮CCTV-1真实1080p/AAC及8秒推进成功，最终24项设备断言通过；反向换线使用独立离线样本故障注入。core35/Android114、Lint0错误/16警告，实验/测试APK及普通Debug构建通过。arm64仅编译，32位未提供；正式目录和线上App未改，未操作家庭盒子。用户试用不再需要保持电脑转流窗口。

2026-11-12 [全量外部目录Debug实验](../reviews/2026-11-12-xmltv-full-demo.md)完成，基于5e53015在codex/ysp-full-demo。实验上限100台，支持部分节目单映射并为无映射频道清空旧节目，直播独立可用；普通目录/播放引擎/回看/Release入口未变。core32、Android JVM111、Lint0错误/16警告，Debug及测试APK通过。Android35模拟器62条外部目录逐项观测，58个有源条目全部音画及后续8秒推进成功、4个空源禁播；7项契约断言通过。APK内置频道0，未加入私人配置或发布线上App，未操作家庭设备或宣称长时稳定。

2026-11-12 [XMLTV→直播衔接 demo](../reviews/2026-11-12-xmltv-live-demo.md)完成，基于af02a7d创建codex/xmltv-live-demo。Debug界面按稳定channelId使用外部目录的既有sources，支持直播按钮、当前节目回调、返回释放与前后台恢复；无源频道明确禁播。项目模拟器12项直播及309项节目单检查通过，两个有线路的真实频道短时音画成功；core32/Android109、Lint0错误/16警告、Debug APK与文档检查通过。需重新导入新版含sources目录；未扩展回看、修改正式数据、推送发布或操作家庭设备。

2026-11-03 本地 [XMLTV 节目单 demo](../reviews/2026-11-03-xmltv-demo.md)完成，位于 codex/xmltv-demo 分支。独立 Debug 包从外部 JSON 取得来源/映射，支持 XML/gzip、会话快照、在线刷新和现有节目单展示；真实三频道103条节目逐项对照及318项模拟器断言通过，Android在线成功。core32/Android109、Lint0错误/15警告、Debug APK和文档检查通过。未扩展回看、改变正式 provider 路由或发布；线上版本与家庭设备均未变。试用见[说明](../usage/02-xmltv-demo.md)。

线上版本为 [0.5.0-alpha / 20](https://github.com/ngoVictor/Video_watch_inhk/releases/tag/v0.5.0-alpha)，应用源码标签6c1e940，包名 hk.jiakan.tv，原签名保持。公开 APK SHA-256：c33f197a51107e41edbf8182351d92fa4ad2e19b8a587c2febeb96f57f54fc32。公开发行不带频道或凭据；完整依赖源码分卷附在 Release。

此前拆分基线整改仅修改源码打包工具并整理规范和使用文档，没有修改 Android/core 运行代码，没有重发 APK 或更新线上清单。修复内容：公开源码包拒绝非空内置频道和 .private 目录；与 APK 使用相同目录检查。旧 APK 的播放和频道数据不受影响。

私用配置、签名与家庭安装包留在本仓库忽略目录。首次迁移采用 U 盘覆盖安装；以后软件和频道独立更新。没有家庭实机或长时观看验证。

验证和清理结果见 [本次审查](../reviews/2026-11-03-baseline.md)。

拆分基线回归：频道Python74、App工具Python18、core32/Android Debug97通过，Lint0错误/9警告，Debug构建及两仓文档检查通过。线上仍为0.5.0；该基线检查仅工具和文档整改。
