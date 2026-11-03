# 本地 XMLTV 节目单 demo

本轮仅开发可撤回的 Debug 实验，验证生产端提供的来源/映射与通用 XMLTV 读取。新增回看、直播传输、解码和正式频道更新不在范围。不操作家庭设备。App 开工基线 5fd15d5，生产端基线 6ecc01e，两仓各自 codex/xmltv-demo 分支。

## 实验输入

通过系统文件选择导入 UTF-8 channels.json（最大 2 MiB），既有 schemaVersion=1 频道结构及校验不变，实验额外要求：

```json
{"schemaVersion":1,"revision":1,"channels":[{"id":"demo.one","name":"示例频道","group":"央视","sources":[]}],"epg":{"schemaVersion":1,"format":"xmltv","url":"https://example.org/guide.xml.gz","mappings":{"demo.one":"upstream-id"}}}
```

epg.schemaVersion=1、format=xmltv，url 为不含用户信息或片段的 HTTPS；mappings 的键与 channels 一一对应，值是非空 XMLTV channel ID。同一上游 ID 不绑定两个频道，最多三个映射频道。配置由外部提供，公开源码和普通构建不嵌入实际来源、私有映射或数据。该字段仅实验消费，未使正式 CatalogRepository 支持节目单配置。

## 读取与展示

通用解析器位于 App guide 层，转换为既有 core Programme；core 不依赖 XML、Android 或 HTTP。下载上限 8 MiB、总时限 30 秒；XML 解压上限 32 MiB，按实际 gzip 标记识别，使用流式 XML 解析。允许标准 XMLTV DOCTYPE 声明，不读取外部 DTD，禁止实体定义；仅消费兼容 UTF-8 的 XMLTV。时间必须带显式时区；按香港自然日相交查询，过滤未映射频道，去重并按开始时间排序。全量 XML 格式与映射校验成功才替换快照。

XmltvProgramGuide 实现既有 GuideService；supports 使用精确映射，返回来源和 stale 状态，resolve 为空且 Programme 不带 replayId。既有 ProgrammeDialog 可用于查看，不增加回看资格，不改普通 ProgrammeGuide 的 provider 路由。

Debug demo 提供目录导入、XML 快照导入、在线刷新、缓存查看、频道与今天/明天选择，以及打开既有节目单。缓存按配置来源与映射隔离；无效导入、网络失败或映射当日为空时保留有效缓存并明确标记。退出页面取消请求，过期异步结果不得写入新配置的界面。

默认构建不启用入口；显式 -PxmltvDemo=true 构建 Debug 时使用 hk.jiakan.tv.xmltvdemo 和独立桌面入口，不覆盖正式包。实验 Activity 仅 Debug 源集存在；Release 不带入口或实际数据。

## 验证

运行解析/契约/缓存行为单测，既有 core 与 Android 单测、Lint 和 APK 构建。项目模拟器可安装隔离包验证配置导入、真实上游 XML 对照、频道切换、缓存和既有节目单；不连接家庭盒子。生产端与 App 只交换 JSON/XML 文件，不形成源码路径依赖。线上可达性、离线快照、解析一致、模拟器 UI 与家庭观看各自记录。
