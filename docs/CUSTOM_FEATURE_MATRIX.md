# Android 定制实现状态

2026-11-30 当前状态：官方 iOS 1.12.0 全面对齐仍在实施，原 1.1.0 为历史正式包。新旧功能的实施与验收状态以 [当前验收清单](IOS_112_ACCEPTANCE.md) 为准；以下历史记录不代表新目标已全部完成。


更新于 2026-11-14，候选 `0.9.0-custom.2`，版本码 `902`，基于上游 `v0.9.0`。

| 编号   | 状态                       | 验证与限制                                                                                                           |
| ------ | -------------------------- | -------------------------------------------------------------------------------------------------------------------- |
| BA-C01 | 已实现，自动检查通过       | 中英文资源和占位符覆盖检查通过                                                                                       |
| BA-C02 | 已实现，模拟器验证通过     | 字体目录、下载、缓存、账号隔离和 WebView 本地加载通过，中文字体真机字形待验收                                        |
| BA-C03 | 已实现，模拟器验证通过     | 字号、行段字距、边距、加粗、缩进与对齐，修复分页边距单位错误                                                         |
| BA-C04 | 已实现，模拟器验证通过     | 工具栏、进度、章节导航、目录和设置入口                                                                               |
| BA-C05 | 已实现，部分待实机         | 亮度恢复、常亮和状态显示代码完成，机型行为待验收                                                                     |
| BA-C06 | 已实现，单元测试通过       | 并发进度保存、日志检查点、离线和登录失效保留重试，群晖3.7隔离日志接口通过，手机端验收待完成                          |
| BA-C07 | 已实现，包签名检查通过     | 兼容标识、签名与版本码，实际覆盖安装待手机验收                                                                       |
| BA-C08 | 部分继承                   | EPUB/MOBI/AZW3/FB2 使用现有流式引擎，PDF/漫画/有声书独立引擎，TXT 原生阅读见 BA-C30                                       |
| BA-C09 | 继承现有功能               | 书架、搜索、下载、书签和笔记，未穷举全部真机场景                                                                     |
| BA-C10 | 已维护                     | 需求、剩余事项、补丁、上游同步与验证记录                                                                             |
| BA-C11 | 已实现，模拟器验证通过     | 紧凑设置、独立字体与间距面板、底部导航，窄屏大字号回归单列                                                           |
| BA-C12 | 已实现，模拟器验证通过     | 封面作者、详情/目录/金句/笔记页签、当前章、搜索、倒序与定位，10,000 章平铺测试通过                                   |
| BA-C13 | 已实现，功能验证通过       | 正文预缓存、卷页/覆盖、前后与滑动翻页、单张限尺寸快照和释放，按住/拖动/松手/取消通过，真机流畅度待验收               |
| BA-C14 | 已实现，模拟器验证通过     | 音量键、自动翻页与滚动、暂停和间隔配置                                                                               |
| BA-C15 | 已实现，模拟器验证通过     | 护眼绿同步正文与面板，日夜切换及时间、电量、进度显示                                                                 |
| BA-C16 | 部分完成                   | 已按参考图重做紧凑行、配色和目录页签，纸纹/柔光预设可选，手机视觉与流畅度待验收                                      |
| BA-C17 | 已实现，模拟器回归通过     | 旧版首屏字体就绪断言失败，新版首次打开及重新进入通过，非零阅读位置恢复通过                                           |
| BA-C18 | 已实现，模拟器回归通过     | 小幅拖动不移位、连续翻页解锁通知、纯正文缓存和输入响应测量通过                                                       |
| BA-C19 | 已实现，模拟器回归通过     | 各章节独立字体等待、所选字重、真实WebView跨章检查通过，手机中文家族待验收                                            |
| BA-C20 | 已实现，HTTP与单元回归通过 | CFI/百分比上传、网页回退接续、离线排序、时钟偏差与屏幕位置比较通过，真实NAS3.7公共接口联调通过，手机与网页接续待验收 |
| BA-C21 | 已实现，模拟器交互通过     | 按住800ms保留纸张、不提前提交进度、松手提交与拖回取消通过                                                            |
| BA-C22 | 已实现，页面组件与构建通过 | 目录封面/书名跳转复用实际详情路由，组件点击回调通过，完整用户导航待手机验收                                          |
| BA-C23 | 已实现，模拟器组件通过     | 首页5个入口、书籍概览、正确格式继续阅读、服务端记录摘要及更多通过                                                    |
| BA-C24 | 已实现，双变体安装检查通过 | BookOrbit中英文名称、普通及圆形蓝白图标通过，旧包两项断言均复现失败，手机桌面显示待确认                              |
| BA-C25 | 已实现，群晖部署验收通过   | 共享书评、章节评论和段评、回复、权限、游标和幂等；3.7隔离书评/回复、普通及窄屏Android通过，手机联调待完成            |
| BA-C26 | 已实现，回归通过           | 统一一位小数、本机待写检查点、最近阅读格式的书架进度；群晖0.6%详情/书架核对通过                                      |
| BA-C27 | 已实现，模拟器引擎通过     | 实际重排页码、逐章后台测量、前台有效阅读累计、基于实际速度的剩余时间                                                 |
| BA-C28 | 已实现，模拟器引擎通过     | 常规/粗体共同等待，顶部标题同步绘制，并发引用计数及显式导航排队                                                      |
| BA-C29 | 已实现，群晖隔离联调通过   | 3.7公共进度、智能书架与统计DTO，3.5回退及错误保留，真实Retrofit联调通过                                              |

测试数量、摘要、模拟器条件与测量值见 `VALIDATION.md`。功能完成、构建通过和手机体验验收分别记录。

## 0.8整合核对

BA-C01至BA-C29逐项沿用上表状态，未把待办改为完成。与旧定制提交8cf2da7逐文件核对，14份关键定制实现哈希保持一致，包括字体门控、章节加载、卷页、排版、进度仓库、评论面板和详情页面。目录布局额外修复，阅读会话保留定制串行发送并合入官方账号归属逻辑，接口在Hilt入口统一适配。证据和文件摘要保存在本机忽略的app/build/reports/custom8-validation.json。

Room 5至8和7至8均经模拟器实际数据库验证。下载文件、文字与音频位置、待写评分/状态、批注和阅读会话保留。Full与F-Droid两变体均通过，用户手机的覆盖安装仍待实测。


## 0.8.0-custom.2新增项

| 编号 | 状态 | 验证与限制 |
| --- | --- | --- |
| BA-C30 | 已实现，本机与WebView回归 | 编码、章节、字体、CFI恢复及服务端生成的EPUB结构互开，使用合成测试书。真实手机行为后置。 |
| BA-C31 | 已实现，模拟器页面与域名读取 | 已入库标记、重复选择和任务删除交互；线上3.8部分关键词返回10条番茄结果，书名、简介、作者、封面齐全，封面代理200。本轮未在生产重新提交真实整本下载。 |
| BA-C32 | 已实现，模拟器接口回归 | 离线队列、全局/单书、重置、账号隔离和只PATCH变化字段。线上账号排版读取接口200。真实手机与网页共同修改排版仍待验收。 |
| BA-C33 | 已实现，回归通过 | 版本保护替换、明确导入选择、账号缓存隔离和中断文件清理。 |
| BA-C34 | 已实现，原生模拟器验证 | EPUB/TXT的原生TTS、语速、音色、定时停止、跨章、后台媒体控制、CFI和完结进度通过。真实手机的语音质量、引擎兼容和熄屏体验待验收。 |
| BA-C35 | 待实现 | 下载格式和音频章节选择。 |
| BA-C36 | 待实现 | PDF批注/书签及CBR/CB7离线。 |
| BA-C37 | 待实现 | 自定义背景、章节字数与评论未读。 |

原有BA-C01至BA-C29的真机待验项继续保留。USB连接排查已按用户指示结束。


## 0.8.0-custom.3问题回归

| 编号 | 状态 | 验证与限制 |
| --- | --- | --- |
| BA-C38 | 已实现，原生模拟器回归 | 约26MB中文字体跨章文件读取由11次降为1次。EPUB/TXT打开后选字体并仿真跨章、常规/粗体字体与大小标题就绪通过。快速切换的旧加载结果、字体释放和TXT共享资源引用另有JS回归。手机流畅度继续保留为待验项。 |

BA-C19、BA-C21、BA-C27、BA-C28和BA-C30同时适用此修复，原有完成及待办范围继续按上表跟踪。


## 0.9.0-custom.1整合核对

| 编号 | 状态 | 验证与限制 |
| --- | --- | --- |
| BA-C39 | 已实现，双变体与模拟器回归通过 | 上游13个提交、45个文件的行为已整合，版本号和重复接口按现有兼容架构处理。新增17项资源补齐中文。Android Auto服务、离线搜索、播放、语速、跨文件章节、封面权限与窄屏通过。真实车机和语音提供商验收后置。 |

BA-C01至BA-C33及BA-C38逐项核对后保留原状态。84份阅读器、评论、书源、详情和主题实现与181341b逐文件一致，证据为app/build/reports/custom9-validation/custom-preservation.json。BA-C29改用ReadingWidgetsRepository合并两个统计组件请求，进度和智能书架仍经CompatibleApiService兼容。3.5回退、3.8正常/部分失败结果、权限错误与取消均有回归。线上3.8批量统计200，智能书架列表为空，实际分页由隔离HTTP验证。

Full与F-Droid各388项JVM、JS45项、637项资源、普通29项、窄屏12项与F-Droid品牌/迁移4项通过。BA-C34至BA-C37继续待实现，手机体验和跨端实际操作保留原验收边界。


## 0.9.0-custom.2朗读与分页

BA-C34已接入ReaderScreen正常入口，使用系统语音引擎，支持读取本地EPUB/TXT与后台跨章，保留CFI同步。原生测试通过独立测试APK的静音语音服务验证系统绑定、播放完成回调、暂停续播、通知媒体会话、后台接续和完成进度。测试服务仅存在androidTest源码中。

BA-C38保留中文字体只读取一次的回归，新增交互期间暂停后台分页与空闲后继续的验证。实际模拟器仍有慢帧，真机性能继续待验收。BA-C35至BA-C37保持待办。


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


2026-11-28 custom.5验收：BA-C43至BA-C46已实现，Full/F-Droid各403项、Android15模拟器14项、JS53项与717项资源校验通过。两种变体Lint和同签名Full release通过。实际手机覆盖安装、实际音色/音频及官方界面逐页对照尚未完成。


## 1.0.0：官方 Android 视觉对齐（BA-C47）

统一首页、书库分类菜单、书籍详情、下载、搜索、更多、设置、笔记和播放器的圆角、字级、间距及浅深色主题。默认底部导航改为首页、书库、下载、搜索、更多，旧默认配置自动迁移，用户自定义配置保留。详情采用居中封面、主阅读按钮和阅读状态/下载/书架三个操作卡；原有追更、书源、版本切换、中文阅读器、PDF批注、离线漫画、Read Along与播放队列继续保留。书源入口按服务器权限显示，可在更多或自定义导航中打开。

对照的是第一方 Android 支持库中的公开真实截图，不把社区客户端 v0.9.0 当作第一方界面：
- [详情与三个操作卡](https://github.com/bookorbit/bookorbit-android-support/issues/45)
- [有声书详情](https://github.com/bookorbit/bookorbit-android-support/issues/63)
- [圆角分组与轨道背景](https://github.com/bookorbit/bookorbit-android-support/issues/51)
- [书库标题与分类菜单](https://github.com/bookorbit/bookorbit-android-support/issues/20)
- [书库分类下拉](https://github.com/bookorbit/bookorbit-android-support/issues/29)

采用相同的主要布局与 Material 视觉语言；动态配色随壁纸变化，没有宣称与所有设备截图逐像素一致。版本为本定制客户端 1.0.0，版本码1000，不代表第一方 Android 的版本号。升级继续使用 com.bookorbit.compat 和既有签名。


## iOS Premium对齐基准

用户已指定使用iOS Premium作为后续能力基准。BA-C48高级朗读、BA-C49高级活动洞察、BA-C50外观风格与图标登记为待实现/核对；无限离线下载已有，Apple Watch按平台专属项处理。逐项状态和来源见[对齐清单](IOS_PREMIUM_PARITY.md)。本次需求登记不改变1.0.0已验收包，也不把计划项标记完成。


## 1.1.0 Premium能力补齐（BA-C48至BA-C50）

- BA-C48：服务端已配置音色、语言筛选、试听、0.5至4倍速和有界长文本合成；音频逐片临时读取，单片最多32MiB，暂停、退出及换账号取消并清理。保留系统TTS与SMIL Read Along。服务端提供方在网页设置/管理/语音合成中配置，客户端不存储提供方API密钥。
- BA-C49：当前年与上一年的阅读回顾、月度趋势、活跃日均时长、可点选日历和真实成就及进度。普通用户统计请求最多732天，按年份过滤；成就列表虚拟化。部分接口失败显示不可用，不伪造为零数据。
- BA-C50：星轨、纸韵、森境、深蓝四套全局风格和预览，兼容浅深色及动态配色；经典/银色/森境/深蓝四种桌面图标，保持主Activity可访问和唯一启动项。

具体对齐边界见[Premium清单](IOS_PREMIUM_PARITY.md)，测试结果和设备验收范围见VALIDATION.md。新功能不自动把历史其他定制待办标为完成。


2026-11-30：BA-C52 原生图书请求已接入开发分支，提供手动申请、我的请求分页/筛选、真实状态、到书跳转和取消确认。与书源下载分别保留。元数据查找、扫描与审批尚未在此阶段完成，不能当作官方完整 Find/Mine 对齐。参考顺序更新为官方 Android 页面优先、iOS Premium 查漏；完整边界见 IOS_112_ACCEPTANCE.md。


BA-C52 后续补充：元数据查找、单来源20条有界流、馆藏/已有请求一次批量核对、选定版本带来源身份提交已实现。手动改身份字段解除来源编号，换账号清理旧结果。图书请求仍独立于书源下载。未改服务端SPK，最终APK只归档到群晖目录；扫码、审批及资源选择仍未在本阶段完成。


BA-C52补充：我的请求支持服务端状态分组及介质筛选，单条详情按需读取，个人隐藏/恢复记录。隐藏不取消下载、不删除书；普通用户仍由请求访问权限及服务端可见范围约束。筛选保留20条分页，并回归条件竞态、隐藏状态冲突、详情关闭和账号变化。扫码与管理审批等剩余项继续独立核对。


- BA-C53：自定义睡眠分钟和后续章节结束暂停，单调计时、倍速剩余时间及虚拟化章节列表；JVM与实际Media3播放测试通过，未覆盖所有实体设备。
- BA-C54：阅读页专属方向偏好与旋转CFI恢复；API35真实Activity重建、设置持久化、退出恢复及窄屏测试通过。无服务端变更。


- BA-C55: configurable home current-book layouts, reading-summary layouts and shelf captions, implemented against the installed official Android reference. Automated tests do not establish complete visual parity; remaining official home content controls are listed in OFFICIAL_ANDROID_GAPS.md.

| BA-C56 | Download list projection/paging, SQL storage totals, bounded clear-all IDs and removal confirmation | Implemented; dual JVM/Lint/build and isolated native DAO regression passed; full downloads page parity pending |

| BA-C57 | Native admin request queue and pending approve/reject confirmation | Dual JVM/Lint passed; dedicated queue native/HTTP acceptance pending |

| BA-C58 | Persistent home shelf visibility and ordering controls | Full/F-Droid JVM/Lint and 3 native tests in normal/320dp large type passed; official drag and library selection pending |

| BA-C59 | Request lookup ISBN camera scanner | Both JVM/Lint passed; generated EAN13 decode and real scanner Activity cancellation passed; physical capture pending |

| BA-C60 | Bounded notes hub paging, sorting and cancelled/account response isolation | Both JVM/Lint passed; dedicated native UI acceptance pending; full Notebook API attestation constraint remains |

| BA-C61 | Search ISBN scanner, loading/error/retry states | Dual JVM/Lint passed; browse/count and native page acceptance remain open |

| BA-C62 | Search reading/finished/audio/comic browse cards with server totals and bounded pages | Full/F-Droid JVM/Lint and Full build passed; native/visual and genres pending |

| BA-C63 | Search genre chips with server book counts and ID-based book pages | Full/F-Droid checks and native HTTP interaction passed; full visual/all-genres acceptance pending |

| BA-C64 | Home library selection using server dashboardConfig scope | Dual JVM/Lint and Full build passed; native settings/save-refresh pending |

| BA-C65 | Home shelf drag handles sharing persistent order setting | Dual JVM/Lint, Full build and 3 native tests in normal/320dp large type passed |

| BA-C66 | Detail overflow with existing actions, safe share link and web details | Dual JVM/Lint, Full build and 3 original detail tests passed; new overflow/native management acceptance pending |

| BA-C67 | Native metadata refresh confirmation and progress/error state | Dual JVM/Lint and two native permission/confirmation tests passed; provider changes/error recovery pending |

| BA-C68 | Common native metadata editor with changed-only save and retained failed draft | Dual JVM/Lint and native failure/retry passed; narrow and advanced fields pending |

## BA-C69 原生邮件发送入口

详情菜单按 email_send 权限显示；明确选择既有收件人，支持默认格式或指定电子书文件，确认后提交，失败保留选择，成功仅显示服务端入队数。单元测试与本地 HTTP 原生交互通过；未向真实地址发送邮件，群组、提供商、模板和发送日志尚未补齐。

## BA-C70 原生服务端删除

详情页按权限显示服务端删除，确认书名、文件和阅读记录的永久影响，取消不提交，失败保留详情与提示，成功才返回。Full/F-Droid JVM与Lint、隔离原生权限/取消/503重试/204成功两例通过。未删除生产图书。

BA-C71: library-only original cover fit, series index, direct sort and native search; tested actual navigation and return refresh. Compact/home defaults retained. Overflow view/grouping/selection acceptance pending.
