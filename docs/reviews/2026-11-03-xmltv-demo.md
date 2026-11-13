# XMLTV 本地 demo 验证

> 历史记录：正文中的版本、数量、端口和验证结论属于所列日期。现状以[当前状态](../status/05-status.md)为准；旧本地产物可能已清理，不作为当前启动步骤。

实现范围见[规范](../specification/04-xmltv.md)，试用步骤见[使用说明](../development/07-isolated-testing.md)。实验基于 5fd15d5，在本地 codex/xmltv-demo 分支；没有发布、推送或操作家庭设备。

## 结果

- 外部生产端的三频道 JSON 与真实 XMLTV 快照在 Android 上解析，当日 103 条记录逐条对照标题、UTC 起止时间和无回看资格，全部一致。
- 项目 Android 30 模拟器 jiakan_tv 通过 318 项断言，覆盖实际文件导入返回路径、频道切换、无效导入保留、缓存回退、在线按钮和既有 ProgrammeDialog。
- 真实在线按钮成功下载并显示所选频道节目；导入快照与在线来源各自显示，不混淆证据。
- core 32/32，Android JVM 109/109，其中新增 XMLTV 12 项。Debug Lint 0 错误/15 警告，APK 和测试 APK 构建成功。
- Release 编译、LintVital 与合并 Manifest 检查通过，只有启用的 MainActivity；完整 packageRelease 因未提供正式 signing storeFile 未完成，未使用或改动正式签名。
- Demo APK 内置目录为空，没有实际来源、私人映射、token 或 XML 数据；独立包名 hk.jiakan.tv.xmltvdemo。Release 没有 Debug demo Activity。

真实数据、来源声明和截图保留在私有/本地交付材料，公开仓库只保存通用解析器、契约、合成单测与接收外部文件的测试代码。

## 限制与撤回

本轮只验证一个来源、三个显式映射频道；节目内容准确性和香港家庭网络未验收。会话快照在退出后不承诺保留；正式目录、普通 ProgrammeGuide 路由、后台更新和回看没有接入实验。

切回原 main 分支可离开 demo 代码；独立包可单独卸载。先保存用户后续改动，不执行整个工作区重置。原线上版本保持 0.5.0-alpha / 20。
