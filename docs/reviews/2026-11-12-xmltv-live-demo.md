# 节目单到既有频道直播 demo

> 历史记录：正文中的版本、数量、端口和验证结论属于所列日期。现状以[当前状态](../status/05-status.md)为准；旧本地产物可能已清理，不作为当前启动步骤。

用户确认将既有视频源接入首轮 XMLTV demo。实现位于 codex/xmltv-live-demo，基于原提交af02a7d；通过外部目录的稳定 channelId 选择节目单和直播，不内置来源。

## 实现

Debug Activity 增加直播按钮及播放器面板，当前节目回调使用同一频道的 sources，复用现有 PlaybackController/Media3。没有直播地址时明确提示；旧节目单JSON仍可导入。返回释放播放器，后台停止，直播面板回前台恢复；导入有效新配置先停止旧播放。不修改 core、普通 provider 路由、回看或正式更新。

## 验证

- core32、Android JVM109通过；Debug Lint0错误/16警告；APK与测试APK构建通过。
- 项目 Android30 模拟器12项直播断言通过：合成信号首帧与音频、404后换线、前后台、返回释放、无源禁播，以及原 ProgrammeDialog 当前节目的频道路由。
- 原节目单流程309项断言通过，外部真实快照100条记录的标题和UTC起止逐条一致，Android在线刷新成功。
- 三个外部映射频道中两个具有既有线路的频道都取得短时视频帧与音频输出；另一个没有线路，未补造地址。实际源与截图只留私有/本地材料。
- 普通发布包和正式数据未更新，没有操作家庭盒子；这里是项目模拟器结果，未声称 MuMu 或香港长时验收。

试用见[使用说明](../development/07-isolated-testing.md)。需同时替换新版APK及带sources的channels.json；只替换APK不能让旧空源目录播放。原codex/xmltv-demo及af02a7d保留作回退。
