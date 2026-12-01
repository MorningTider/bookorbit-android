# Android 定制补丁索引

## BA-C01 和 BA-C07

`app/src/main/res/values-zh-rCN` 保留旧包中文并补齐新键。`foliate/grouping-compat.js` 及 EPUB 调用适配旧 WebView，回归入口 `node --test compat-tests/*.test.mjs`。`app/build.gradle.kts` 使用递增版本码和 `.compat` 标识，与旧包签名配合验收升级。

## BA-C02

`ReaderFont.kt`、`ReaderFontRepository.kt`、`ApiService.kt` 负责目录、账号隔离和流式下载。`ReaderWebView.kt` 的本地字体路径处理器与 `reader-styles.js` 负责字体进入阅读正文。升级时核对后端字体 DTO、端点、CSS 家族名前缀和 WebView 字体 CORS。

## BA-C03 至 BA-C05

`ReaderSettings.kt`、`ReaderSettingsSheet.kt`、`ReaderScreen.kt` 与 `bridge.js` 维护排版、工具栏和亮度。添加字段保留默认值，以读取旧版 DataStore 设置。排版 CSS 测试见 `compat-tests/reader-styles.test.mjs`。

## BA-C06

`ReaderProgressRepository.kt` 负责离开阅读页后的保存与并发排序。`ReadingSessionRecorder.kt` 和 `ReadingSessionTracker.kt` 维护日志检查点、空闲计时边界和重试。服务器接收重复 sessionId 时更新同一日志，不能改成每次重试生成新 ID。已有 BookOrbit 服务端支持 `source=android`，本轮不修改服务端数据库。

定制提交应按 `git log --oneline custom/bookorbit-android-v0.7.1` 查看，验收快照在 `VALIDATION.md`。

## BA-C11 至 BA-C16

- `ReaderAppearance.kt`、`ReaderChrome.kt`、`ReaderSettingsSheet.kt` 和 `ReaderTocSheet.kt` 维护主题、紧凑面板及底部导航。
- `ReaderPageCurl.kt` 在非输入时段缓存纯 WebView 正文，使用单张限尺寸快照、复用网格/路径/画笔，以postOnAnimation逐帧推进并限制排版阻塞后的单步进度。`ReaderWebView.kt` 接入横向手势、音量键、首尾边界和释放。保留长按选字。
- `reader-navigation.js` 维护动画、自动阅读和分页边距。Foliate `gap` 必须传百分比，旋转后重算。
- `ReaderBridge.kt`、`bridge.js`、`ReaderScreen.kt` 接入当前章 href、首尾状态、自动停止、原生自动卷页与引擎导航完成事件。
- 新字段保留默认值以兼容旧 JSON，回归见 `ReaderBridgeEventsTest`。
- `ReaderInteractionTest` 检查设置和目录，`ReaderEngineTest` 检查自制 EPUB、隔离字体下载、可见绘制、章节、按键、滑动、自动阅读和帧耗时。

`ReaderThemes.kt` 与 `bridge.js` 的原生护眼绿同步维护，网页配色在服务端仓库维护。

## BA-C17 和 BA-C18

- `ReaderViewModel.load` 在公开待打开文件之前装载已选字体缓存，`OpenParams` 将字体与排版同时交给桥接。后台目录刷新保留当前已缓存的字体。
- `reader-loading.js` 等待 FontFaceSet 和布局稳定，`bridge.js` 在字体度量稳定后再次恢复 CFI。宿主等待 Chromium 可见状态和 Android 帧提交后报告完成。Android 26–28 及软件渲染使用兼容帧回调。
- `ReaderWebView` 合并重复字体和排版命令，仿真模式中提前截住小幅移动，避免 Foliate 先推移页面。
- `pageTurnCompleted` 必须在 `view.next/prev` 的 Promise 完成后发送。页码变化发生时引擎可能仍锁定，不能据此提前接收下一次导航。
- `ReaderPanel` 共用支持系统边距的底部面板。窄屏和大字号回归需检查底部导航实际可见。
- `ReaderEngineTest` 在旧版复现首次字体未就绪，并在新版检查首次打开、重新进入、非零进度恢复、加载完成前不提交临时位置、正文可见绘制、卷页、覆盖翻页、小幅拖动与帧时间。`ReaderInteractionTest` 检查背景及各内容页签。

## BA-C19 至 BA-C23

- `foliate/paginator.js` 的章节 `View.load` 等待异步 `afterLoad`，`bridge.js` 设置 `prepareDocument`，`reader-loading.js` 等待该章节所选字重和独立 FontFaceSet。升级 Foliate 时必须保留此等待顺序。`font-display:block` 配合显示门控。
- `ReaderPageCurlHost` 维护拖动、完成和恢复状态，`ReaderNativeWebView` 接收触摸与速度。预览页位置在 `ReaderController` 内缓冲，取消通过 `restorePage` 恢复 CFI 后结束，提交才转交进度。不要用页码变化代替引擎导航完成。
- `ReaderProgressRepository` 串行本地检查点和远端合并，使用文本时间戳、保留回退位置，已确认记录按实际位置比较。`ReaderViewModel/ReaderScreen` 在恢复及活动轮询时检查当前屏幕位置，接续提示支持保留当前页并保存。
- `ReaderTocSheet` 的封面和书名通过 `ReaderDestination/AuthenticatedApp/MainShell` 回到实际书籍详情，使用 SavedStateHandle 传递目标书籍。
- `HomeShortcuts` 复用现有搜索、书库、下载、笔记与统计。`BookDetailScreen` 的紧凑概览和固定按钮保留原有文件格式选择逻辑。
- `BookReadingLog`、`ApiService`、`BookDetailRepository/ViewModel` 和 `ReadingLogPanel` 对齐服务端书籍进度及阅读会话端点。每页20条，保留失败提示和重试。
- `ReaderProgressSyncTest` 与 `ReaderSyncHttpTest` 覆盖跨端位置、离线、回退和实际HTTP序列化。`ReaderEngineTest` 验证章节字体及手持卷页，`BookExperienceTest` 验证首页与详情组件。

## BA-C24

`app_name`中英文均为BookOrbit，主资源 `ic_launcher_background` 为蓝色 `#2563EB`，复用白色轨道前景。移除 `app/src/debug` 中的名称清单和图标覆盖，两个发行变体均继承主资源。升级后复验编译标签、安装后的普通/圆形图标以及原签名和兼容应用标识。测试入口为 `AppBrandingTest`。

## BA-C25 至 BA-C28

- `feature/comments`、`core/model/BookComment`与`ApiService`维护公共评论和回复，包含保留草稿、幂等请求、游标、删除确认和旧服务端提示。对应服务端实现位于BookOrbit的`book-comment`模块和`0130_book-comments`迁移。
- `ReadingDisplay`统一进度精度，`BookDetailRepository/ViewModel`合并本机检查点时比较读取快照，避免依赖设备与服务器时钟一致。书架恢复先等待已排队的读取报告，按页批量查询Room，每批最多900个文件。
- `reader-pagination.js`复用同一Paginator配置与字体逐章测量，`ReaderBridge.Pages`传递真实页码。章节加载器的根引用与并发创建经过独立回归。
- `ReaderEngineTest`覆盖正文/顶部标题、整本页数、快速跨章后定位和字体就绪；`BookCommentsTest`覆盖公开书评、失败重试、回复和删除确认。

## BA-C29

`CompatibleApiService`在Hilt网络入口包装原Retrofit接口。`ServerCompatibility`声明3.7公共DTO。阅读器、详情和智能书架调用继续复用`ApiService`。`CompatibleApiServiceTest`覆盖3.7传输、旧路由兼容、错误保留、分页和统计失败，`ReaderSyncHttpTest`覆盖既有跨端读取流程。7项适配器测试和1项既有HTTP同步测试通过。Server37IntegrationTest经真实NAS隔离服务验证公共进度、智能书架、统计、会话和评论，默认未准备隔离凭据时跳过。

## 官方0.8合并保留点

- Room版本8及MIGRATION_7_8必须与DatabaseModule一同迁入。DatabaseUpgradeTest使用旧版SQLite结构验证5至8和7至8，保留下载字节、路径、进度和离线队列。
- ReadingSessionTracker保留Channel与Mutex串行检查点，再合入userId归属和isPermanentRejection。读取队列时发生账号切换的回归位于ReadingSessionTrackerTest。
- ReaderTocSheet的倒序使用SwapVert图标和无障碍标签，章节数量与页签单行限制防止大字号英文挤占目录。ReaderInteractionTest在320dp、1.5倍字号核对当前章、搜索、系统边距和底部导航。
- BookCommentsTest使用资源键定位控件，支持英文与中文系统。两个0.8新增设置键保留中英文和格式参数。


## BA-C30至BA-C33

- `core/model/BookFiles`与`feature/reader/ReaderSource`将TXT接入正常入口，缓存使用服务器与账号散列目录，流式下载后验证长度并原子落盘。
- `assets/reader/reader-txt.js`将TXT构造成Foliate书籍对象，保持服务端100000字符章节切分、h1/p节点、EPUB包CFI与OEBPS章节路径。`ReaderEngineTest`验证相同CFI解析原文，并检查目标锚点位于重排后的可见页面。
- `feature/reader/ReaderPreferenceSync`通过既有3.8排版接口合并默认与单书差异。队列按账号持久化，使用PATCH保护未知字段，写入作用域独立于阅读页面生命周期。`ReaderPreferenceSyncTest`验证离线、账号隔离、全局/单书、设备字段、缩进恢复与重置。
- `feature/sources`维护聚合搜索、来源状态、任务与重复确认。`SearchScreen`提供入口。`SourceRepository`通过认证OkHttp客户端读取SSE，取消时关闭请求，错误保留在界面。`SourcesViewModelTest`验证旧请求取消与目标书库筛选。
- `core/network/ImageUrls.sourceCover`通过BookOrbit封面代理生成URL。`SourceCoverUrlTest`验证反代子路径、查询参数与非法URL。`SourcesScreenTest`验证标记、重复附加和删除任务记录。
- `ApiService`维护书源、验重与排版DTO，继续经过CompatibleApiService的委托入口。`SourceContractTest`验证SSE、来源状态、明确决策和版本保护请求。


## BA-C38

- `reader-styles.js`集中校验字体来源、字重范围和样式，`reader-loading.js`用同一组FontFace加载Promise向各章节与后台测量文档注册相同字体对象。字体失败可重试，选择变化后旧请求无法替换新字体，WeakMap只跟踪本阅读器注入的字体。
- `bridge.js`按所选字体组复用加载器，切换字体先等待加载，再更新正文样式。新章节在字体选择变化时重新准备当前选择，继续等待常规、粗体、斜体及文档字体就绪。
- `reader-txt.js`维护章节URL引用计数，与前台、相邻预取和后台分页的独立资源生命周期配合。
- `ReaderChapterFontTest`使用约26MB的系统中文字体和合成EPUB/TXT，检查实际文件读取次数、先选字体再仿真跨章、标题同步和字体就绪。`reader-loading.test.mjs`检查共享字体身份、失败重试、释放与旧请求，TXT测试检查共享资源保持到最后一次释放。


## BA-C39

- 上游v0.9.0的AutoLibraryRepository、AutoLibraryTree、AutoSearch、AutoCatalog、AutoArtwork、MediaLibraryCallback与PlaybackService维护车机浏览、搜索、冷播放和封面授权。
- ReadingWidgetsRepository供DashboardViewModel和StatsViewModel复用两个统计组件的单次批量请求。失败项独立处理，旧路由仅在404/405回退。CompatibleApiService保留进度和智能书架适配，ApiService与ServerCompatibility中的重复声明已合并。
- ReadingWidgetsRepositoryTest通过NetworkModule真实入口验证两版服务的请求次数，BrowseRepositoryTest通过现有兼容适配器核对上游智能书架行为。Server37IntegrationTest同步改用批量组件入口。
- values和values-zh-rCN补齐新增资源，SettingsScreen维护说明指向本fork的升级记录。
- 84份阅读器、评论、书源、详情和主题实现与181341b逐文件一致。BA-C34至BA-C37功能状态不由本次升级改变。


## BA-C34与BA-C38交互门控

- ReaderSpeechPlayer、ReaderSpeechService、ReaderSpeechViewModel与ReaderSpeechSheet提供原生引擎、音色/语速设置、前台通知和媒体会话。Manifest维护TTS包可见性与私有mediaPlayback服务。Android Auto的语音搜索入口继续由PlaybackService维护，私有朗读会话的MissingOnPlayFromSearch检查采用定向抑制。
- reader-speech.js通过现有书籍适配器读取独立章节，分段保留CFI和书脊权重进度。后台章节接续独立于隐藏页面的排版，前台显示排队定位。ReaderBridge.Speech携带会话、文字、位置和结束事件，ReaderScreen沿用现有onRelocate同步路径。显式导航等待正在执行的显示定位，再执行用户请求。
- reader-idle.js维护指针与原生翻页两个活动来源，reader-pagination.js在隐藏或交互时暂停测量。ReaderPageCurlHost覆盖从按住到动画完成的区间，避免pointercancel提前释放原生动画的门控。
- ReaderSpeechTest用独立静音TextToSpeechService验收EPUB/TXT、开始按钮、暂停/续播、后台、通知媒体控制、CFI及完结。测试引擎采用平台Java类，可在独立测试APK进程运行。语音引擎设置和显示配置需在测试后恢复。reader-speech与reader-idle的JS测试覆盖代理对、分段、会话隔离和测量恢复。
- 阅读器字体、CFI、排版同步及数据库版本保持既有实现。新增20个朗读字符串均在英文与简体中文资源中维护。


## 2026-11-28 服务端3.10移动适配

- BA-C40：关联版本展示与切换，采用服务端linkedBooks/editionName/originalPublishedYear，保留独立进度。
- BA-C41：追更独立页、来源设置、手动完结、自动追更、左上角徽标及实际文件哈希绑定的阅读确认。
- BA-C42：后台下载任务批量重试和三范围删除，使用专用图书删除接口与明确确认。

接口、验证边界和官方功能差距见 [MOBILE_PARITY.md](MOBILE_PARITY.md)。原有BA-C01至BA-C39继续按原清单复验，本次不自动把既有待验项目标记完成。


## 0.9.0-custom.5新增登记

- BA-C43：PDF区域批注、多色、笔记、页书签与离线同步；Room8至9新增可空几何和缓存归属，不清空下载与进度。
- BA-C44：CBR/CB7离线页图，版本变更保护、恢复下载、空间统计。
- BA-C45：SMIL EPUB Read Along，逐句高亮和播放控制，保留原生TTS。
- BA-C46：持久Up Next与系列接播，按服务器及用户隔离，定时停止优先。

继续升级时同时核对PDF请求的cfi/pdf二选一、文件ID、原始坐标；应用数据库迁移链；离线队列用户归属；页图接口路径；SMIL音频/高亮事件；播放完成、跳转、定时器与取消的竞争。具体功能边界见MOBILE_PARITY.md。


## 1.0.0：官方 Android 视觉对齐（BA-C47）

统一首页、书库分类菜单、书籍详情、下载、搜索、更多、设置、笔记和播放器的圆角、字级、间距及浅深色主题。默认底部导航改为首页、书库、下载、搜索、更多，旧默认配置自动迁移，用户自定义配置保留。详情采用居中封面、主阅读按钮和阅读状态/下载/书架三个操作卡；原有追更、书源、版本切换、中文阅读器、PDF批注、离线漫画、Read Along与播放队列继续保留。书源入口按服务器权限显示，可在更多或自定义导航中打开。

对照的是第一方 Android 支持库中的公开真实截图，不把社区客户端 v0.9.0 当作第一方界面：
- [详情与三个操作卡](https://github.com/bookorbit/bookorbit-android-support/issues/45)
- [有声书详情](https://github.com/bookorbit/bookorbit-android-support/issues/63)
- [圆角分组与轨道背景](https://github.com/bookorbit/bookorbit-android-support/issues/51)
- [书库标题与分类菜单](https://github.com/bookorbit/bookorbit-android-support/issues/20)
- [书库分类下拉](https://github.com/bookorbit/bookorbit-android-support/issues/29)

采用相同的主要布局与 Material 视觉语言；动态配色随壁纸变化，没有宣称与所有设备截图逐像素一致。版本为本定制客户端 1.0.0，版本码1000，不代表第一方 Android 的版本号。升级继续使用 com.bookorbit.compat 和既有签名。


## 1.1.0 Premium能力补齐（BA-C48至BA-C50）

- BA-C48：服务端已配置音色、语言筛选、试听、0.5至4倍速和有界长文本合成；音频逐片临时读取，单片最多32MiB，暂停、退出及换账号取消并清理。保留系统TTS与SMIL Read Along。服务端提供方在网页设置/管理/语音合成中配置，客户端不存储提供方API密钥。
- BA-C49：当前年与上一年的阅读回顾、月度趋势、活跃日均时长、可点选日历和真实成就及进度。普通用户统计请求最多732天，按年份过滤；成就列表虚拟化。部分接口失败显示不可用，不伪造为零数据。
- BA-C50：星轨、纸韵、森境、深蓝四套全局风格和预览，兼容浅深色及动态配色；经典/银色/森境/深蓝四种桌面图标，保持主Activity可访问和唯一启动项。

具体对齐边界见[Premium清单](IOS_PREMIUM_PARITY.md)，测试结果和设备验收范围见VALIDATION.md。新功能不自动把历史其他定制待办标为完成。


## BA-C51 与 BA-C35/BA-C37 补齐（实施中）

- OrbitNavigationBar、MainShell：悬浮胶囊、独立搜索、外观路由及既有自定义入口；宽屏导航轨与播放器保留。
- DashboardScreen/HomeHero/HomeFigures、ReadingWidgetsRepository：普通批量接口的 currently-reading 模式信息；本周有界统计、快捷入口/概览选项和取消刷新。明确文件 ID 贯穿 AppRoutes、ReaderSource、ReaderHostViewModel 和各引擎；Read Along 仅明确选择时自动开始。
- AppFinish/FinishColors/AppearanceScreen：公开目录 19 种重建配色和四套既有定制；不能当作官方原始资源或全部未公开外观的证明。
- DownloadSelection/DownloadOptionsSheet/DownloadsRepository/DownloadWorker：选择范围、万章节线性映射、持久计划、旧文件保留、按 ID 分目录及原子封面；部分离线音频用完整书籍时间轴恢复到可用文件，不能把另一文件的保存秒数复制过来。
- ReaderBackgroundRepository/reader-background.js：32MiB 输入上限、2048 边长、私有 JPEG 与账号归属、严格文件名及可读遮罩；不进入服务端排版字段。ReaderBackgroundEngineTest 检查实际页面像素和移除恢复。
- reader-chapter-count.js/ReaderBridge/ReaderChrome：只计算当前加载的正文文档，弱引用缓存；中日韩按字，其余按词，注音和隐藏属性不重复计。
- CommentReadStore/CommentEntry/BookCommentsViewModel：账号和目标隔离的原子水位、单页查询、新消息与回复分别记录、关闭/换目标取消旧请求。每次升级核对账号、章节、段落、讨论边界及迟到响应。
- 当前完整目标尚未交付；验证记录与剩余差异见 IOS_112_ACCEPTANCE.md。


## BA-C52：原生图书请求

- feature/requests/BookRequestModels、BookRequestsViewModel、BookRequestsScreen：权限、真实状态、20条分页、手动申请、订阅提示与取消确认。取消不请求删除远程文件，对强制删除下载客户端先告知。
- ApiService 的 bookRequests/submitBookRequest/cancelBookRequest：与服务端 ListBookRequestsDto、CreateBookRequestDto、RemoveDownloadDto 及响应同步核对，不发送管理权限字段或伪造官方客户端身份。
- MainShell/YouScreen：依照请求权限显示独立入口，不替换现有书源下载。
- BookRequestsTest/BookRequestsIntegrationTest：接口路径和白名单、ISBN校验、权限和终态、分页内存边界、迟到响应、重复点击、主界面入口及二次确认。


### BA-C52 元数据查找补充

- RequestDiscoveryRepository：使用现有认证网络栈，metadata-fetch/stream 单来源、20条、90秒、单事件1MiB上限；状态事件与候选分开处理，取消时关闭HTTP调用。
- RequestDiscoveryViewModel/Models/Content：来源配置、条件变更取消与清空、20项一次性馆藏核对、未知/已有馆藏/已关注提示及来源身份选择。
- BookRequestsViewModel/Models：保留版本身份及多作者；身份字段人工修改时解除来源，备注保留；换账号清理旧查询和草稿。保持API白名单。
- RequestDiscoveryTest/IntegrationTest：流协议、上限、身份、批量契约、失败未知、迟到与跨账号、原生选书到申请的真实请求。


### BA-C52 筛选与详情补充

- ApiService/BookRequestModels/BookRequestsViewModel：服务端view与mediaKind筛选、有界分页、条件切换和申请成功后筛选复位。
- RequestListFilters：横向虚拟化筛选项，支持窄屏与大字体；BookRequestsScreen按需打开详情。
- RequestDetailsViewModel/Sheet：新鲜单记录读取、可见范围与终态判断、个人隐藏/恢复、状态冲突清除旧操作、关闭/账号变化清理迟到响应。个人隐藏不调用取消或图书删除。
- RequestDetailsTest/IntegrationTest：契约、权限、筛选竞态、隐藏/恢复生命周期和完整原生交互；证据见VALIDATION.md。


## BA-C53

`SleepTimer.kt` 维护分钟与目标章节模式，`PlayerManager.kt` 接入单调时钟和真实播放状态，`SleepTimerSheet.kt` 提供有界输入及虚拟化章节选择。升级核对目标章节结束、倍速、取消、无效输入和定时期间禁止自动接播。对应SleepTimerTest、SleepTimerUiTest与SleepTimerPlaybackTest。

## BA-C54

`AppSettingsStore.kt`保存设备阅读方向，`ReaderOrientationEffect.kt`控制阅读入口与退出恢复；`ReaderViewModel.progressForOpen`向重建后的EPUB传递当前定位。升级核对Activity重建、当前CFI、首次呈现门控、退出恢复方向及设置持久化。对应ReaderOrientationIntegrationTest、ReaderOrientationSettingsTest。


## BA-C55

AppSettingsStore holds backward-compatible device style defaults; DashboardViewModel combines style flows and seven-day data. HomeShowcase owns bounded carousel layout, preserving homeModes file identity. HomeCustomizeSheet owns scrollable selectors; HomeFigures owns duration charts; optional captionStyle is passed only to home shelves. Upgrade checks: stored enum fallback, custom badges, current read/read-along file IDs, duplicate entries, max 12 items, future/invalid daily rows, unavailable statistics, and narrow-screen selection. HomeModesTest and HomeStylesTest cover the core boundaries.

### BA-C56 — bounded offline catalog queries

DownloadDao display projection and Room Paging dependency, DownloadsRepository paged catalog/SQL summary/batched clear-all, DownloadsViewModel and DownloadsScreen pagination, loading/retry and local-file removal confirmation; SettingsViewModel SQL totals. Preserve these paths during upstream upgrades. Existing player/offline full-record APIs remain available. Native regression: DownloadPagingTest. Official downloads suggestions/filtering/visual acceptance remain pending.

### BA-C57 — native request approval queue

ApiService admin queue/decision routes, BookRequestsViewModel bounded queue mode with ownership/generation guards, BookRequestsScreen permission-gated queue and decision confirmation, and BookRequestModels management permission/decision DTO. Preserve alongside personal requests and discovery. Queue-native/HTTP acceptance and release-selection workflow remain pending.

### BA-C58 — home shelf visibility and ordering

AppSettingsStore persists ordered/hidden HomeShelf values; DashboardViewModel exposes settings mutations; DashboardScreen renders shelves in that order; HomeCustomizeSheet provides visibility and up/down controls. Existing hero/figures/caption and shortcuts retained. HomeStylesTest covers hide/restore/move and existing style behavior. Official drag gesture, library selection and whole-page visual acceptance remain pending.

### BA-C59 — ISBN camera scanning for request lookup

RequestBarcodeButton uses JourneyApps ZXing ScanContract (open source, both flavors), explicit runtime camera permission, EAN13-only capture, 978/979 ISBN checksum validation and query fill without submission. Camera hardware optional. RequestDiscoveryContent retains manual query entry. Preserve manifest permissions, dependency and scanner tests during upgrades. Physical-camera successful capture and search-page scanner placement remain pending.

### BA-C60 — bounded annotation hub and response isolation

NotesViewModel replaces each 30-row page, sends sort direction to server, caps search at server's 200 characters, propagates cancellation and checks account/generation before publishing. NotesScreen exposes previous/next and newest/oldest. Preserve during upgrades. This annotation hub does not implement protected full Notebook APIs.

### BA-C61 — search barcode and result states

SearchScreen reuses ISBN scanner, displays loading and explicit error/retry. SearchViewModel retries current bounded query and propagates cancellation rather than converting failure to empty results. Preserve source-search tab. Regression: SearchViewModelTest. Official browse shortcut/count layout remains pending.

### BA-C62 — bounded search browse categories

SearchBrowseViewModel provides four server-filtered category totals with size=1 queries and replacement 30-book pages; SearchBrowseContent renders two-column category cards and paged book results. Existing search/source tabs retained. Category filters share library query DSL. Dedicated native page/visual acceptance pending; taxonomy genres to follow through /genres endpoint.

### BA-C63 — counted genre browse in search

SearchGenres DTOs and ApiService /genres plus genre-ID books/query routes. SearchBrowseViewModel reads top 30 genres by bookCount and pages selected genre books in bounded 30-row replacements; content renders server counts and retry. Preserve exact genre ID routing and query parameters. SearchBrowseIntegrationTest exercises real HTTP selection and page replacement. Official full visual and all-genres navigation remain pending.

BA-C63 follow-up: genre index replacement pagination and zero-based server page translation, retry and total. Preserve separately from one-based book pages. Native regression covers both levels at normal and narrow large type.

### BA-C64 — server-backed home library selection

AuthSettings retains raw dashboardConfig; ApiService users/me/settings PATCH; HomeLibrariesViewModel loads accessible libraries, merges only libraryIds into fresh config and guards owner/generation. HomeLibrariesSheet is reached from HomeCustomizeSheet and DashboardScreen refreshes after save. Empty selection means all accessible libraries per server scope contract. Preserve unknown dashboard keys/reading goal/widgets. Native save/refresh acceptance pending; no production setting was changed by development checks.

### BA-C65 — home shelf drag ordering

HomeCustomizeSheet exposes per-shelf drag handle with row translation feedback, measured row/gap drop targeting and bounded destination; invokes existing persistent moveShelf path. Up/down controls retained. HomeStylesTest now executes a real handle swipe and verifies resulting order in addition to visibility/button controls. Drag auto-scroll and full visual matching remain separate acceptance items.

BA-C55 follow-up: Week style uses rolling seven-day data/weekday labels, active days, split duration/chart layout and actual annual-goal labels. Preserve date-window/overflow tests and null-data distinction. Official projected count is not provided by annual-goal DTO.

BA-C52 follow-up: RequestDiscoveryViewModel/Content support combined media lookup with per-row audio identity and bounded40 total. Preserve media-aware deduplication, availability and selection. Regression RequestDiscoveryTest. Single-media compatibility retained.

BA-C52 follow-up: optional author in request discovery state/UI/stream query, including author-only lookup. Preserve field-specific parameters and cancellation on edit. Extended RequestDiscoveryTest and native single/both flows verify it.

### BA-C66 — native book detail overflow entry

BookDetailScreen top overflow reuses status/download/collections and exposes share-link/open-web actions. ImageUrls.bookWebUrl preserves server prefix/port while stripping userinfo/query/fragment. Primary read bar and custom detail tabs/editions/comments/follow retained. BookWebLinkTest covers link privacy/prefix; native overflow click acceptance pending. Does not replace native edit/refresh/delete requirements with web entry.

### BA-C67 — confirmed native metadata refresh

ApiService refresh-metadata POST, repository adapter, BookDetailViewModel permission/owner/in-flight guard and reload, detail menu confirmation/progress/failure state. Server permission and library editor/lock policy remain authoritative. DetailOverflowIntegrationTest checks hidden unauthorized action, cancellation zero calls and one confirmed call using isolated server. Native edit/delete/email remain separate outstanding actions.

### BA-C68 — native common metadata editor

BookMetadataEditor edits title/subtitle/authors/description/publisher/language/year/pages/ISBN/genres/tags. Builds changed-only JSON, null/empty-list clear semantics, newline list parsing and numeric/length validation. ApiService/repo/ViewModel PATCH with permission/owner/in-flight guards; success closes/reloads, failure retains draft. Preserve unknown/unexposed metadata by never sending it. Advanced series/provider/custom fields remain pending.

### BA-C69 — explicit native email book submission

BookEmailViewModel/Sheet load visible existing recipients, require explicit selection and permission, select an eligible ebook file or recipient-format preference, and POST email/send. Preserve owner/generation/in-flight guards, retained selections on failure and queued-count receipt. Server acceptance is not delivery confirmation. No real messages sent by validation. Groups/providers/templates/logs and recipient management remain separate work.

### BA-C70 — confirmed server library deletion

Detail overflow requires library_delete_books/superuser, explicit title/file/reading-record irreversible confirmation, blocks repeated submission, retains dialog on failure and navigates back only after successful DELETE books with one explicit bookIds ID. Metadata writes and deletion are mutually guarded. Server remains authoritative for library access and file cleanup. Offline local removal remains its existing separate action. No production delete performed.

BA-C66 layout follow-up: detail hero uses measured cover intrinsic ratio within bounded width/ratio, centered serif title, no duplicate toolbar title, read button file format, and permission-aware rating/language/genre summary. Existing custom editions, files, follow/comments and reading actions retained. DetailSummaryTest tests permission-gated rating; detail HTTP fixture now emits a known portrait cover and full-screen screenshot.

### BA-C71 - library presentation and direct navigation

BookGrid opts into libraryStyle BookCard: original cover fit/bottom alignment, series index/dark format badge, single-line title/aligned captions. Compact/home defaults retained. LibrariesScreen direct field/direction sort uses existing query persistence. LibraryHubScreen search navigates native Search. Paged queries and custom sources/scopes retained. Overflow view modes/grouping/bulk selection remain pending.

### BA-C72 - persistent library display controls

Per-library StoredFilterPrefs now includes backward-compatible display defaults: grid/list,2/3columns,title/author visibility. LibraryDisplayMenu shares LibrariesViewModel with list; paged list rows retain cover/update markers. Resume requests regenerate pager in ViewModel. Preserve old filter/sort values on display save. Grouping/bulk actions remain open.

### BA-C73 - server-paged series grouping

Library display persists groupSeries. BookQuery sends collapseSeries=true only when enabled; server total/paging remains authoritative. CollapsedSeriesInfo/seriesId retained, grouped cards show series name/count and route to series callback when present. No local page-only grouping. Display changes unrelated to grouping do not rebuild pager; resume generation remains part of query identity. Native series destination acceptance pending.

### BA-C74 - 3.11 readonly deletion and explicit detail return refresh

BookDetail.libraryReadOnly selects record-only deletion explanation; original files remain for readonly libraries. Ordinary deletion text defers related history retention to server policy. Native deletion permissions/cancel/failure/retry still enforced. MainShell returns a saved-state refresh notification for normal/two-pane detail closure; LibraryHub consumes it and LibrariesScreen recreates pager. Native series destination/back and combined narrow regression passed. Keep navigation result and lifecycle refresh paths when upgrading.

### BA-C75 - personal-rating fractional offline queue

Room10 adds pending_personal_ratings with server/user/book composite ownership and REAL rating, leaving legacy integer queue unchanged. MIGRATION_9_10 only creates new table. PersonalRatingRepository validates values, persists before upload, overlays pending exact value, acknowledges matching timestamp and retries in32-row batches capped at8 batches. SyncWorker flushes both queues. UI/capability connection pending.

BA-C75 UI follow-up: BookDetailViewModel negotiates personal-book-rating/half-star-ratings once, keeps canEditMetadata separate from canRate, overlays scoped queue and routes personal writes to new repository. PersonalRatingDialog rounds slider steps before save. DetailSummary reads ratingExact. Preserve401 pending writes; report/drop exact rejected403 entry, keep408/429/server failures queued. Capability cold-offline cache and end-to-end personal HTTP acceptance pending.

BA-C75 offline capability follow-up: RatingCapabilitiesStore stores verified AppInfo per hashed server/user identity; PersonalRatingRepository refreshes capability cache or reuses known transport-offline capabilities without version guessing. Cache IO leaves main thread. Preserve expected-owner capture before write mutex and capability-response owner check.

BA-C75 HTTP follow-up: preserve explicit personal-rating JsonNull under network explicitNulls=false; convenience Double DTO maps to JSON number/null. Personal ViewModel save captures expected owner and suppresses old-account completion updates. Native normal/narrow actual HTTP save/retry/clear verified.
