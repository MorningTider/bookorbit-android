# Android 阅读器验收记录

## 2026-11-30 请求筛选、详情与个人记录

开发分支在2808e2d之后补充，仍未发布新正式APK或改动服务端SPK。

- Full/F-Droid各450项JVM通过，0失败、0错误；新增服务端view/mediaKind契约、分页复位、迟到页面不覆盖新筛选、按需详情、终态/权限、个人隐藏恢复、状态冲突和关闭/换账号清理。
- 双变体Lint均0错误、65警告、2信息；中英文资源891项覆盖及格式参数检查通过。Full调试应用与原生测试包构建通过。
- 最终普通屏幕请求3项通过，320dp、1.3倍字体3项通过，覆盖筛选/详情/隐藏恢复、元数据查找选书申请与原有手动申请。使用隔离MockWebServer，测试断言隐藏/恢复未调用取消或图书接口。
- 请求详情固定标题与关闭入口，内容滚动；只读ISBN/语言/备注使用独立字段文案。详情网络错误要求刷新，不沿用提交申请时的提示。截图在Android弹层窗口渐入结束后采集，避免误把过渡帧当成透明样式。
- [详情窄屏截图](testing/mobile-reference-work/request-details-narrow.png)为合成测试数据。生产数据、用户手机和官方全部页面逐项对照尚未由这些测试覆盖。
- 记录与升级适配继续归入BA-C52。完整移动端对齐仍按IOS_112_ACCEPTANCE.md逐项推进，不将本批功能计为全部官方能力已完成。


## 2026-11-30 元数据查找与版本申请补充

仅修改Android客户端，未修改或部署服务端SPK。群晖installer目录仅是最终APK存放位置；本轮仍是开发分支，版本号和既有正式APK不变。

- Full/F-Droid各443项JVM通过，0失败、0错误、0跳过；新增流协议/候选上限/身份不可截断、来源选择、批量馆藏核对、核对失败未知、账号切换与迟到响应验证。
- 两变体Lint均0错误、65警告、2信息；中英文860项资源覆盖和参数核对通过。Full调试应用及设备测试包构建通过。
- 主导航/外观、元数据选书申请、原手动申请3项综合通过；最终请求流程普通屏幕2项、320dp/1.3倍字体2项通过。键盘收起补充断言1项通过。
- 原生测试使用隔离MockWebServer，经过真实MainActivity入口和认证网络栈，核对候选流、20条请求参数、一次批量馆藏判断、已有/已关注提示、双作者和来源编号进入真实提交请求。没有向生产服务器提交申请。
- 查找按钮收起焦点，避免键盘挡住结果；修改查找条件会取消并清除旧结果。图书身份字段人工修改后解除来源编号，备注编辑保留。
- [窄屏结果截图](testing/mobile-reference-work/request-discovery-narrow.png)为合成数据。元数据查找已补充；条码扫描、审批、资源选择和官方完整页面对照仍未完成，不宣称全部官方功能一致。


## 2026-11-30 官方移动端参考开发分支

当前分支 codex/mobile-ios-112-parity，基线71c4bb9，版本号仍为1.1.0。当前记录仅为开发阶段验证，不代表全部官方页面、功能已对齐，也未生成或替换群晖正式包。

- Full/F-Droid 各435项JVM测试通过，0失败、0跳过。
- JS阅读器58项通过；中英文资源847项覆盖与格式参数检查通过。
- 两变体Android Lint均0错误、65警告、2信息；现有警告未清零。Full调试应用与设备测试包构建通过。
- 既有原生综合15项通过，覆盖首页真实文件模式、部分离线音频、EPUB/TXT字体与字数、评论及水位、私有背景图像素、Read Along及数据库升级。格式下载另有2项真实WorkManager测试通过。
- 最新代码主导航/外观及图书请求正常屏幕2项通过；320dp、1.3倍字体下的请求完整流程1项通过。请求测试经过MainActivity的真实入口和Retrofit，核对20条分页、提交后订阅提示、取消确认与不请求删除远程文件。窄屏首次发现提交结果留在屏幕外，已改为返回我的请求并滚到提示，复测通过。
- 原生截图为模拟器合成数据，[窄屏请求页面](testing/mobile-reference-work/requests-narrow.png)。用户手机覆盖安装、真实服务器跨端联调及官方Android全部页面对照仍需单独验证。
- 测试使用隔离网络和数据，没有取消或创建生产请求，没有覆盖用户书籍。公开参考锁定、范围和剩余项见IOS_112_ACCEPTANCE.md、OFFICIAL_ANDROID_REFERENCE.md。


## 2026-11-13 自定义字体跨章节卡顿修复

当前自用包为 `0.8.0-custom.3`，版本码803，功能对应BA-C38。用户复现条件为设置文字字体后翻到下一章节。原版本为custom.2及提交99937ac。

### 修改前复现

在API35原生WebView使用26,273,008字节的系统NotoSerifCJK测试字体与合成六章TXT。五次直接章节跳转分别耗时[2814, 2508, 2740, 1562, 2401]ms，前台章节与后台页码测量合计读取同一字体11次。新回归断言每组字体只读取一次，在旧版实际失败。

旧实现向每个独立章节和隐藏测量文档注入URL形式的CSS字体，每个文档重新加载。字体处理仍在章节显示前同步等待，大型中文字库把等待放大到秒级。

### 修复与同条件复测

同一字体组的FontFace加载Promise和解码结果由前台章节与后台页数测量共享，再注册进各文档的FontFaceSet。继续等待正文、粗体标题、斜体和书内字体就绪。字体选择发生变化时丢弃旧加载结果，释放本阅读器注入的旧字体，保留书内字体。字体请求失败可重试。

- 独立复测同一TXT的五次直接跳章为[21, 20, 21, 21, 30]ms，字体读取1次。最终完整回归中该项为[131, 159, 455, 215, 156]ms，读取仍为1次。耗时随模拟器负载变化，记录两轮原始值。
- 先打开书、选择字体，再从章末仿真翻入下一章的EPUB为[386, 531, 511, 379, 383]ms，TXT为[629, 575, 505, 369, 431]ms。这些值包含卷页动画及原生显示确认。两者字体均读取1次，正文与大小标题均检查字体就绪。
- 新回归还暴露TXT章节URL在前台与后台分页同时使用时被提前回收，导致加载文档为空。已增加独立引用计数，最后一个使用者释放时才撤销URL，JS和原生TXT仿真跨章均通过。

### 完整回归

Full与F-Droid各341项JVM测试通过，零失败、零错误、零跳过。JS45项、中英文620项资源与参数检查通过。Full常规22项、320dp窄屏及1.5倍字号12项、F-Droid品牌和数据库迁移4项通过。APK、原生测试包及双变体Lint均通过，Lint保留零错误、145项既有警告和1项提示。模拟器恢复Full及原有显示设置。

最终既有卷页测量采集65帧，输入至首个纸张绘制10.70ms，总帧耗时中位数134.32ms，P95为170.12ms。模拟器仍有慢帧，手机实际帧率和此复现条件下的手感继续保留为待验项。该轮未进行用户手机安装。

### 安装包

| 变体 | SHA-256 |
| --- | --- |
| Full | 0ba5513c4df7445eee5776364708915337052abc80bfa33ffd585eb3b838cb53 |
| F-Droid | 8c1957bc122ae134fa369639f1a7607487b73629fb8918e58eeccd5bb8e98a11 |

自用包位于 `app/build/outputs/custom/BookOrbit-0.8.0-custom.3-zh-CN.apk`。沿用原中文包的本机调试签名，证书SHA-256为 `bbbb7c5af72d6774bf27930206d530b0ac09bd32a4c2402ebf77823c4779e983`。源码资产与两个APK内的bridge、字体加载和TXT文件逐字节核验一致。

前后原生测试、字体读取与耗时JSON、完整回归日志、包摘要保存在Git忽略的 `app/build/reports/custom3-validation`。

## 2026-11-12 服务端3.8与custom.2

当前自用包为 `0.8.0-custom.2`，版本码802，应用标识 `com.bookorbit.compat`。沿用官方Android v0.8.0基线，域名接口确认线上服务端为v3.8.0。功能对应BA-C30至BA-C33，后续项目继续列在需求和剩余清单中。

- Full与F-Droid各341项JVM测试通过，零失败、零错误、零跳过。JS41项通过，中英文620项资源与格式参数检查通过。
- 双变体APK、原生测试包和Lint构建通过。Lint各为零错误、145项既有警告和1项提示。`git diff --check`通过。
- Full常规19项原生测试通过，覆盖阅读交互7项、真实WebView引擎2项、排版同步1项、书籍体验3项、评论1项、书源页面1项、品牌2项和Room迁移2项。
- 320dp宽度、1.5倍系统字号下12项交互通过。修复评论错误内容挤出发送按钮的问题，保留错误、重试、回复和删除。书源检索、已入库标记、重复附加、任务记录删除均经实际Compose交互验证。
- F-Droid安装后4项品牌及数据库迁移测试通过，完成后模拟器恢复Full，尺寸、密度与系统字号恢复原值。旧0.6中文包使用的签名一致，手机覆盖安装按用户安排后置。
- TXT使用合成GB18030原文，检查目录、跨章、字体与护眼排版、非零CFI恢复。相同CFI在符合服务器生成结构的EPUB中解析为相同原文，锚点落在当前重排页可见范围。JS另外覆盖UTF-8、UTF-16、长行、长章节和非法文本。
- 排版同步经真实隔离HTTP验证全局默认、单书差异、清除覆盖、离线持久队列、关闭页面继续保存和账号隔离。新增离线缩进恢复回归，网页 `textIndent` 转为Android本地 `paragraphIndent` 后持久保存。仅PATCH共享字段的变化，保留网页其他设置。
- 书源使用服务器启用的来源和默认下载目标。多个可用书库且默认目标未配置时要求用户选择。封面使用服务器代理；重复替换携带当前文件SHA-256；任务删除只调用记录端点。

### 域名接口验证

通过已登录浏览器访问 `https://jch2w.com:8926`。健康、版本、认证用户、书源状态、任务、排版默认、书库及默认目标接口均返回200。当前番茄已启用，起点关闭；部分关键词“我在”返回10条结果，10条均包含书名、作者、简介和封面。封面代理另一次读取返回200及image/png。

这轮使用生产只读接口和正常刷新会话。任务提交、取消、重试、删除和文件替换使用隔离MockWebServer验证，生产整本下载未重新提交。用户手机与真实网页共同修改排版和接续阅读仍需实机验收。SSH不可达时按用户指示改用域名验证。

### 卷页绘制记录

首次完整复验发现点击卷页在WebView排版阻塞时，基于墙钟的动画可能跳过中间纸张帧。改用 `postOnAnimation` 调度，单次推进上限32ms，保留系统关闭动画、取消恢复、导航就绪和超时回收。测试通过实际OnDraw观察中间纸张帧，并继续检查按住800ms、松手提交、拖回取消和连续正反翻页。

最终API35模拟器采集64帧，输入至首个纸张绘制约18.91ms，总帧耗时中位数101.39ms，P95为151.14ms，最大184.75ms。绘制耗时中位数0.78ms，记录的帧间隔中位数33.33ms。64帧超过16.7ms，模拟器仍有慢帧，真机流畅度保留为待验项。

### 当前安装包

| 变体 | SHA-256 |
| --- | --- |
| Full | 8dd51b714810823840fedd0caf458822b90a32d2495cd439551bdf958fc22e59 |
| F-Droid | cf3771090c467fe629fea81137e340c3ee4a6a2cee8cc8d5c0cf6181ab26bdd3 |

自用Full包为 `app/build/outputs/custom/BookOrbit-0.8.0-custom.2-zh-CN.apk`。证书SHA-256为 `bbbb7c5af72d6774bf27930206d530b0ac09bd32a4c2402ebf77823c4779e983`。沿用本机调试签名，APK留在Git忽略的构建目录。

原始日志、域名摘要、截图、帧记录和包摘要位于 `app/build/reports/custom2-validation`，构建日志另存本机临时目录。BA-C34至BA-C37所列朗读、精细下载、PDF与漫画增强及自定义背景等仍待实现。

## 2026-11-12 官方0.8整合

当前候选为 `0.8.0-custom.1`，版本码801，应用标识com.bookorbit.compat。基于官方v0.8.0提交9cbc76a7c8b1a5a4e6453484ee46eba768b1a6d1，服务端为群晖原生3.7.0-10044。

- Full与F-Droid各328项JVM测试通过，零失败、零错误、零跳过。JS兼容和阅读交互33项通过，中英文568项资源及格式参数检查通过。
- 双变体APK、原生测试包和Lint通过。两种Lint均零错误、145项既有警告和1项提示。
- Full常规屏幕16项原生测试通过，覆盖品牌2项、阅读交互7项、WebView引擎1项、书籍体验3项、评论1项及Room迁移2项。
- 320dp宽度、1.5倍系统字号下11项交互通过。首轮复现英文倒序文字导致章节数量逐字换行、列表被挤出。修复后当前章节定位、目录搜索、底部导航及评论全部通过。评论测试移除对系统中文语言的依赖。
- F-Droid安装后4项品牌与旧数据库迁移测试通过。Room5至8和7至8保留下载路径与字节、文字/音频位置、待写状态与评分、阅读会话和批注。旧队列归属为null，按官方兼容行为保留。
- Server37IntegrationTest在实际群晖PG18独立数据库和普通套件账号服务上通过。使用生产Retrofit及Hilt适配入口，验证公开CFI/百分比双向读写和主动回退、智能书架、批量统计、Android阅读会话、书评及回复。测试图书为自制EPUB，临时账号、数据库、角色、凭据与进程已删除。
- 本轮使用了实际NAS接口，网页位置由公共接口模拟写入。用户手机和浏览器界面的联合操作、断网恢复及真机性能仍待验收。
- 14份关键定制实现与旧custom.7逐字节一致。阅读会话保留串行写入并接入官方账号归属，新增账号切换回归。需求矩阵逐项保留既有完成与待验状态。

### 当前产物

| 变体    | SHA-256                                                          |
| ------- | ---------------------------------------------------------------- |
| Full    | 377bce39c881fc1976489332bfbd14a7890404ce60578edf733df660eda9e02e |
| F-Droid | 494faae2ccf71421205d0ba2b4958ed5797007b55390ecd291edd263020030c1 |

自用Full包位于app/build/outputs/custom/BookOrbit-0.8.0-custom.1-zh-CN.apk。沿用旧0.6.0中文包的本机调试签名，证书SHA-256为bbbb7c5af72d6774bf27930206d530b0ac09bd32a4c2402ebf77823c4779e983，版本码支持覆盖升级。用户手机的真实安装和数据保留尚待验证。

### 本轮帧记录

API35、宿主GPU模拟器采集105帧，输入至起动31.13ms，总帧中位数17.59ms、P95为30.57ms，最大34.55ms。105帧超过16.7ms预算，仍存在慢帧，不能据此宣称真机流畅度已达标。测试检查按住纸张、松手提交、取消恢复和跨章字体门控，实际中文字体及触控表现待用户手机验证。

原始日志、截图、帧记录和机器摘要位于Git忽略的app/build/reports/custom8-*。手机待办见CUSTOMIZATION_REMAINING.md。

## 0.7.1-custom.7 历史记录

更新于 2026-11-10，候选 `0.7.1-custom.7`，版本码 `708`，应用标识 `com.bookorbit.compat`。

## 自动检查

- Full 与 F-Droid 各通过286项JVM测试，零失败、零错误、零跳过。
- JS兼容与阅读交互回归33项通过。
- 中英文覆盖和格式参数检查通过，共566项资源。
- 双变体Lint、APK与原生测试包构建通过。两种Lint均零错误、145项警告和1项提示，包含历史资源、私有View构造和触摸可访问性等提醒。
- `git diff --check`通过。新文件和主要新增界面代码经过ktfmt或Prettier。

## 应用名称和图标

- 旧custom.5在同一模拟器运行两项品牌检查均失败，实际名称为“BookOrbit 中文版”，图标背景为褐色 `#B45309`。原因是调试资源覆盖主名称和图标，并附带D角标。
- custom.6移除调试名称和图标覆盖，主资源中英文名称均为BookOrbit，蓝色背景为 `#2563EB`，白色轨道矢量共用。普通与圆形图标均检查实际绘制像素。
- 模拟器从custom.5覆盖升级到custom.6成功。Full与F-Droid的两项品牌检查分别通过，编译标签也核对为BookOrbit。
- 旧包失败日志、新包日志和图标渲染保存在 `app/build/reports/custom6-branding`。手机桌面图标实际显示待确认。

## 字体回归

此前custom.3的首次字体门控失败证据保留在 `custom4-baseline/reader-ui-validation/startup-regression.txt`，值为 `fontReadyAtLoaded=false`。custom.4已增加整本书首屏门控，custom.5继续处理每次章节创建独立iframe的问题，custom.7补充大号标题粗体等待并再次回归。

- Foliate的章节显示先等待异步 `afterLoad`，桥接对新文档注入样式并等待所选字重和该文档的FontFaceSet，再开始排版和显示。
- JS测试使用两个独立章节文档，逐项释放字体Promise，检查两个章节各自等待。
- 原生WebView使用自制EPUB和真实Noto Serif字体，检查首次打开、重新创建WebView、恢复非零CFI和切换章节后字体已就绪、正文使用所选家族。首屏包含正文并恢复保存的文字锚点。
- 中文字体家族的实际字形、加载速度和离线效果仍需用户手机验收。

## 跟手纸张与设置

- 左右侧按住即抓住纸张，拖动决定卷曲进度，保持800ms仍保留纸张。预览页位置在宿主缓冲，松手完成后提交进度。
- 拖回起点及取消事件恢复原CFI。真实WebView测试检查取消前后进度一致、提交后位置变化、连续及反向翻页、音量键、自动阅读和覆盖模式。
- 中心区域保留长按选字。正文预缓存最长边1280像素，同时持有一张，缺少缓存时执行普通翻页。退出、尺寸变化和状态结束回收。
- 阅读设置沿用参考截图的亮度、字号、字体、七色、背景、翻页分段、间距、自动阅读和底部导航。
- 320dp窄屏与1.5倍字号下完成目录搜索并点选结果。发现的列表位置与键盘弹出后的状态栏重叠均已修复，新增系统安全边距断言。

## 进度同步

- 使用现有服务器文件进度端点和同一账号的CFI/百分比，文本位置携带 `source=text`，优先使用 `textUpdatedAt`。
- 单元回归覆盖网页回退、较新网页位置、较新离线位置补传、失败重试、自己的回执、设备时间偏差，以及已接收但尚未显示的位置。
- `ReaderSyncHttpTest` 使用生产Retrofit接口与序列化器，经过真实本地HTTP连接验证打开网页位置、Android上传、网页向后修改、Android收到新位置和重新打开恢复。
- 阅读页回前台及活动时每15秒检查，先处理本机待写检查点。位置变化提示接续或保留当前，保留会写回当前位置。后台暂停检查。
- 此轮为隔离HTTP验收。实际NAS、手机与网页的双端接续、断网恢复及日志时间仍待联调。

## 原生模拟器验收

环境为Android15/API35、arm64、独立AVD `bookorbit-reader-api35`，常规1080×2400像素，宿主GPU。

- Full变体的14项原生测试通过，其中 `AppBrandingTest` 2项检查中英文名称和蓝白图标，`ReaderInteractionTest` 7项通过，检查设置、字体、间距、模式、护眼、自动阅读、目录搜索点选、书名详情回调和内容页签。
- `ReaderEngineTest` 1项通过，检查实际WebView的字体、可见正文、位置恢复、章节、按键、自动阅读、跟手卷页和帧测量。
- `BookExperienceTest` 3项通过，检查首页搜索及四个快捷入口、紧凑书籍概览、正确格式继续阅读、服务端阅读记录摘要和更多操作。
- 评论、目录和书籍界面相关11项在320dp窄屏、1.5倍系统字号下全部通过。F-Droid变体独立安装后另通过2项品牌测试。
- 测试使用隔离会话、MockWebServer与自制文本。书籍体验截图展示组件，完整应用导航与生产数据待手机验收。

custom.7截图保存在本机 `app/build/reports/custom7-reader-ui-final/`，窄屏回归日志保存在本机临时验收目录。构建目录受Git忽略。

## 流畅度记录

使用Window FrameMetrics，宿主GPU为Apple M4 Pro。首次操作与截图后清空采样，再采集六次正向及一次反向操作，相邻操作保留150ms预缓存时间。

| 候选     | 帧样本 | 输入至起动 | 绘制中位数 | 总帧中位数 | 总帧P95  | 最大总帧 |
| -------- | ------ | ---------- | ---------- | ---------- | -------- | -------- |
| custom.6 | 105    | 31.95 ms   | 0.284 ms   | 16.98 ms   | 17.57 ms | 33.89 ms |

custom.7采集107帧，输入至起动61.82ms，总帧中位数17.14ms、P95为33.82ms、最大50.26ms，其中105帧超过16.7ms预算，仍有慢帧。模拟器各次采样有波动，实际手机触控延迟、帧率和内存验收待完成。

## 新旧包兼容性

与旧 `0.6.0-compat.1` 中文包应用标识相同，版本码递增。旧包与本机新包证书SHA-256均为 `bbbb7c5af72d6774bf27930206d530b0ac09bd32a4c2402ebf77823c4779e983`。签名及版本条件支持覆盖升级，手机实际安装和数据保留待验收。

自用候选使用本机既有调试签名，私钥留在本机。GitHub CI生成的调试签名可能不同。

## 产物

| 变体    | APK                                                       | SHA-256                                                            |
| ------- | --------------------------------------------------------- | ------------------------------------------------------------------ |
| Full    | `app/build/outputs/apk/full/debug/app-full-debug.apk`     | `35dfe9f032336e621eae8daa39ca0bdb72afa668f9c16fa5611eb90f455fb60a` |
| F-Droid | `app/build/outputs/apk/fdroid/debug/app-fdroid-debug.apk` | `4f1cf44de0a91100ae93296ba56da949d39e0c0d22a3f1dc3a0b63efef29b79c` |

自用Full包为 `app/build/outputs/custom/BookOrbit-0.7.1-custom.7-zh-CN.apk`。机器记录为本机 `app/build/reports/custom-validation.json`。

## 尚待完成

手机覆盖升级、真实中文字体、实际NAS跨端进度和日志联调，以及其他文件引擎的手机回归。图片背景、章节字数和手机性能等差距见 `CUSTOMIZATION_REMAINING.md`。

## custom.7 新增验收

- 大号章节标题的700字重和常规400字重均在显示前完成。真实WebView测试核对headingReady=true和同步顶部标题，合成章节切换采样45ms。
- JS33项覆盖独立章节字体、并发根资源引用、缓存淘汰和排版页码。原生WebView使用三章EPUB，等待实际测量完成后核对页码，再跨章、恢复位置及取消翻页。
- 普通屏幕14项、320dp窄屏1.5倍字号11项和F-Droid品牌2项通过。评论测试通过真实本地HTTP验证发送失败保留草稿、相同UUID重试、查看回复、删除确认与取消。窄屏发现的发送后键盘遮挡列表已修复。
- 三项新增JVM回归核对服务端deleteMode=null，以及根列表、回复和书籍切换中的迟到请求不能污染当前目标。
- 群晖PostgreSQL18独立数据库130至131迁移通过，原有哨兵数据保留，普通套件账号原生进程从HTTP接口创建书库并上传自制TXT。双账号完成书评可见、回复与回复他人、幂等重试、章节和段落锚点、越权删除403、非法参数400和未登录401。临时数据库与角色已删除。
- 群晖隔离HTTP核对0.6%进度在文件接口、详情和书架一致。手机与网页双端接续和日志仍待实机联调。
- 本轮服务端相关96项、Web相关8项回归通过，TypeScript检查和改动文件ESLint通过。服务端提交6f18500f。
- 页码计算期间标为本章页码，整本测量完成后显示当前和总页。预计剩余时间以实际前台阅读速度推算，少于30秒或进度增量不足0.1%时显示估算中。

群晖已通过DSM安装10040，生产评论读取、131条迁移、12项既有API验收均通过。25本书、6484文件、书籍元数据、7条进度和19条会话的完整行摘要与升级前一致。

2026-11-10最终部署核对。群晖自用正式10041已通过DSM安装启动，无Beta标记。131条迁移、认证评论读取、12项既有API及真实中文评论页通过。25本书、6484文件和元数据、进度、会话的完整行摘要与升级前一致。用户手机的实际覆盖安装、流畅度和网页接续仍待验收。


## 2026-11-14 0.9.0-custom.1上游整合

版本码901，基线上游v0.9.0提交a55eaa13d8ba27cd143dda882836ed35a4dc923f。合并13个提交与45个文件，处理版本号、ApiService和BrowseRepository三处冲突。重复组件DTO与接口统一保留现有表示。首页及统计采用上游ReadingWidgetsRepository合并请求，智能书架与进度沿用本fork统一适配器。新增17项资源已补齐中文。

两变体各388项JVM测试，无失败、错误或跳过。JS45项通过，637项中英文资源与参数一致。双APK、双测试APK和Lint构建通过，Lint为0错误、148警告及1提示。详细报告保存在app/build/reports/custom9-validation及标准Gradle报告目录。

模拟器为bookorbit-reader-api35，Android15/API35，ARM64和宿主GPU。普通29项通过，包含字体跨章、EPUB/TXT、跟手翻页、排版同步、共享评论、书源、详情、旧数据库、品牌、Android Auto播放服务、搜索与封面授权。320dp且字号1.5时12项通过，F-Droid品牌与数据库4项通过。测试结束恢复原显示设置并安装Full包。

首次窄屏评论用例因临时语义节点消失，在测试线程构建失败诊断树时触发SnapshotStateObserver异常。改为集合查询等待单一稳定目标，完整重跑后29项、12项和4项均通过，既有交互与网络断言保留。此修正只影响验收代码。

84份阅读器、评论、书源、详情与主题实现与181341b逐文件一致，见custom-preservation.json。约26MB字体仍只读取一次。直接跨章95、134、151、132、169ms，EPUB选择字体后的自然卷页407、502、492、397、392ms，TXT为489、384、425、363、386ms，包含动画与绘制完成。帧指标63样本，输入11.61ms，总帧中位101.32ms、P95为151.40ms、绘制中位0.79ms，全部63样本超过16.7ms。手机实际流畅度仍待验收。

域名HTTPS认证接口只读核对确认线上v3.8.0。health、app-info、libraries、reader/defaults、book-sources/status和smart-scopes均200。两个统计组件的批量请求200且都含有效数据。当前账号智能书架为0个，线上实际分页待验。隔离HTTP已核对范围、分页、查询词、旧接口回退、权限错误和取消。此次没有生产数据库或文件变更。

安装标识com.bookorbit.compat，与0.6中文兼容包和0.8定制包相同签名，证书SHA-256为bbbb7c5af72d6774bf27930206d530b0ac09bd32a4c2402ebf77823c4779e983。

- BookOrbit-0.9.0-custom.1-zh-CN.apk，大小29313880字节，SHA-256为`c5224d07a21e4d9bb8f5ed0c901a03c4f631503126ccfdb00a6aa45131394c90`。

- BookOrbit-0.9.0-custom.1-fdroid-zh-CN.apk，大小27267501字节，SHA-256为`3662ed791911bf52351ef8e61aaf0d5ab174dbb76bf6f0adf5445ce6f34460ec`。


手机覆盖安装、实际中文字体字形、网页/手机联合接续和车机投屏继续待验。原生TTS及BA-C35至BA-C37项目继续列为待办。


## 2026-11-14 0.9.0-custom.2原生朗读与后台分页

版本码902，包名com.bookorbit.compat，Android 8及以上，保留原中文自用包签名。Full和F-Droid各389项JVM测试通过，JS51项通过，647个字符串与1组复数资源的中文键和格式参数匹配。两种变体Lint均为0错误、148警告和2项提示。

最终候选在API35 ARM64独立模拟器通过常规31项原生测试、中文320dp且1.5倍字号14项、Full安装/朗读/数据库升级6项。覆盖EPUB/TXT从当前位置开始、跨章、暂停/续播、后台媒体会话控制、过期回调隔离、完结CFI与100%进度，以及现有字体、翻页、排版同步、书源、详情、评论、Android Auto、安装标识和Room5/7至8迁移。窄屏截图检查后，定时选项改为FlowRow，60分钟与关闭均经实际滚动点击。

语音夹具是独立测试APK内的Java TextToSpeechService，输出静音数据，通过Android真实绑定、语音完成回调和系统媒体会话验证控制链路。测试引擎与debug入口分别位于androidTest和debug，用户APK中不包含测试语音服务。临时WRITE_SECURE_SETTINGS权限在更新引擎设置后立即释放，发起音频焦点时使用应用正常身份。测试后恢复模拟器显示与语言设置，清除测试引擎的默认选择。

中文字体约26273008字节，章节与后台测量仍仅读取1次。EPUB自然卷页跨章398至512毫秒，TXT为265至279毫秒，均包含动画。64个模拟器帧样本中位101.35毫秒、P95为168.23毫秒，均超16.7毫秒，绘制中位0.88毫秒，输入至纸张动作5.43毫秒。新增门控已验证交互期间暂停测量与空闲后自动恢复。上述模拟器结果尚不足以确认手机流畅度，真实手机的音色质量、引擎兼容、熄屏持续播放和跨端操作仍待验收。

朗读进度复用CFI与既有上报路径，后台百分比按书脊权重和文字位置计算。阅读日志继续沿用前台有效阅读计时，独立后台朗读时长统计列为后续事项。退出本书或移除应用任务停止朗读。

构建与测试日志、截图、签名及包摘要收录于本机忽略的app/build/reports/custom9-speech-validation/summary.json。两个自用调试签名包与旧中文兼容包证书一致，证书SHA-256为bbbb7c5af72d6774bf27930206d530b0ac09bd32a4c2402ebf77823c4779e983。

- full安装包为`app/build/outputs/custom/BookOrbit-0.9.0-custom.2-zh-CN.apk`，SHA-256为`a221b2b6c06ba1bfafb9f55d25c5f12917d255aec0e90e27d60b9c0bb2b5638a`，大小31275577字节。
- fdroid安装包为`app/build/outputs/custom/BookOrbit-0.9.0-custom.2-fdroid-zh-CN.apk`，SHA-256为`208a5a1651d36c4357a001871e8041528a08bfef770952ffaa4c9f46f0fc1d0f`，大小28590489字节。


## 2026-11-17 多层级目录

FullDebug 的 ReaderContentsTest 定向测试及 assembleFullDebug 通过，覆盖原有 10000 条目录稳定位置、无链接分组、三层折叠、搜索祖先与倒序。未执行真机交互验收。产物为调试 APK。


2026-11-17 正式构建方式为 `assembleFullRelease -PbookorbitCustomRelease=true`，版本 0.9.0-custom.3、版本码 903、应用标识 com.bookorbit.compat。Release 关闭调试并启用 R8 与资源压缩，lintVital 通过。沿用旧中文包本机证书，SHA256 bbbb7c5af72d6774bf27930206d530b0ac09bd32a4c2402ebf77823c4779e983，证书名称仍为 Android Debug。APK SHA256 e84628c6dd34621b867bdf931dbbfb94d611e7f66ca2054719da00bbe6131bad。真机覆盖安装待用户验证。


## 2026-11-28 0.9.0-custom.4 服务端3.10适配

- 版本码904，应用标识com.bookorbit.compat，Full release构建与R8、Lint通过。
- Full/F-Droid各397项JVM测试通过，无失败或跳过；阅读器JS兼容51项通过；中文686项资源覆盖与占位符校验通过。
- 独立API35模拟器SourcesScreenTest与BookExperienceTest共4项通过，验证重复导入、点击删除后选择范围及最终确认、原有详情体验。
- 新增单元回归覆盖追更标签隐藏、末章待补/人工核对、来源长ID、旧服务端缺失版本字段、真实网络JSON中的显式null、批量徽标100本边界，以及读取旧缓存不能清除新文件修订。
- APK：app/build/outputs/apk/full/release/app-full-release.apk。
- SHA256：a9cbc0fedd8c5eae46d915730cabed65348b16fe5409565e64de7f0eda39bc1f。
- 签名SHA256：bbbb7c5af72d6774bf27930206d530b0ac09bd32a4c2402ebf77823c4779e983，与custom.3一致。
- 未执行用户真机覆盖安装、真实书籍追加下载及跨端阅读联调；模拟器没有访问生产书库，也没有删除真实图书。追更新面板主要由模型/请求回归与编译验证，实际手机交互仍待验收。
- 网络依赖补齐期间出现一次Maven TLS失败，直连Maven后恢复。最终完整Gradle命令成功，早期重复字段和旧Mock分页夹具问题均已修复并重跑。


## 2026-11-28 0.9.0-custom.5

版本码905，com.bookorbit.compat，Full release，保留custom.3/custom.4签名。新增BA-C43至BA-C46，保留既有阅读器、字体、TXT、段评、进度和追更定制。

最终完整Gradle运行通过：Full/F-Droid各403项JVM测试，双变体Lint，Full release APK。Android15隔离模拟器14项通过：数据库5/7/8到9迁移、原有详情和下载任务、阅读器字体/导航/分页、PDF实际拖画及旋转坐标、离线漫画/变更来源保护、书签双用户隔离、播放队列重启/双用户/有界查询、SMIL实际音频触发逐句高亮。JS53项通过，中文资源与格式参数717项通过。

增加追更文件同大小更新、下载哈希错误不替换缓存、离线重开新版缓存回归。PDF写入验证cfi缺省而pdf存在、bookFileId和原始坐标；离线批注持久队列可编辑和补传。PDF页书签使用包含文件ID的Android定位，服务器保存并同步，网页批注继续使用统一PDF位置格式；页书签是否能在其他客户端跳转依赖其定位支持。

数据库9迁移仅新增pending_annotation_ops.pdfJson和annotation_cache.ownerUserId。旧版本图书文件、下载、位置、评分、状态和未同步队列保留；旧的无主缓存需在线刷新后明确归属，不把一个用户的笔记显示给同服务器另一个用户。新书签和播放队列按服务器及用户分别保存。

Read Along要求EPUB本身包含SMIL同步信息与音频，普通文字书继续使用系统TTS；本轮验证使用自制静音WAV，不代表实际手机音色或扬声器验收。Read Along离开页面暂停，独立有声书继续由既有Media3后台服务承接。没有把无时间对齐的独立电子书/有声书自动标为可同步。

APK：app/build/outputs/apk/full/release/app-full-release.apk。
SHA256：4c0197c3edf130158a02288f78ed96aa0497141036c0b8689a9806b4ac9d065c。
签名SHA256：bbbb7c5af72d6774bf27930206d530b0ac09bd32a4c2402ebf77823c4779e983。

未对用户手机覆盖安装或执行真实NAS下载、删除和批注操作。模拟器、HTTP夹具与自制EPUB/PDF/PNG验证隔离运行。官方整套视觉逐页对照、真实音频/车机和手机跨端接续仍属设备验收。


## 2026-11-28 1.0.0

BA-C47统一主要页面视觉，版本码1000，com.bookorbit.compat。社区代码基线仍为v0.9.0，第一方Android界面参照来源见MOBILE_PARITY.md的1.0节。无数据库或服务端API变更。

- Full/F-Droid各404项JVM测试通过，0失败。JS53项通过，中英文资源及格式参数718项通过。
- Android15隔离模拟器16项回归通过，覆盖主页面与真实播放器、详情、书源、设置大字/RTL、数据库迁移、PDF拖画、离线漫画/书签/队列和Read Along。
- 后续修复播放器系统导航栏遮挡、窄屏封面及标题压缩和设置选项高度，双Lint及正式包重新构建通过，相关界面回归重跑通过。中文320dp、1.5倍字号和常规尺寸均重新运行同一整页导航测试通过，浅深色截图实际检查。
- Lint：Full 0错误/149警告/2提示，F-Droid 0错误/53警告/2提示。告警仍含依赖版本、旧资源及既有API建议，未宣称清零。
- 主要页面截图：[概览](testing/mobile-1.0/overview.jpg)，[窄屏播放器](testing/mobile-1.0/narrow-player-light.png)，[窄屏设置](testing/mobile-1.0/narrow-settings-light.png)。完整26张中文截图与日志在本机build/validation/1.0.0。
- 正式安装包：build/distributions/1.0.0/BookOrbit-1.0.0-full.apk，SHA256：dae8834a28aa733447b60875291a5128a1ed29472452d36d30b007bf7d76edd3。
- 签名SHA256：bbbb7c5af72d6774bf27930206d530b0ac09bd32a4c2402ebf77823c4779e983，与旧中文包一致。版本与应用标识经aapt核验，apksigner验证通过。

所有界面数据来自本地MockWebServer、自制封面和静音WAV，没有操作生产书库。主要页面采用第一方Android的布局与Material样式，动态配色随设备变化，不宣称逐像素复刻。真实手机覆盖安装、真实音频/车机及生产跨端接续未由这些模拟器测试替代。功能开发与这些设备验收分别记录。

1.0.0同签名release在隔离模拟器上覆盖安装成功，安装后versionCode=1000、versionName=1.0.0，包标志不含DEBUGGABLE。用户实体手机未连接，本次没有替其安装。


## 2026-11-28 1.1.0 Premium能力对齐

BA-C48至BA-C50完成，版本码1010、com.bookorbit.compat、沿用旧签名。实现范围见IOS_PREMIUM_PARITY.md，不将Apple Watch、官方Orbit Voices或官方专有资产写为已提供。没有Room或服务端接口变更。

- Full/F-Droid各414项JVM测试通过，0失败。新增长文本UTF-16边界、统计日期/年份/闰日/负值及刷新取消竞争、HTTP请求/响应契约、主题对比度及动态配色测试。
- Android15模拟器15项相关回归通过；之后针对音频及主题改动复跑8项通过，最终中文常规与320dp/1.5倍字号各5项交互通过。扩充的真实主导航统计链路在常规与窄屏各1项通过。过程中显示配置切换导致一次测试进程启动中断，停止旧进程并稳定配置后完整重跑通过。
- 真实MediaPlayer播放自制WAV，覆盖服务端试听、10001字符三次合成、503失败、切换账号取消及旧回调不推进。请求经本地HTTP夹具验证DTO字段和语言Header。静音WAV验证播放链路，不代表生产音色质量。
- 原有本地TTS的EPUB/TXT后台媒体控制与SMIL Read Along回归通过。云端音色按服务器与账号隔离，5000字符分片不丢文本，临时音频流式写入且上限32MiB，取消及退出清理；手机TTS不可用时已选服务端音色仍可用。
- 年度回顾、月历、月度时长和成就经实际主页面导航及本地接口联合验收，包含当前/上年、无数据、部分失败和重试。普通用户统计请求最多732天，不使用受保护的官方移动端专用接口。
- 四种图标在真实PackageManager中逐项切换，始终仅一个桌面启动项并保留MainActivity；四种风格、浅深色、语言筛选、成就弹窗与大字号均通过交互检查。
- 双变体Lint：Full 0错误/152警告/2提示，F-Droid 0错误/56警告/2提示。JS53项和750项中英文资源/格式参数检查通过。
- 正式release构建和apksigner校验通过。包路径build/distributions/1.1.0/BookOrbit-1.1.0-full.apk，SHA256：bcfd7a164b9a0d601334907f83e90d5bcc81b8a40eccf22c71e7fbe3001f34f2。
- 签名SHA256：bbbb7c5af72d6774bf27930206d530b0ac09bd32a4c2402ebf77823c4779e983。

[界面概览](testing/mobile-1.1/overview.jpg)、[窄屏阅读日历](testing/mobile-1.1/narrow-activity-calendar.png)、[窄屏风格设置](testing/mobile-1.1/narrow-finish-paper-light.png)。完整48张主页面中文截图及运行日志保存在本机build/validation/1.1.0。

所有接口和图书/声音数据均为隔离夹具，没有修改生产书库或调用付费语音提供方。真实手机覆盖安装、真实音色与跨端使用仍需对应设备验证，模拟器通过不替代这些结果。生产使用服务端朗读需先在网页设置中配置兼容语音提供方，再在手机刷新音色。

1.1.0最终月份标识及四套背景已在实际主导航下复验，中文常规及320dp/1.5倍字号各1项通过，截图同步更新。最终正式包在隔离模拟器覆盖安装成功，版本1010/1.1.0，包标志不含DEBUGGABLE。


## 2026-11-30 阅读方向与睡眠定时开发验收

BA-C53/BA-C54：Full与F-Droid各454项JVM测试通过；双变体Lint为0错误，901项本地化资源核对通过。正常尺寸8项原生测试通过，320dp及1.3倍字号3项通过。真实Media3播放自制12秒WAV，在2倍速下于所选后续章节结束处暂停；覆盖离线播放、首页续读与Read Along回归。

方向测试等待正文首次呈现后定位第二章，再切换方向触发Activity重建，确认章节和进度保留，退出恢复系统方向。对照实验临时使用旧初始定位路径时，同一测试失败并回到第一章，恢复修复后完整回归通过。没有关闭首次呈现门控。

本机证据：/tmp/bookorbit-reader-player-checks.log、/tmp/bookorbit-reader-player-native.log、/tmp/bookorbit-reader-player-narrow.log；预期失败对照为/tmp/bookorbit-orientation-beforefix.log。没有构建或发布新的正式APK，没有操作服务端SPK。


## 2026-11-30 official Android bottom navigation

Replaced the iOS floating capsule and detached search with a standard same-bar Android navigation, based on the installed official app 1.0.0 (7). User-selected routes/order remain in force; a hidden Search is no longer injected outside the configured list. Full JVM tests, Full Lint and debug builds passed. Three native tests passed on the isolated API35 development emulator (two navigation cases and home resume); two navigation tests passed at 320dp and font scale 1.3, then display settings were restored.

Initial home regression on the Google Play reference emulator timed out against its local HTTP fixture while explicit proxy was enabled. The identical build passed on the existing unproxied development emulator. No production server or official app device-verification policy was changed. Evidence: /tmp/bookorbit-official-nav-checks.log, /tmp/bookorbit-official-nav-native.log, /tmp/bookorbit-official-nav-narrow.log. No formal APK was published.


## 2026-11-30 BA-C55 home style development

Four current-book layouts, three duration-summary layouts and three cover-caption settings are wired into device preferences. Full and F-Droid each passed 456 JVM tests (zero failures/errors). Both Lint runs have zero errors, 65 warnings and two informational findings. Chinese coverage/format validation passed for 916 resources.

Five native tests passed on the isolated API35 development emulator: home style selection and read/read-along identity, actual home resume flow, and custom navigation. Two style tests passed at 320dp and 1.3 font scale, including all ten style choices; display overrides were restored. A screenshot review found excessive carousel height under scrolling constraints; the fixed-height viewport and bounded cover were applied, rebuilt and the same tests rerun successfully. Screenshots are component fixtures, not evidence of whole-page official parity.

Evidence: /tmp/bookorbit-home-styles-checks.log, /tmp/bookorbit-home-styles-fdroid.log, /tmp/bookorbit-home-styles-native.log, /tmp/bookorbit-home-styles-narrow.log. No server SPK or formal APK was published. Official visual details, remaining home content controls and comparative frame-time measurements remain open in OFFICIAL_ANDROID_GAPS.md.

## 2026-11-30 download catalog paging development

Download list now uses Room Paging with a display-only projection (no bookJson/filesJson), 32-row pages and 160-row retention. Settings storage totals use SQL aggregation; clear-all loads batches of 32 IDs. Existing full offline catalog consumers remain unchanged and require separate performance assessment. Offline removal requires confirmation. Loading and retry states are explicit.

Full/F-Droid JVM tests, both Lint tasks and Full debug build passed in /tmp/bookorbit-download-paging-checks.log. After loading-state additions, Full app/test APK builds passed in /tmp/bookorbit-download-native-build.log. DownloadPagingTest passed on emulator-5556 using an isolated in-memory Room database with 100 records and large payloads; verifies ordering across pages, aggregate totals and bounded deletion IDs. Locale validation passed for 917 resources. No formal APK published; suggestions, filters and full visual acceptance remain open.

## 2026-11-30 request queue development

Added permission-gated admin Queue pagination and pending-request approve/reject confirmation with optional decision note, using ordinary admin/book-requests routes. Server remains authoritative. Full/F-Droid JVM and Lint plus test APK build passed (/tmp/bookorbit-queue-final-checks.log); new unit regression checks denied management access, bounded refresh and terminal-state refusal. Existing requests/details and download DAO integration regressions passed (three tests, /tmp/bookorbit-queue-native.log). Queue-specific native interaction and HTTP contract coverage remain pending; no production decision was made. This is not complete requests-page acceptance.

Queue-specific native interaction subsequently passed on emulator-5556 against MockWebServer (/tmp/bookorbit-queue-native-interaction.log): open admin queue, dismiss approval without mutation, enter decision note, confirm exactly one HTTP approval, and refresh approved status. Initial fixture URL resolution on the UI thread triggered NetworkOnMainThreadException; moved URL construction to test thread and rebuilt before the successful run. No production API was contacted.

## 2026-11-30 home shelf content controls

Persisted visibility and order for continue-reading, continue-listening and recently-added shelves. Full JVM/app/test build passed (/tmp/bookorbit-home-content-checks.log); F-Droid JVM and both Lint tasks passed (/tmp/bookorbit-home-content-final.log). Final test tags rebuilt successfully. Three HomeStylesTest native tests passed at normal size and at 320dp/font scale 1.3; overrides restored. Evidence: /tmp/bookorbit-home-content-native.log and /tmp/bookorbit-home-content-narrow.log. Controls currently use up/down buttons; official drag, library choice and whole-page visual comparison remain open. No official APK or SPK published.

Download SQL filters (all/books/audiobooks/failed) now operate before pagination; changing the filter cancels the previous paging flow. Full and F-Droid JVM checks and app/test builds passed (/tmp/bookorbit-download-filter-checks.log, /tmp/bookorbit-download-filter-final.log). Extended DownloadPagingTest passed on emulator-5556, proving audiobook/failed selection and exclusion from books before pagination (/tmp/bookorbit-download-filter-native.log). Filter controls still require page-level visual/interaction acceptance.

## 2026-11-30 download suggestions development

Empty all-downloads view offers up to 12 currently-reading suggestions, supplied metadata size estimates (unknown when unavailable), individual and all-suggestion download actions. Details are loaded sequentially only at download time and use the existing WorkManager engine. Existing rows are excluded with bounded per-ID lookups. Full/F-Droid JVM and Lint passed (/tmp/bookorbit-download-suggestions-final.log), Full app build passed (/tmp/bookorbit-download-suggestions-checks.log), and 930 resource checks passed. Two new unit tests verify the 12-book bound, selection membership and changed-account late detail cannot enqueue. Native page/worker acceptance and exact official layout remain pending.

Download estimate correction: size now uses the same default file-selection helper as the worker (primary ebook or audio files), rather than adding every alternate format. Sum is bounded against overflow; missing/negative sizes remain unknown. Partial-batch busy/failure is visible after first download creates a list row. Full JVM and app/test build passed (/tmp/bookorbit-download-estimate-checks.log). Three isolated native tests passed for actual WorkManager format addition/retry, retained bytes and paging (/tmp/bookorbit-download-engine-native.log). Suggestions-specific page acceptance remains open.

## 2026-11-30 download suggestions page integration

DownloadSuggestionsIntegrationTest passed at normal size and 320dp/font scale 1.3 on emulator-5556; overrides restored. It opens the real DownloadsScreen with connected dependencies, fetches the bounded suggestion, clicks all-suggestion download, waits for real WorkManager completion and checks four saved bytes, dismisses removal and checks retained row, then confirms removal and waits for deletion. All data comes from local MockWebServer. Initial confirm selector also matched dialog title; restricted it to a clickable semantic node and reran the whole test successfully. Evidence: /tmp/bookorbit-download-page-native.log and /tmp/bookorbit-download-page-narrow.log. This validates the tested flow, not full official visual parity.

## 2026-11-30 request ISBN barcode scanner

Integrated JourneyApps ZXing Android Embedded 4.3.0 using its documented ScanContract (https://github.com/journeyapps/zxing-android-embedded). Both Full/F-Droid JVM and Lint plus Full app/test builds passed (/tmp/bookorbit-barcode-checks.log, /tmp/bookorbit-barcode-final.log). Two tests exercise generated EAN13 decoding and ISBN normalization/rejection boundaries. 934 locale resources passed.

RequestBarcodeIntegrationTest passed on emulator-5556: grant test camera permission, click actual scan entry, observe resumed CaptureActivity, cancel and assert no query result (/tmp/bookorbit-barcode-native.log). Temporary permission revoked after instrumentation exit. No camera image is saved and a scan does not submit a request. Permission-denial UI and physical successful barcode capture remain pending, so this does not close full scanning acceptance.

## 2026-11-30 bounded notes hub development

Full/F-Droid JVM and both Lint tasks passed (/tmp/bookorbit-notes-final.log), Full app build passed (/tmp/bookorbit-notes-checks.log); 936 locale checks passed. Two new regressions prove replacement paging/server-side sort and a non-cancellable late old response cannot overwrite newer note filtering. Notes page native interaction remains pending.

Read-only source audit found notebook entries/overview/books/review/on-this-day routes all RequireAppAttest in server/src/modules/notebook/notebook.controller.ts. Existing annotation hub remains ordinary session authenticated. No protected Notebook call, official identity imitation or server policy change was added. Full Notebook remains incomplete independently of the bounded hub improvement.

## 2026-11-30 notes page and search states

NotesIntegrationTest passed on emulator-5556: real screen clicks next page (prior row disappears), oldest sort sends asc/page 1, note filter sends hasNote=true/pageSize=30 (/tmp/bookorbit-notes-native.log). Local HTTP fixture only.

Search reuses the ISBN camera entry and now distinguishes loading, network failure/retry, and successful empty results. Cancellation propagates. Full/F-Droid JVM and both Lint tasks passed (/tmp/bookorbit-search-states-final.log); Full build passed (/tmp/bookorbit-search-states-checks.log); 937 locale checks passed. Two new search tests verify failure then same-query retry and scanned ISBN debounced lookup/input bound. Dedicated search native page acceptance and official browse/genre counts remain open.

## 2026-11-30 search category browse development

Four categories use ordinary books/query totals (size 1) and 30-row replacement pages, sharing existing filter DSL. Full build/JVM passed (/tmp/bookorbit-search-browse-checks.log); Full/F-Droid JVM and both Lint passed (/tmp/bookorbit-search-browse-final.log). Two tests verify totals rather than loaded length, category query fields and page replacement. 940 resource checks passed. Native/visual category acceptance remains open. Read-only source audit found /genres supports bounded taxonomy pages including bookCount; no need for full-library client aggregation for genre chips.

## 2026-11-30 search genre browse

Uses /genres?page=0&size=30&sort=bookCount&order=desc and /genres/{id}/books/query. No per-book statistics or whole-library loading. Full build/JVM passed (/tmp/bookorbit-search-genres-checks.log), F-Droid JVM and both Lint passed (/tmp/bookorbit-search-genres-final.log). SearchBrowseIntegrationTest passed on emulator-5556: show fixture count 61, click genre, confirm ID 7 endpoint, then next page replaces old row (/tmp/bookorbit-search-genres-native.log). Only fixture interaction is accepted; official visuals, all-genres navigation and wide/large-type remain open.

## 2026-11-30 complete genre index paging

Genre list now exposes replacement 30-item previous/next pages using server total and zero-based taxonomy page index, with retry and existing category counts preserved. Full JVM/app/test build passed (/tmp/bookorbit-genres-pages-checks.log); F-Droid JVM and both Lint passed (/tmp/bookorbit-genres-pages-final.log). Extended SearchBrowseIntegrationTest passed at normal and 320dp/font scale 1.3: genre list next replaces prior chip, selection preserves genre ID, book next replaces prior row. Display overrides restored. Evidence: /tmp/bookorbit-genres-pages-native.log and /tmp/bookorbit-genres-pages-narrow.log. Whole-page official visual acceptance remains open.

## 2026-11-30 full search page screenshot review

Full SearchScreen now has title/right scanner action and rounded filled search field, preserving custom source tab. Test now renders the full SearchScreen with connected HTTP dependencies and saves fixture screenshot. Screenshot review found title/status-bar overlap; added status bar inset and reduced heading size, rebuilt and reran successfully. Final screenshot /tmp/bookorbit-search-layout.png was inspected; no overlap remains. Full JVM/app/test build passed (/tmp/bookorbit-search-layout-checks.log), F-Droid JVM and both Lint passed (/tmp/bookorbit-search-layout-final.log), full-screen genre flow passed (/tmp/bookorbit-search-layout-native.log). Initial scanner parameter addition broke trailing-lambda test call; reordered callback last and reran. ComponentActivity screenshot excludes main nav and does not prove whole-app visual parity. Category icons, section styling, genre wrapping and main-nav layout remain open.

## 2026-11-30 search cards and main navigation visual review

Added category icons/circle backplates, filled rounded cards, section rules/serif labels and content-width wrapping genre chips. Full JVM/app/test build passed (/tmp/bookorbit-search-cards-checks.log), F-Droid JVM and dual Lint passed before the subsequent outer-title condition fix (/tmp/bookorbit-search-cards-final.log). New SearchMainNavigationTest opens search through actual MainActivity bottom navigation and exercises both genre/book pages.

Main-nav screenshot revealed duplicate outer/inner Search headings, absent in prior ComponentActivity evidence. MainShell now omits the shared bar for Search. Rebuilt and reran main-nav flow successfully; /tmp/bookorbit-search-main.png inspected and confirms single heading and visible bottom navigation. 320dp/font1.3 initially timed out waiting for an offscreen uncomposed genre node; test now scrolls real lazy list to it. Final main-nav narrow interaction passed (/tmp/bookorbit-search-main-narrow.log), display restored. Final app/test build passed (/tmp/bookorbit-search-main-scroll-build.log). These fixture screenshots demonstrate structural fixes, not matching account data or complete official styling/performance acceptance.

## 2026-11-30 server-backed home library scope development

Read-only server audit confirms dashboard-library-scope resolves user.settings.dashboardConfig.libraryIds; smartScopeId is only used for smart-scope scrollers, so it is not substituted for library selection. User settings patch merges top-level keys only. Client reads fresh dashboardConfig and preserves all its fields while changing libraryIds. Empty list means all accessible libraries. No server changes.

Full app/JVM passed (/tmp/bookorbit-home-libraries-checks.log, /tmp/bookorbit-home-libraries-ui-checks.log); Full/F-Droid JVM and both Lint passed (/tmp/bookorbit-home-libraries-final.log). Two tests verify unknown keys/widgets/goal retention and accessible selection plus fresh-read save. 942 resources checked. The dual Lint also covers the final MainShell search-title condition. Native dialog save and dashboard-refresh chain remain pending; no production settings mutation was executed.

## 2026-11-30 home library settings native acceptance

HomeLibrariesIntegrationTest passed through real MainActivity at normal and 320dp/font1.3 (/tmp/bookorbit-home-scope-native.log, /tmp/bookorbit-home-scope-narrow.log); overrides restored. Uses isolated MockWebServer settings: cancel sends zero writes, save sends libraryIds=[2] preserving readingGoal and unknown futureField, then real home refresh renders Scoped book. Initial refresh assertion looked only for cover content description while coverless placeholder uses text; corrected to accept either real display form and reran whole flow. No production setting changed. Book library rows now expose a single labelled checkbox toggle for touch/readers. Full app/test build passed (/tmp/bookorbit-home-scope-native-build.log). Full official home visual and drag sorting remain open.

## 2026-11-30 home drag ordering

Added drag handles, row translation and measured drop-to-index targeting, preserving existing button controls and persistence path. Full JVM/app/test build passed (/tmp/bookorbit-home-drag-checks.log), F-Droid JVM and both Lint passed (/tmp/bookorbit-home-drag-final.log), 943 resource checks passed. Three HomeStylesTest native tests passed at normal and 320dp/font1.3, including a real swipe restoring shelf order after button move (/tmp/bookorbit-home-drag-native.log, /tmp/bookorbit-home-drag-narrow.log); display restored. Existing home style/read identity checks retained. Component interaction does not establish official whole-home visual parity or drag auto-scroll equivalence.

## 2026-11-30 Week summary alignment

Official runtime screenshot on Monday shows six prior days ending today. Corrected homeWeekSeconds/homeWeekDays from calendar-week truncation to trailing seven days, with matching rolling weekday labels. Week layout now places duration/active-day count next to bars and streak/actual annual goal below. Does not invent the official projected-book metric. Missing daily data remains unavailable rather than zero active days.

Full JVM/app/test build passed (/tmp/bookorbit-home-week-checks.log); F-Droid JVM and both Lint passed (/tmp/bookorbit-home-week-final.log). Date-window test covers prior-week inclusion, older/future exclusion, invalid dates, negative values and saturated sums. Four HomeStylesTest tests passed normal and 320dp/font1.3, including actual active-day text/stat click and original style/drag checks (/tmp/bookorbit-home-week-native.log, /tmp/bookorbit-home-week-narrow.log). Display restored. 944 locale checks passed. Full home screenshot/performance acceptance remains open.

## 2026-11-30 release pipeline candidate (not delivery)

At cef6dff, Full release built with -PbookorbitCustomRelease=true, R8 and resource shrinking; lintVital passed (/tmp/bookorbit-release-candidate-checks.log). Local archived candidate build/validation/release-candidate-cef6dff/BookOrbit-candidate-cef6dff.apk is 6869126 bytes, SHA256 430f864bb226e7f39136d3c00827be2abae50c8ba9065207ad0ea9d35897e5d6. apksigner verified existing certificate SHA256 bbbb7c5af72d6774bf27930206d530b0ac09bd32a4c2402ebf77823c4779e983. aapt confirms com.bookorbit.compat/1010/1.1.0/min26/target36. Reader assets present.

Same-signature replacement installed successfully on isolated emulator-5556 and MainActivity launched successfully; package flags exclude DEBUGGABLE. Single cold launch am-start reported 347ms; this is only launch smoke, not comparative or content performance evidence. Candidate retains development baseline version and was not uploaded to NAS or substituted for formal delivery. Full parity and same-device/same-data performance remain open. Official reference package presence and explicit proxy 10.0.2.2:7890 rechecked on emulator-5554 without mutation.

## 2026-11-30 combined request media lookup

Discovery can query both ebook and audiobook streams (one configured provider, max20 each; max40 rows, below availability batch max50). Rows retain media identity independently even when provider IDs coincide; availability payload uses each row's kind and choose keeps that kind. Switching to one medium clears combined results. Full build/JVM passed (/tmp/bookorbit-request-both-checks.log); Full/F-Droid JVM and both Lint passed (/tmp/bookorbit-request-both-final.log). New regression proves cross-media identities, per-media duplicate removal, availability alignment and switch cleanup. Combined native selection/submission and official Find/Mine/Queue layout remain pending.

## 2026-11-30 request page tab order

Request screen now opens Find first, then Mine and permission-gated Queue. Manual form remains in Find; duplicate inner Find heading removed. Full JVM/app/test build passed (/tmp/bookorbit-request-tabs-checks.log); F-Droid JVM and dual Lint passed (/tmp/bookorbit-request-tabs-final.log). Four real MainActivity tests passed covering manual submit/cancel/pagination, provider identity lookup/submission, personal details/filtering and queue approval confirmation (/tmp/bookorbit-request-tabs-native.log). Tests explicitly select Mine rather than relying on former default. Combined-media native submission and complete visual comparison remain pending.

## 2026-11-30 combined-media request native submission

Expanded RequestDiscoveryIntegrationTest passed two cases at normal and 320dp/font1.3 (/tmp/bookorbit-request-both-native.log, /tmp/bookorbit-request-both-narrow.log): original ebook lookup and combined lookup selecting the audiobook candidate. Both streams return identical provider IDs; six availability rows preserve per-medium identity. Final POST asserted audiobook plus exact provider/edition/authors/ISBN, while original case remains ebook. Real MainActivity scrolling/form/submission against isolated HTTP only. Display restored. Full app/test builds passed (/tmp/bookorbit-request-both-native-build.log). Combined flow acceptance does not close full request management/release-selection or whole-page official visuals.

## 2026-11-30 request author lookup

Find now sends a separate optional author parameter, supports author-only requests without inventing title/ISBN, and clears/cancels old results on author edit. Single and combined media share the same route. Full build/JVM passed (/tmp/bookorbit-request-author-checks.log); Full/F-Droid JVM, test build and both Lint passed (/tmp/bookorbit-request-author-final.log); 945 locale resources passed. New MockWebServer unit test asserts author-only HTTP parameter shape.

Two actual MainActivity submission flows passed at normal and 320dp/font1.3, asserting author input appears in every ebook/audiobook search query and selected edition identity remains intact (/tmp/bookorbit-request-author-native.log, /tmp/bookorbit-request-author-narrow.log). Display restored. No production search/submission was made. Full provider/resource-selection and visual acceptance remain open.

## 2026-11-30 detail overflow development

Added status/download/collections to top overflow plus share-link and web-details. Direct primary read bar remains. Web URL route verified in client router sources; helper strips userinfo/query/fragment and preserves path prefix/port. Two unit tests verify this. Full build/JVM passed (/tmp/bookorbit-detail-menu-checks.log); Full/F-Droid JVM, both Lint and test APK passed (/tmp/bookorbit-detail-menu-final.log). Original BookExperienceTest three tests passed (/tmp/bookorbit-detail-menu-native.log). 949 locale resources passed. New overflow click/intent tests and official edit/refresh/delete/email remain open; web entry is not claimed as native feature parity. No production share, external send, metadata edit or delete executed.

## 2026-11-30 detail overflow native interaction

DetailOverflowIntegrationTest passed in real Hilt MainActivity host against local HTTP (/tmp/bookorbit-detail-overflow-native.log): open status, download-selection and collections from actual top menu, dismiss each and assert no PATCH/PUT/DELETE. App/test build passed (/tmp/bookorbit-detail-overflow-native-build.log). Initial ordinary ComponentActivity fixture failed because preserved comments entry requires Hilt; changed test host rather than removing comments. Collection title duplicated underlying button; constrained assertion to visible modal title and reran whole flow. New menu sharing/web external intents, management actions and full visual acceptance remain open.

## 2026-11-30 confirmed metadata refresh

Added ordinary books/{id}/refresh-metadata POST with permission-gated menu, explicit unlocked-fields confirmation, in-flight guard, owner checks and detail reload/error display. Server still enforces library editor and metadata locks. Full build/JVM passed (/tmp/bookorbit-metadata-refresh-checks.log), F-Droid JVM and both Lint passed (/tmp/bookorbit-metadata-refresh-final.log), 952 locale checks passed. Initial compile needed missing progress component import, fixed before passing checks.

Two DetailOverflowIntegrationTest cases passed (/tmp/bookorbit-metadata-refresh-native.log): regular user no refresh entry/no request, authorized user cancel no request then confirm exactly one POST; original menu dismissals remain nonmutating. All local HTTP fixtures. Provider-driven actual field changes and failure/retry remain pending; production metadata was not refreshed. Native edit/delete/email remain open.

## 2026-11-30 native common metadata editing

Added changed-only editor for common bibliographic fields; newline-separated lists preserve commas in names. Clearing nullable strings/numbers sends null; lists send []. Invalid changed year/pages and max lengths prevent save. Full build/JVM passed (/tmp/bookorbit-metadata-edit-checks.log); Full/F-Droid JVM and dual Lint passed (/tmp/bookorbit-metadata-edit-final.log); 967 resources checked. Two unit tests verify changed-only keys, lists, clears and numeric bounds.

DetailOverflowIntegrationTest two cases passed (/tmp/bookorbit-metadata-edit-native.log), including first PATCH 503, draft text retained, second PATCH accepted, editor disappears, and both bodies contain only changed title. Original menu cancellation and refresh confirmation retained. Earlier Espresso root-focus timeout led to attempted Activity dispatcher, which closed test host; final test sends real system KEYCODE_BACK to focused dialog window and full rerun passed. Final test build passed (/tmp/bookorbit-metadata-edit-native-build.log). No production metadata edited. Narrow editor, advanced fields and broader edit conflicts remain open.

## 2026-11-30 metadata editor long-form/narrow acceptance

DetailOverflowIntegrationTest two cases passed at 320dp/font1.3, including failed draft retention/retry and menu permissions (/tmp/bookorbit-metadata-edit-narrow.log). New BookMetadataEditorTest passed normal and narrow (/tmp/bookorbit-metadata-form-native.log, /tmp/bookorbit-metadata-form-narrow.log): unchanged save disabled, invalid year blocks save, scroll to bottom tags, then output contains only changed year and two newline-separated tags. Final test APK built successfully (/tmp/bookorbit-metadata-form-native-build.log). Display settings restored after each. Tests use isolated local data; advanced metadata fields/locks and server-side concurrent edits remain pending.

## 2026-11-30 native email book development

Permission-gated detail entry and explicit recipient/file dialog use ordinary email/recipients and email/send endpoints. Two BookEmailTest cases passed in Full/F-Droid JVM; both Lint passed (/tmp/bookorbit-email-book-final.log). BookEmailIntegrationTest passed with isolated HTTP (/tmp/bookorbit-email-native.log): no recipient means disabled confirmation/no request, 503 preserves selection, retry accepted queued=1, both bodies contain only fixture book/recipient IDs. Test initially resolved MockWebServer URL on UI thread; moved resolution outside UI before full rerun. No actual email service or production mutation used. Same flow passed at 320dp/font1.3 (/tmp/bookorbit-email-narrow.log); display restored. 973 locale resources passed. Broader email-management and real delivery acceptance remain pending.

## 2026-11-30 server deletion confirmation

DELETE books uses explicit one-book bookIds only; permission, in-flight, owner and metadata-operation guards. Confirmation describes irreversible server file/reading-record deletion and partial-file failure possibility from backend semantics. Full/F-Droid JVM, both Lint and APK/test build passed (/tmp/bookorbit-detail-delete-final.log); 976 resources passed. BookDeleteIntegrationTest two cases passed (/tmp/bookorbit-detail-delete-native.log): unauthorized menu hidden plus direct ViewModel call does not send, authorized cancel sends nothing, first503 keeps detail and dialog, second204 triggers back once; both requests contain only fixture ID94795. No production server or real deletion involved. Narrow and broader post-deletion list refresh/local-cache policy remain acceptance items.

## 2026-11-30 detail first-screen proportions

Compared actual official detail screenshot and corrected bounded cover width/intrinsic ratio, centered serif title, duplicate toolbar heading, primary format label and three-column rating/language/genre summary. Existing tabs/custom entries retained. Full build/JVM passed (/tmp/bookorbit-detail-layout-checks.log); F-Droid JVM/dual Lint/test build passed (/tmp/bookorbit-detail-layout-final.log). Six native cases passed (/tmp/bookorbit-detail-layout-native.log), eight at320dp/font1.3 including server-delete controls (/tmp/bookorbit-detail-layout-narrow.log); display restored. Actual MainActivity-hosted BookDetailScreen fixture screenshot /tmp/bookorbit-detail-main.png visually inspected, but host replaces shell content, so this is not a full navigation/same-account official visual acceptance. No production writes.

## 2026-11-30 library presentation and direct controls

Full/F-Droid JVM, dual Lint and APK/test builds passed (/tmp/bookorbit-library-final.log, /tmp/bookorbit-library-cover-final.log). Latest APK LibraryMainIntegrationTest passed (/tmp/bookorbit-library-cover-native.log): bottom Library, addedAt sort/direction, detail back refresh and header search. Same functional flow passed320dp/font1.3 before last cover-fit correction (/tmp/bookorbit-library-narrow.log); display restored. Fixture screenshot /tmp/bookorbit-library-main.png inspected, not same-account visual acceptance. Read-only official library/menu captures reveal list/grid,2/3columns,caption toggles,group series,selection/upload pending. No production writes.

## 2026-12-01 library display controls

Full/F-Droid JVM and APK/test build passed (/tmp/bookorbit-library-views-resume.log); dual Lint passed (/tmp/bookorbit-library-views-lint.log);982 resources passed. First native run timed out on detail-return refresh; same APK rerun passed (/tmp/bookorbit-library-views-native-retry.log). ViewModel pager regeneration then Full build/JVM passed (/tmp/bookorbit-library-return-refresh.log), latest APK full navigation passed (/tmp/bookorbit-library-view-refresh-native.log), including list/grid and2-column persistence, sort/back/search. Caption toggles,narrow display controls and final dual-variant refresh checks remain pending. Emulator restarted after confirmed stopped state.

## 2026-12-01 caption visibility and narrow library

Full/F-Droid JVM, dual Lint, APK/test builds passed (/tmp/bookorbit-library-caption-final.log). Actual MainActivity fixture flow passed normal (/tmp/bookorbit-library-caption-native.log) and320dp/font1.3 (/tmp/bookorbit-library-caption-narrow.log): list/grid,2columns persisted, title/author captions hidden and restored, sort direction, detail return refresh and search. Display restored.982 resources passed. This closes those isolated interactions only; series grouping, bulk actions and complete visual comparison remain open.

## 2026-12-01 server series grouping

Full/F-Droid JVM, dual Lint and APK/test builds passed (/tmp/bookorbit-library-group-final.log),983 resources passed. Native MainActivity fixture passed (/tmp/bookorbit-group-native.log): group toggle sends collapseSeries, renders grouped name from server representative, ungroup restores12 ordinary books, then existing display/sort/detail-return/search flow. Initial missing route parameter compile error corrected before successful full build. Group destination, multi-page grouping, stacked covers and narrow acceptance remain pending.

## 2026-12-01 readonly libraries and return regression

Readonly field/confirmation Full build/JVM and F-Droid JVM/dual Lint passed (/tmp/bookorbit-readonly-checks.log,/tmp/bookorbit-readonly-final.log). Three BookDeleteIntegrationTest cases passed within combined run /tmp/bookorbit-series-readonly-native.log; library flow failed after successful series navigation at later detail-return refresh. Failure reproduced without parallel Gradle, so build contention alone is not an explanation. Explicit saved-state return notification added for normal/two-pane detail, Full build/JVM passed (/tmp/bookorbit-explicit-return-checks.log); native rerun is still pending at /tmp/bookorbit-explicit-return-native.log. Do not mark return regression fixed until rerun succeeds.

Explicit return notification native rerun passed (/tmp/bookorbit-explicit-return-native.log). Combined library plus three deletion cases passed320dp/font1.3 (/tmp/bookorbit-series-readonly-narrow.log); display restored. This verifies grouped series destination/back, later book-detail return query refresh, readonly/ordinary delete confirmation and unauthorized guard. Earlier failure is retained above. Final retention wording revised to server policy rather than promising history removal; final source dual-variant checks pending /tmp/bookorbit-return-readonly-final.log.

Final source Full/F-Droid JVM,dual Lint and APK passed (/tmp/bookorbit-return-readonly-final.log).984 resources passed. Both readonly and ordinary retention wording reflects server policy.

## 2026-12-01 fractional personal-rating queue

Full/F-Droid JVM passed (/tmp/bookorbit-personal-queue-tests.log), dual Lint/test APK passed (/tmp/bookorbit-personal-migration-build.log),984 resources passed. PersonalRatingRepositoryTest covers3.5 failure persistence/overlay, other-user isolation,signed-out no flush and scoped timestamp acknowledgement after retry. DatabaseUpgradeTest four actual Room upgrade cases5/7/8/9 to10 passed (/tmp/bookorbit-personal-migration-native.log): downloads/file bytes,reader/audio positions and existing queues preserved; new REAL column retains3.5. Personal rating UI/permissions not yet enabled.

## 2026-12-01 personal-rating UI connection

Feature-gated ordinary-reader personal rating separated from metadata edit permission. Summary uses ratingExact, dialog selects exact half steps/explicit null, legacy integer star flow retained. Full/F-Droid JVM, dual Lint, APK/test build passed (/tmp/bookorbit-personal-ui-final.log),985 resources passed. Five native cases passed (/tmp/bookorbit-personal-ui-native.log): half3.5/clear, summary permissions and legacy detail metadata flows. Subsequent401-retain/403-report queue regression passed dual JVM (/tmp/bookorbit-personal-rating-auth.log). Initial trailing-lambda test compile corrected before passing checks. Full ordinary-user HTTP path, narrow half editor, cold offline capability cache and account-switch response guards remain pending.

## 2026-12-01 offline rating capabilities

Per-server/user SHA256-keyed capability cache retains actual AppInfo, uses IO dispatcher, refreshes on successful response and falls back only on transport/5xx errors. Repository rejects capability responses after owner change and captures expected owner before waiting for write mutex. Full/F-Droid JVM, dual Lint, APK/test builds passed (/tmp/bookorbit-rating-capabilities-final.log),985 resources passed. Unit capability test proves offline same-owner reuse,other-owner cache miss and fresh legacy response replacement. Actual Android RatingCapabilitiesStoreTest passed (/tmp/bookorbit-rating-caps-native.log): re-created instance,server/user isolation and overwrite. Full app offline cold-start and in-flight ViewModel account-switch/native personal HTTP tests remain pending.

## 2026-12-01 personal-rating HTTP end-to-end

PersonalRatingIntegrationTest two cases passed normal (/tmp/bookorbit-rating-http-native.log); four combined integration/dialog cases passed320dp/font1.3 (/tmp/bookorbit-rating-http-narrow.log); display restored. Ordinary reader without metadata permission writes3.5 to personal endpoint,503 retains exact pending value,explicit flush retries,and clear emits JSON null. No old metadata rating writes observed. Found network Json explicitNulls=false would omit nullable clear; request now carries nonnullable JsonElement/JsonNull with Double convenience constructor. Matching-config contract regression and Full/F-Droid JVM,dual Lint,APK/test builds passed (/tmp/bookorbit-rating-http-final.log),985 resources passed. Personal save response checks captured owner before UI reload/error/finish updates. Full cold-offline app launch and adversarial account-switch UI acceptance remain open. No production ratings changed.
