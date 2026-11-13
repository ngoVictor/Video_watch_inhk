# 目录与更新协议

目标运行时目录为UTF-8 JSON，最大2 MiB，schemaVersion=2。v1不兼容，不提供双版本输出或旧客户端适配。revision为正整数、不超过Java long，同一生产者严格递增；channels为1..2000条，仅公开内置初始化快照允许空数组，远程空目录拒绝并保留缓存。当前正式目录的v1到v2切换另需批准，候选验证不等于已发布。

频道字段：id（稳定身份）、name（1..80字）、group（央视/卫视/香港/国际；客户端另接受地方）、可选region（1..80字）、sources（0..20条）。空sources表示暂无可用来源。频道ID与来源ID分别唯一，格式[A-Za-z0-9._-]{1,100}；文本非空、不含控制字符。当前生产器GROUPS仅生成/校验前四类，尚不接受地方；扩展生产分类需另行实现，不能因客户端接受就宣称生产端也支持。

每个source具有id、type、priority（整数0..100）：

- type=http：url为HTTP/HTTPS、最多2048字符、不含用户信息或片段，精确URL全目录唯一；可选upstream（1..120字）、mimeType（空值、application/x-mpegURL、application/vnd.apple.mpegurl、application/dash+xml、video/mp2t、video/mp4）。
- type=yangshipin：cnlid、livepid均为1..24位数字字符串，固定fhd；只允许id/type/priority/cnlid/livepid五个字段。提供者与官方频道标识的组合全目录唯一。不携带播放URL、签名、token或执行代码。

同频道可混合来源。临时解析地址不改变来源身份；HTTP配置URL变更、接口官方标识变更会使原来源偏好失效。来源准入和黑白名单属于生产端，App仅使用当前目录，不读取研究报告或通过用户偏爱绕过撤回。

可选epg字段：schemaVersion=1、format=xmltv、url（HTTPS、最多2048字符）、mappings（稳定channelId到XMLTV频道ID）。映射非空，只能引用本目录频道，值为1..200字符且不重复。节目单与是否存在可播来源独立，不包含回看脚本；缓存不跨来源复用。APK内置快照只通过显式本地输入更新，运行时目录通过HTTPS更新。

目录全量校验后原子替换；结构/版本不兼容则保留有效缓存。当前按revision比较，更换生产者编号不能回退或重置。同一目录更新不会打断现有播放，下次重新选台使用新对象。

私用catalog-config.json仅含catalogUrl（HTTPS目录地址）。频道访问凭据只发送到绑定的精确GitHub contents URI，不发送给媒体、提供者、应用更新或重定向目标。偏爱与自动稳定提示分别存于设备，不写回目录。

独立APK清单仍为schemaVersion=1、versionCode、versionName、minSdk、apkUrl（HTTPS）、sha256、notes。发布清单最后更新；APK校验大小、散列、包名、版本、设备兼容性及原签名后由系统安装。
