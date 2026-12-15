# 漫画标准接口（三家并集）

> 本文是漫画域的接口定义；通用内容/媒体契约见 [`standard-interface.md`](standard-interface.md)。
> 参考：JM（JMNeXt 的 JM 源）、Pica（[haka_comic](https://github.com/raoxwup/haka_comic) 与
> [picacg-reversing](https://github.com/moyingyilang/picacg-reversing)）、
> EH（[Ehviewer_CN_SXJ](https://github.com/xiaojieonly/Ehviewer_CN_SXJ)）。
> 只取接口字段与能力语义，不复制实现代码。

## 一、基础（所有漫画源都必须满足）

漫画源实现 `ContentSource`，且内容 `kind = ContentKind.COMIC`；`ComicSource` 是这一约定的标记接口。

| 能力 | 接口 |
| --- | --- |
| 首页分区 | `home(): Result<List<ContentSection>>` |
| 搜索（基础） | `search(query, page): Result<Paged<Content>>` |
| 详情 | `detail(contentId): Result<ContentDetail>` |
| 章节/单元 | `units(contentId): Result<List<ContentUnit>>`（`mediaKind = IMAGE`） |
| 页列表 | `media(unitId): Result<List<MediaRef>>` |
| 图片档位 | `mediaOptions(ref): Result<List<MediaOption>>`（默认四档） |
| 取图 | `mediaRequest(ref, optionId): Result<MediaRequest>`（`MediaRequest.Image`，含 headers 与反切片变换） |
| 收藏读/写 | `favorites(page)` / `toggleFavorite(contentId)`（写需 `Capability.FAVORITE_WRITE`） |
| 历史 | `history(page)`（本地历史不属于源；服务端历史才走这里） |
| 登录 | `login(credential)` / `logout()`；字段由 `credentialFields` 声明 |

`Content` 的并集字段来源（前文 `standard-interface.md` 已定义）：Pica 的
`finished/categories/pagesCount/epsCount/likesCount/commentsCount/totalViews/...`、
EH 的 `titleJpn/uploader/rating/pages/simpleLanguage/...`、JM 的
`authors/tags/description/series/related/...` 都落进通用字段，放不下的进 `extra`。

## 二、可选扩展接口

上层用 `source is XxxSource`（或由源声明相应能力）决定是否显示入口；
没有实现就不显示，**不出现无响应控件**。源名不参与判断。

| 接口 | 覆盖的操作 | 三家参考 |
| --- | --- | --- |
| `ComicSearchSource` | 筛选器描述 `searchFilters()`、带筛选搜索 `search(request)` | JM 排序/日期/分类；Pica 分类/排序；EH 分类/标签/页面范围 |
| `ComicDiscoverySource` | 分类 `categories()`、热词 `hotSearchWords()`、随机 `random()`、排行榜 `rankingBoards()/ranking()` | JM 热词/随机/周排行；Pica 分类/热词/随机/榜单；EH 热门/首页 |
| `CommentSource`（通用层） | 读评论 `comments(contentId, page)` | 三家都有 |
| `ComicCommentWriteSource` | 发评论/回复、删评论、点赞评论 | JM 发/删；Pica 发/回复/赞；EH 评论投票 |
| `ComicInteractionSource` | 评分、点赞、追更（查/切/列表） | EH 评分；JM/Pica 点赞；JM 追更 |
| `ComicFavoriteOrganizeSource` | 收藏夹/收藏标签、移动收藏、设置标签 | JM 收藏夹与标签；EH 收藏槽；Pica 可留空 |
| `ComicHistoryEditSource` | 删除服务端历史 | JM；EH 本地历史不实现 |
| `ComicUserSource` | 个人资料、通知列表、标记已读 | JM/Pica/EH（字段与通知范围不同） |
| `ComicAccountWriteSource` | 注册、找回密码、改资料、改密码 | JM/Pica；EH 可不实现 |
| `ComicCreatorSource` | 创作者列表、创作者作品 | JM（其余源可以忽略） |
| `ComicCheckInSource` | 打卡/签到 | Pica（JM 的每日内容不算签到） |
| `ComicDownloadSource` | 整部作品的离线包列表与下载地址 | EH archive/torrent、JM album download；逐页下载走 `mediaRequest` |

约定：

1. **可选接口不是必需方法**：`ContentSource` 保持最小核心，扩展用独立接口，避免每个源实现一堆空方法。
2. **能力差异不泄漏**：界面层只通过 `is`/能力决定显隐；模型里不出现 `if (源 == "eh")`。
3. **错误明确**：未实现的能力不是返回空列表，而是不暴露接口；接口已存在但某次请求失败则返回 `SourceError`。
4. **本机状态不进源接口**：阅读进度、搜索历史、下载记录、屏蔽规则、收藏缓存都在本机/中间层。

## 三、与 legacy 的关系

JM/Pica/EH 已把基础能力直接实现到通用 `ComicSource`/`ContentSource`：
`JmSource`、`PicaSource`、`EhSource` 不再经过 legacy 适配器；
旧的 `LegacyComicSource` 模型与 `LegacyComicSourceAdapter` 只保留给尚未迁移的外部旧源。
上面列出的可选扩展接口仍需逐源落地（当前三源只覆盖基础能力）。
