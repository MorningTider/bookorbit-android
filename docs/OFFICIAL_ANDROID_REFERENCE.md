# 官方 Android 参考核对

2026-11-30。用户提出可用官方 Android 作为参考。公开核心功能与 iOS 接近，但不能根据支持仓库认定全部功能及状态完全相同。

- [官方 Android 功能公告](https://github.com/bookorbit/bookorbit/issues/2001)：多格式阅读、听书与朗读、离线、Notebook、Activity、请求，以及 Android 系统集成。
- [官方支持仓库](https://github.com/bookorbit/bookorbit-android-support)：公开树为支持/隐私页面与问题模板，未提供 Android 应用工程。
- [开发者说明 #3](https://github.com/bookorbit/bookorbit-android-support/issues/3)：确认应用源码未在支持仓库公开。此仓库不能作为可直接合并的应用上游。

以下仅表示检查时的公开问题状态；开放需求并不单独证明某个新版本没有实现，仍须结合实际应用验证。

| 参考 | 检查时状态 | 对齐关注点 |
| --- | --- | --- |
| [#71](https://github.com/bookorbit/bookorbit-android-support/issues/71) | open | 按播放速度计算剩余时间 |
| [#10](https://github.com/bookorbit/bookorbit-android-support/issues/10) | open | 朗读文字高亮颜色 |
| [#14](https://github.com/bookorbit/bookorbit-android-support/issues/14) | open | 折叠屏双页 |
| [#16](https://github.com/bookorbit/bookorbit-android-support/issues/16) | open | 请求管理 |
| [#4](https://github.com/bookorbit/bookorbit-android-support/issues/4) | open | 音量键翻页 |
| [#43](https://github.com/bookorbit/bookorbit-android-support/issues/43) | open | Wear OS 对应能力 |
| [#20](https://github.com/bookorbit/bookorbit-android-support/issues/20) | closed | 书库快速切换 |
| [#53](https://github.com/bookorbit/bookorbit-android-support/issues/53) | open | 官方独立 APK 发布 |

后续参考顺序：官方 Android 的实际页面与交互为 Android 包的直接参考，iOS 1.12 保留为功能查漏基准，BA-C01 至 BA-C50 定制能力继续保留。已有 iOS 参考外观实现不因本次核对自动移除，也不据此认定已与官方 Android 全部页面一致。

应用身份、签名与数据迁移继续独立维护。本分支尚不是最终正式交付；仅当完整差异清单和设备范围验收完成，才更新群晖安装包。


## 当前实施

原生图书请求以独立入口接入普通服务端接口，先完成手动申请和本人请求处理。仍需继续元数据查找、扫描和完整请求页面核对。其余页面继续按 IOS_112_ACCEPTANCE.md 逐项验证，当前开发分支不更新正式版本号。


## 2026-11-30 Google Play公开基准

已读取[官方商店](https://play.google.com/store/apps/details?id=app.bookorbit.reader)，身份为`app.bookorbit.reader`，不是社区客户端`com.bookorbit`。取得8张1080×1920官方截图，URL与哈希见[参考清单](testing/official-android-reference.json)，原图仅供本机分析，不作为应用资产。

截图覆盖首页、书库、有声播放器、阅读器、同步听读、活动、外观和笔记本。Android底部为标准五项导航，当前iOS浮动导航存在已确认差异。笔记本还有日常回顾、筛选与分组状态，现有简化页面不能视为完整对齐。截图不能验证全部菜单、错误、离线及账户状态，正准备Google Play模拟器安装官方应用继续核对。商店页面可访问不等于已成功安装。


## 2026-11-30 official app runtime reference

Installed and signed in to app.bookorbit.reader 1.0.0 (7) through Google Play (com.android.vending), on a Google Play API35 ARM64 emulator. User authorized ADB interaction. Credentials are excluded from code and documents; screenshots remain local. See testing/official-android-live-reference.json for capture fingerprints.

Observed states:

- Home: stacked-cover resume carousel, reading action, weekly activity bars. Actual configuration differs from the store screenshot.
- Navigation: five standard same-bar tabs, Home/Library/Downloads/Search/More. The custom client now uses a standard bottom bar while retaining configured entries and order.
- Library: three-column covers, library switcher, search, filters, sort and overflow.
- Downloads empty state: currently reading books, estimated storage, single and all-book download actions.
- Search: barcode entry, Reading/Finished/Audiobooks/Comics shortcuts and genre counts.
- More: account, Activity/History/Notebook, Book requests/Uploads, Settings.
- Settings: home, appearance, covers, requests visibility, EPUB/PDF/comic/TTS, page turns, keep awake, reading orientation and mobile-data policies.
- Details: centered cover/title, primary Read action, status/download/collections, rating/language/genre; overflow includes share, email, edit, metadata refresh and delete. No production delete, rating or metadata edit was executed.
- Requests: Find/Mine/Queue, title/author/barcode and Ebook/Audiobook/Both. Custom requests still have layout and management gaps.

Notebook displays "This phone could not be verified". Only its visible layout and failure state are observed; normal-data behavior is not accepted. Device verification was not bypassed and server policy was not changed. This is not complete feature or visual parity.


Home settings additionally confirm four current-book styles (Glass, Bookshelf, Fan, Orbit), three reading-summary styles (Week, Pages, Tiles), and three cover-caption modes (None, Title, Title and author). These are configurable layout choices, not a store/runtime version discrepancy. The observed account uses Orbit and Week; no preference was changed during this inspection.
