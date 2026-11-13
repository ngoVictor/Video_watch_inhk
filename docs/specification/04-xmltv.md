# XMLTV节目单

这是当前主App的可选节目单功能。配置从v2目录的epg字段读取，结构见[目录协议](03-data-contracts.md)；不需要启动独立Demo。

## 解析与缓存

XmltvConfiguration.metadata接受目录频道的非空映射子集；键必须属于目录，上游ID不重复。主目录最多2000个频道；仅Debug文件导入入口XmltvConfiguration.parse另有100频道上限。

XmltvParser限制下载8 MiB、解压后XML 32 MiB；按实际gzip标记处理，流式解析。允许tv的DOCTYPE但不读取外部DTD，禁止实体定义。仅兼容UTF-8；时间采用带显式时区的XMLTV格式，按香港自然日相交查询，过滤未映射频道，去重、排序后转换为既有Programme。

XmltvProgramGuide在当前配置实例内保存快照，不跨进程落盘。完整解析及所选频道日期窗口有节目后才替换；失败可回退同配置旧快照并标记stale。目录配置切换或App进程重建后不承诺保留XMLTV快照。官方节目单已有的同日20分钟缓存是另一套实现，不应套用到XMLTV。

## 路由与播放边界

MainActivity在目录具有epg时优先使用XMLTV，再尝试已有官方节目单。无映射、请求失败或窗口为空可触发官方回退。节目单绑定稳定channelId，与直播来源独立；无视频源也能查看节目。

XMLTV记录没有replayId，resolve返回空；过去/未来条目不生成回看地址。官方节目单已有的资源查询与网页重温保持独立。选择当前节目播放该频道当前可用直播，不从节目名称推算媒体地址。

Debug文件导入工具及旧实验差异见[隔离测试](../development/07-isolated-testing.md)，历史验证见[验证索引](../reviews/README.md)。
