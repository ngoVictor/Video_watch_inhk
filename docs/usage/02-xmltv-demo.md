# 本地 XMLTV demo 试用

这是可选 Debug 实验，验证外部频道映射、通用节目单及既有频道直播；不新增回看，不影响正式应用的目录或收藏。独立包名为 hk.jiakan.tv.xmltvdemo。

## 构建与启动

配置现有 JDK/Android SDK 后，在本仓库执行：

```powershell
.\gradlew.bat -PxmltvDemo=true :app:assembleDebug
```

产物为 app/build/outputs/apk/debug/app-debug.apk。仅显式属性值 true 开启 demo，普通 Debug 仍启动原应用；Release 不含实验 Activity。无实际频道或来源内置于 APK。

## 文件导入

1. 从频道生产端取得隔离导出的 channels.json；可另取 snapshot.xml 作为对照。文件传入自己安排的 Android 测试设备或本机模拟器可浏览目录。
2. 安装独立 APK，打开“XMLTV 节目单 Demo”，点“导入目录 JSON”选择 channels.json。
3. 点“在线刷新”验证 Android 真实下载，或点“导入 XML 快照”验证已有数据；界面区分在线与导入快照。
4. 切换频道和今天/明天，检查节目标题、香港时间及数量。点“节目单界面”验证既有遥控器节目单适配。
5. 使用生产端 --include-live 导出的新版 channels.json 时，可点“看本频道直播”；点当前正在播出的节目也会进入该频道直播。过去和未来节目不会回放。返回键或“返回节目单”停止播放器并回到列表，后台停止、回前台在直播面板内恢复。
6. 在线下载失败时保留本次会话的有效快照，并显示旧缓存状态。重新启动需重新导入；这是会话缓存 demo，尚未接入正式目录管理或后台更新。

实验 JSON 契约见[规范](../specification/04-xmltv-demo.md)。导入文件不应加入公开仓库；媒体 sources 可为空，本 demo 不依据节目单创建直播地址或回看资格。

全量实验版支持最多100个外部频道，节目单可只映射其中一部分。界面会显示频道总数与映射数；未映射频道提示“暂无节目单映射”，有sources时仍可直接看直播。失败频道保留空sources，不混入其他台地址。使用匹配版本的实验APK和导入文件，先导入随包XML快照即可独立于在线节目单测试播放。

首轮节目单版 channels.json 的 sources 全为空：只更新 APK 仍无法播放，需要重新导入带现有 sources 的文件。没有线路的频道显示“暂无直播线路”；节目单在线成功不表示该频道有可用视频地址。

## 撤回

App 首轮实验提交 af02a7d 在 codex/xmltv-demo 分支；直播衔接基于该提交另建 codex/xmltv-live-demo。先保存新产生的用户改动，再切回首轮分支或原 main 分支即可离开相应实验；独立包可单独卸载，正式包不受影响。不要对工作区执行整个目录重置或清理。
