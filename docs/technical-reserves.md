# JMNeXt 技术储备迁移清单

本文件记录 JMNeXt 的技术储备在 MultiComiX 中的落点与验证方式。
当前已完成**代码级迁移**；部分 JM 专有界面作为技术储备保留，尚未接入
MultiComiX 的多源主导航（主界面继续使用 `Ui*` 模型）。

## 共享数据层

`JMNeXt/shared` 的数据/网络/存储/同步/自学习/渲染/壁纸/更新等模块已整体迁入
`source-jm`（包名改为 `com.multicomix.jm.*`，平台接口使用 `core.platform`），
包括：

- JmRepository / JmRemote / JmHostDiscovery / JmPaths / UpdateCheck
- 注册确认、收藏期望校验与回滚、章节回父本、创作者端点修复、封面安全
- 5xx 重试、网络错误文案、标签解析、按本子号屏蔽
- HistoryStore / FavoriteStore / LibraryBackend / Sqlite 后端与 WebDAV 同步
- selftune、ComicRenderMath、WallpaperCore/Rotation、CountFormat
- JMNeXt 共享层测试与 selftune 资源

本地历史/收藏已按 **sourceId + id 复合键** 隔离；同步墓碑与写回同样使用复合键，
旧裸 id 按 JM 兼容。

## core.tech 严格接口与实现

| 契约 | 实现 |
| --- | --- |
| `UpdateService` | `GitHubUpdateService`（`MultiComiXApp.updateService`） |
| `DownloadService` | `BuiltInDownloader` |
| `TagDictionary` | `TagLibraryStore` |
| `SelfTuneService` | `SelfTuner` |
| `DiagnosticsService` | `AndroidDiagnostics` |
| `LibrarySyncService` | `SyncService` |
| `WallpaperService` | `WallpaperStore` |

接口使用强类型数据类、枚举、明确的 `Result`/快照/订阅返回值，不用松散 `Map`
描述核心能力。`ImageTransform` 另有 `BandedImageTransform`，图片层对条带变换走
流式缓冲（源图 + 目标图 + 单带），避免整页三份 ARGB。

## 应用侧技术模块

已迁入并适配到 MultiComiXApp：

- ImageBytes / PageSampler / SelfTuner / CrashLogger / DebugExport
- UpdateFetcher / StartupUpdateCheck / SerialNotify / Notices
- BuiltInDownloader / JmImage / ScrambleTransformation
- SqliteLibraryBackend / AutoSyncRunner / TagUploadScheduler
- TagLibraryStore / TraditionalToSimplified / TagHarvestStore
- AppPrefs / AppIcons / WallpaperStore / SystemWallpaperSource / WallpaperPermission
- `MultiComiXApp`（Application + Coil SingletonImageLoader 工厂，统一装配上述能力）

## UI 技术组件与界面

- 主题/动效：JmSpring、M3Motion、MiuixMotion、MotionFeedback、EnterStagger、
  JmPress、RubberBand、SharedTransition、LoadingAnim、GifLoading、ThreeArcLoading
- 玻璃：RealGlass（Haze）、GlassHost、GlassQuality、最新 Glass、Haze 根布局接入
- 通用组件：Notices、ComicActions、ExpandableOptionRow、FilterPill、
  SegmentedPills、JmSectionCard、ThemeModeIcon、ReaderBackdrop、
  LocalRepository/LocalTagBlocker/LocalTagDisplay/TagBlocking
- JMNeXt 界面：Home/Search/Detail/Favorites/Category/Week/More/Random/
  Comments/Creator/CreatorWork/TagFavorites/Auth/Profile/Reader/About/
  Downloads/BlockSettings/WebDav/Notifications/FolderDialogs/ChapterPicker 等
  均已迁入并通过编译；`JmNavHost` 也已迁入。
- JM 专有界面使用 `JmComicCard` 命名，避免与 MultiComiX 通用 `ComicCard` 冲突。
- `JmApp` 由 `MultiComiXApp` 替代；`ReaderBackdrop` 在阅读器包下保留兼容转发。

## 构建与性能

- 本地图标集替代 `material-icons-extended`，依赖改为 `material-icons-core`
- `:baselineprofile` 模块与 `app-android` 的 `benchmark` 构建变体
- `profileinstaller` 依赖
- i18n 字符串资源：默认、en、ja、ko、ru、zh-TW、zh-HK（界面接线仍在推进）

## 验证

```bash
:core:test :ui-core:test :source-jm:test :source-pica:test :source-eh:test
:app-android:test :app-android:assembleDebug :probe:compileKotlin
:baselineprofile:assemble
```

全部通过后才提交/推送；最新一次完整构建为 128 个任务成功。

## 不在本清单内

- 三源可选漫画扩展接口（搜索筛选、评论、追更、收藏整理等）的实现与界面接线
- JM 专有界面接入多源主导航（当前仅作为技术储备）
- i18n 字符串全面替换现有硬编码中文
- 多源屏蔽列表 UI 与可选源能力的交互 UI
