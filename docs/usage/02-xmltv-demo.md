# 本地 XMLTV demo 试用

这是可选 Debug 实验，验证外部频道映射与通用节目单；不播放视频，不新增回看，不影响正式应用的目录或收藏。独立包名为 hk.jiakan.tv.xmltvdemo。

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
4. 切换频道和今天/明天，检查节目标题、香港时间及数量。点“现有节目单界面”验证既有遥控器节目单适配。
5. 在线下载失败时保留本次会话的有效快照，并显示旧缓存状态。重新启动需重新导入；这是会话缓存 demo，尚未接入正式目录管理或后台更新。

实验 JSON 契约见[规范](../specification/04-xmltv-demo.md)。导入文件不应加入公开仓库；媒体 sources 可为空，本 demo 不依据节目单创建直播地址或回看资格。

## 撤回

App 开工基线 5fd15d5；实验在本地 codex/xmltv-demo 分支。先保存新产生的用户改动，再切回原 main 分支即可离开实验代码；独立包可单独卸载，正式包不受影响。不要对工作区执行整个目录重置或清理。
