# 隔离测试与历史Demo

当前验证优先使用主App的隔离包，不替换家庭安装：

```powershell
.\gradlew.bat -PlocalIntegration=true -PproviderNativeDir=<显式JNI目录> :app:assembleDebug :app:assembleDebugAndroidTest
```

包名为hk.jiakan.tv.localtest，测试运行器为hk.jiakan.tv.RepairInstrumentation。私用目录需另显式传privateCatalogDir；配置和产物不提交。默认输出在app/build；本机init脚本可重定向输出，不应硬编码历史工具目录。

MuMu只用于本地快捷测试。先在模拟器设置中启用ADB，再连接其实际本地端点并用adb devices确认；多设备显式指定-s。32位回归需在包含x86库的包上显式adb install --abi x86，并核对processBits=32，不能把64位进程的成功记成32位。家庭设备只按用户明确安排测试。

## 可选Debug入口

`-PxmltvDemo=true`构建独立hk.jiakan.tv.xmltvdemo入口；`-PonDeviceDemo=true -PonDeviceNativeDir=<JNI目录>`构建设备内混合实验。二者和localIntegration不能混用。Release不包含Debug Activity。XMLTV文件导入入口仍在源码中，支持最多100频道、映射子集、快照导入、在线刷新和已有直播控制器。

当前Debug解析器同主App一样只接受v2。早期生产端xmltv-demo.py导出的v1文件和旧电脑转流APK只适用于对应历史提交，不能直接套用到当前入口。当前输入应来自v2候选或符合现行协议的隔离目录；XML快照需与同一映射匹配。

旧“三台/62台电脑服务＋ADB reverse”已经被设备内取流整合取代。本机旧Demo安装包、服务程序和临时媒体已退役，只保留报告/截图等证据；复现旧实验须按[历史验证](../reviews/README.md)定位提交和显式依赖，不能假定旧路径或端口仍可用。

独立Android SDK模拟器及旧镜像已从本地工作区清理；需要时自行安装匹配镜像并新建测试AVD。SDK构建工具、ADB和MuMu不受影响。
