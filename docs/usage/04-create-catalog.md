# 制作自己的频道清单

本教程说明如何为0.6.1及后续兼容客户端准备v2目录。所有频道名、媒体地址、节目单ID和官方频道标识均为虚构示例，不能直接播放。本仓库不提供现成频道库、实际直播地址或私人目录访问入口。

## 1. 准备自己确认可用的来源

先取得自己有权使用的媒体地址，确认频道身份、网络访问条件，以及目标设备上的实际音画。浏览器能打开网址、返回HTTP 200或有节目单，都不能证明它是可播直播。普通来源支持HTTP/HTTPS；媒体格式与解码能力仍取决于客户端及设备，不能只改文件后缀。

保存为UTF-8的channels.json。以下示例中的域名和标识都必须替换为自己的有效配置：

```json
{
  "schemaVersion": 2,
  "revision": 1,
  "channels": [
    {
      "id": "demo.channel",
      "name": "示例频道",
      "group": "国际",
      "sources": [
        {
          "id": "demo.channel.http.1",
          "type": "http",
          "url": "https://media.example.org/live/index.m3u8",
          "priority": 90,
          "mimeType": "application/x-mpegURL"
        },
        {
          "id": "demo.channel.api.1",
          "type": "yangshipin",
          "cnlid": "123456789",
          "livepid": "987654321",
          "priority": 80
        }
      ]
    }
  ],
  "epg": {
    "schemaVersion": 1,
    "format": "xmltv",
    "url": "https://guide.example.org/guide.xml.gz",
    "mappings": {
      "demo.channel": "example.xmltv.channel"
    }
  }
}
```

不使用央视频时删除第二条来源；不使用XMLTV时删除整个epg字段。没有可用来源的频道可以保留sources为空数组，客户端会提示暂无线路。远程目录必须至少有一个频道；公开App内置空目录只是首次配置的例外。

## 2. 保持身份和来源字段正确

- channel.id是稳定身份，名称调整时尽量不改，避免影响收藏与映射。source.id在整份目录中也要唯一。
- 每次发布有内容变更的目录，都将revision增大。客户端不会用较小编号覆盖较新的有效缓存，更换目录生产者也要考虑已有编号。
- type=http使用精确媒体URL；可选mimeType用于声明已确认的格式。不要把网页地址、文件分享页、跳转说明页当成媒体。
- type=yangshipin保存自己核实的官方频道标识cnlid/livepid，固定使用fhd。只允许id、type、priority、cnlid、livepid五个字段，不写临时播放URL、签名、token或脚本。示例数字并不是有效频道参数。
- 同一频道可有多个来源。priority为0..100；初始自动选择会参考优先级，随后还会考虑用户偏爱、稳定线路和故障冷却。人工偏爱在设备上设置，不写回目录。

央视频还需要安装包包含对应ABI的可选原生模块；写入type不能给普通构建自动安装该模块。地区、上游服务、网络和设备性能均可能影响播放。具体模块构建与当前限制见[构建说明](../development/06-build-and-release.md)。

epg仅补节目单：mappings的键必须是目录中已有channel.id，值是自己核实的XMLTV频道ID，且不得重复。节目单URL必须是HTTPS；有节目单不代表有直播或回看。完整限制见[目录协议](../specification/03-data-contracts.md)。

## 3. 检查并提供HTTPS访问地址

可用Python检查JSON语法：

```powershell
python -m json.tool .\channels.json > $null
```

此命令只检查JSON语法，不检查目录协议、频道身份或媒体可播性。随后应使用目标客户端验证结构、开台和失败回退。

把目录放到自己控制的HTTPS静态站点或仓库文件服务，使目录地址返回JSON内容，而不是网页预览。保持UTF-8，大小不超过2 MiB，更新时完整替换文件。不要将目录读取令牌放进JSON、媒体URL、节目单URL或公开提交。

私有GitHub目录需要在App维护页单独配置读取凭据；该凭据只绑定所设置的精确GitHub contents地址，不会发给媒体、节目单、央视频或软件更新服务。其他HTTPS站点没有通用的自定义认证头配置，不能假设填入GitHub凭据也能使用。

## 4. 在电视上配置与更新

按菜单/设置键进入维护页，设置自己的HTTPS目录地址；如有需要，再设置对应读取凭据。执行“检查频道与软件更新”，根据界面显示的实际结果处理结构、版本或网络错误。首次使用0.6.1要准备v2，旧v1目录不能直接沿用。

逐台验证后，可按右键选择[直播源及偏爱](03-source-selection.md)。修改目录时递增revision，再让App检查更新；有效目录更新不打断已在播放的频道，下次选台使用新配置。目录更新与APK更新相互独立。
