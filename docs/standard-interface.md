# 初步标准化接口（内容引擎 v0）

> 这一步只定义**输入层的通用契约**，不实现音频/视频/小说源。
> 技术栈保持 Kotlin 原生强类型，不为了兼容其它语言而退化成字符串字典；
> JS/React 的音乐源将来由独立适配器接到同一契约下。

## 一、参考系

| 域 | 参考 | 用来对什么 |
| --- | --- | --- |
| 漫画 | JM / Pica / EH 三家并集（EH: [Ehviewer_CN_SXJ](https://github.com/xiaojieonly/Ehviewer_CN_SXJ)、Pica: [haka_comic](https://github.com/raoxwup/haka_comic) 与 [picacg-reversing](https://github.com/moyingyilang/picacg-reversing)） | 作品、章节、页序列、取图请求、收藏/登录 |
| 音频 | [lx-music-mobile](https://github.com/lyswhut/lx-music-mobile) | 曲目元数据、音质档位、按档位取 URL、歌词、源声明的 actions |
| 视频 | [Han1meViewer](https://github.com/misaka10032w/Han1meViewer) | 作品元数据、版本 × 清晰度、直链 MIME、防盗链请求头、系列/关联 |
| 小说 | 暂缓（以后考虑菠萝包） | 只保留 `TEXT` 媒体类型，不提前猜格式 |

只取接口形状与字段语义，不复制实现代码。

## 二、核心类型（`core.content`）

- `ContentKind`：`COMIC / NOVEL / MUSIC / VIDEO / OTHER`
- `MediaKind`：`IMAGE / AUDIO / VIDEO / TEXT`
- `MediaOption(id, label, group)`：图像低/中/高/原图；音频 128k/320k/FLAC；
  视频用 `group` 表示版本（通常版/其他版），组内是清晰度。
- `Content`：列表项；`id/sourceId/kind/title/creators/coverUrl/tags/description/...`
  并集字段还包括：`originalTitle`、`uploader`、`language`、`finished`、`pageCount/unitCount`、
  `rating/ratingCount/viewCount/likeCount/commentCount/favoriteCount`、`allowDownload/allowComment`
  （Pica 的 `finished/categories/pagesCount/epsCount/...` 与 EH 的 `titleJpn/uploader/rating/pages/...`）。
- `ContentDetail`：`content` + `creators/tags/description/units/related/...`
- `ContentUnit`：可独立消费的单元（话/曲目/单集/版本），带 `mediaKind`。
- `MediaRef(unitId, index, kind, extra)`：单元里的一条待取媒体。
- `MediaRequest`（**密封接口**）：
  - `Image(url, headers, transform)`
  - `Audio(url, headers, mime)`
  - `Video(url, headers, mime)`
  - `Text(text, format)`
- `Lyrics(original, translated, romanized, wordByWord)`：歌词/字幕扩展位。
- `Comment` 与可选接口 `CommentSource`：三家都有评论，但不是每个源都必须提供，
  因此不塞进主接口；上层按 `source is CommentSource` 或能力位显隐。

本机状态（播放进度、搜索历史、播放列表、下载记录）**不进入源接口**。

## 三、`ContentSource` 方法

```kotlin
interface ContentSource {
    val id: String
    val displayName: String
    val capabilities: Set<Capability>
    val credentialFields: List<CredentialField>

    suspend fun login(credential: SourceCredential): Result<Session>
    suspend fun logout()

    suspend fun home(): Result<List<ContentSection>>
    suspend fun search(query: String, page: Int): Result<Paged<Content>>
    suspend fun detail(contentId: String): Result<ContentDetail>

    suspend fun units(contentId: String): Result<List<ContentUnit>>
    suspend fun media(unitId: String): Result<List<MediaRef>>
    suspend fun mediaOptions(ref: MediaRef): Result<List<MediaOption>>
    suspend fun mediaRequest(ref: MediaRef, optionId: String? = null): Result<MediaRequest>

    suspend fun favorites(page: Int): Result<Paged<Content>>
    suspend fun history(page: Int): Result<Paged<Content>>
    suspend fun toggleFavorite(contentId: String): Result<Unit>
    suspend fun lyrics(unitId: String): Result<Lyrics>
}
```

约定：

1. `mediaRequest` 必须把 URL、请求头、MIME、像素变换都放进返回对象；上层不再补源私有信息。
2. 图片源默认给出 `MediaOptions.image`；漫画源的 `mediaOptions` 直接返回这份默认。
3. 未知档位必须明确失败，不能静默回退默认档位。
4. 失败沿用 `SourceError` 语义；界面层只展示文字，不依赖具体子类。

## 四、JMNeXt 遗产的隔离

JMNeXt 时代留下的漫画单源接口（现已改名 `LegacyComicSource`）及其
`Comic/ComicDetail/Chapter/PageRef/ImageQuality` 形状保留在 `core` 中作为 **legacy**；
`LegacyComicSourceAdapter` 仍保留给尚未迁移的外部旧源。现在：

- `JmSource` / `PicaSource` / `EhSource` 已直接实现通用漫画接口 `ComicSource`（继承 `ContentSource`）；
- 入口组合根 `AppSources` 直接构造三源并交给 `ContentSourceBridge`，不再经过 legacy 适配器；
- 中间层 `ui-core` 只依赖 `ContentSource`；
- 通用存储/密钥接口已从 `source-jm` 移到 `core.platform`，不再从具体源反向依赖；
- 反切片等像素算法通过 `ImageTransform`（图片请求内）交给底层，界面不读 `PageRef.extra`。

## 五、下一步

- 漫画域的标准接口与可选扩展见 [`comic-interface.md`](comic-interface.md)；
- JM/Pica/EH 已直接实现基础 `ContentSource`；可选扩展接口仍需逐源落地；
- 音频/视频/小说源按同一契约接入（小说等确定参考实现再补解析）；
- 中间层继续泛化 `UiComic/UiChapter` 这类展示命名，并按媒体类型定义呈现预设；
- 底层播放器按 `Image/Audio/Video/Text` 分派实现。
