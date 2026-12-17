# 幻兽攻略

《幻兽爱合成》的**完全离线个人攻略书**：攻略、图鉴、数据表、小工具都在手机本机维护和查阅。

当前版本 **v1.1.1（候选版）** · Android 8.0+ · Kotlin + Jetpack Compose + 原生 SQLite · 不声明 `INTERNET` 权限

> 这是一个非官方、非商业的个人项目，与《幻兽爱合成》官方及发行方无关。仓库只包含攻略工具代码，以及名称、别名、图标、图鉴链结构等有限资料；不包含游戏客户端修改、破解、外挂或私服功能。详见 [NOTICE.md](NOTICE.md)。

## 截图

| 首页 | 攻略列表 | 图鉴 |
| --- | --- | --- |
| <img src="交付/截图/1.1.1_release_home.png" width="240" alt="首页" /> | <img src="交付/截图/1.1_guides.png" width="240" alt="攻略列表" /> | <img src="交付/截图/1.1.1_release_codex.png" width="240" alt="图鉴" /> |
| **数据表** | **小工具** | **分享长图** |
| <img src="交付/截图/1.1.1_table_editor.png" width="240" alt="数据表编辑" /> | <img src="交付/截图/1.1_tools.png" width="240" alt="小工具" /> | <img src="交付/截图/1.1_series_share.png" width="240" alt="系列分享长图" /> |

更多界面截图见 [交付/截图](交付/截图)。

## 下载与安装

| 文件 | 说明 |
| --- | --- |
| [交付/幻兽攻略_v1.1.1.apk](交付/幻兽攻略_v1.1.1.apk) | 最新候选 APK（约 17 MB），minSdk 26 / targetSdk 35 |
| [交付/SHA256_1.1.1.txt](交付/SHA256_1.1.1.txt) | v1.1.1 APK 的 SHA-256 校验值 |
| [交付/幻兽攻略_v1.1.0.apk](交付/幻兽攻略_v1.1.0.apk) | 1.1 基线版本 |
| [交付/幻兽攻略_Demo_v1.0.apk](交付/幻兽攻略_Demo_v1.0.apk) | 1.0 演示版 |

```bash
adb install -r 交付/幻兽攻略_v1.1.1.apk
```

也可以把 APK 传到手机后直接安装（需要允许安装未知来源应用），或从 [Releases](https://github.com/young-game730/hsahc-guide/releases/tag/v1.1.1) 下载同一 APK 与 SHA-256 文件。

> **签名说明：** 仓库内的 APK 使用本机 debug keystore 签名，方便侧载测试；不同签名的安装包不能互相覆盖升级。正式公开分发前，请用自己的签名密钥重新构建。

## 功能一览

- **攻略**：多级文件夹、图文/视频正文、封面、材料清单、步骤勾选、目录、阅读进度、收藏；攻略/图鉴/系列/数据表/术语五类链接与反向链接；一键复制内置说明为“我的攻略”；有实际修改才自动存草稿。
- **图鉴**：2554 条内置词条、213 个系列（212 条图鉴链 + 附录）；按系列、分组、名称、别名搜索；内置词条可本地编辑；单条或整个系列导出长图。
- **数据表**：地图格子数、冰块价格、开图顺序、建筑升级、幻兽养成等模板；自由加列/加行、逐格编辑、复制整表、表内查询与排序；整表导出长图。
- **分享长图**：青瓷 / 夜幕 / 羊皮纸三种风格，PNG / JPG，可选斜向水印与自定义文字；词条、系列、攻略、数据表都支持。
- **小工具**：物品合成（目标 / 混合多目标 + 多级库存 / 库存换算）、幻兽合成、卡冰成本、建筑升级；支持 3 合 1 与 5 合 2（零头用 3 合 1）。
- **我的**：我的内容、收藏、最近、全量 zip 备份/导入、主题/字号/背景/遮罩、三套桌面图标（青瓷 / 暖阳 / 墨夜）、水印默认值。
- **离线与数据安全**：不联网；相册用系统 Photo Picker，文件读写出 SAF；备份包含图片与视频；导入校验路径、大小和图片哈希。

## 构建

环境要求：

- JDK 17
- Android SDK Platform 35（compileSdk 35）
- 首次构建会自动下载 Gradle 8.11.1（仓库已包含 wrapper）

```bash
# Windows
gradlew.bat assembleDebug
gradlew.bat assembleRelease

# Linux / macOS
./gradlew assembleDebug
./gradlew assembleRelease
```

产物位于 `app/build/outputs/apk/`。如果 Gradle 找不到 SDK，请设置 `ANDROID_HOME`，或在项目根目录创建（已被 git 忽略的）`local.properties`：

```properties
sdk.dir=C:\\Users\\<你的用户名>\\AppData\\Local\\Android\\Sdk
```

Release 构建默认使用 `~/.android/debug.keystore` 签名，只适合侧载测试；正式分发请修改 `app/build.gradle` 中的 `signingConfigs.release`。更多说明见 [CONTRIBUTING.md](CONTRIBUTING.md)。

## 工程结构

```text
app/src/main/java/com/zc/hsahcguide/
  data/        Models、DemoDb、ImageStore、VideoStore、BackupManager、SeedData、WikiSeed、Prefs
  content/     MarkdownLite、Search、Calculators
  export/      ShareImageRenderer
  vm/          AppViewModel
  ui/          Root、Home、GuideList、GuideDetail、GuideEditor、Codex、Tables、
               Tools、Mine、Search、ShareDialogs、Components、Glossary、Theme
app/src/main/assets/
  demo/        folders.json、guides.json、glossary.json
  wiki/        items.json（精简图鉴种子）、icons/*.webp（2554 个图标）
交付/          APK、SHA-256 与精选截图
```

## 文档

| 文档 | 内容 |
| --- | --- |
| [文档导航.md](文档导航.md) | 全部文档的阅读顺序与用途 |
| [使用说明.md](使用说明.md) | 安装、上手路径、备份与隐私说明 |
| [v1.1说明.md](v1.1说明.md) | 1.1 实际功能、数据边界、验收范围 |
| [1.1.1更新文档.md](1.1.1更新文档.md) | 1.1.1 目标、实施记录与待验收项 |
| [功能文档.md](功能文档.md) | 1.0 产品设计稿（历史参考） |
| [开发文档.md](开发文档.md) | 1.0 技术设计稿（历史参考） |
| [全功能整合与优化方案.md](全功能整合与优化方案.md) | 后续功能整合与优化路线 |
| [幻兽攻略Online_开发设计与部署指南.md](幻兽攻略Online_开发设计与部署指南.md) | 未来在线内容更新方案（尚未实现） |
| [CHANGELOG.md](CHANGELOG.md) | 版本变更记录 |
| [NOTICE.md](NOTICE.md) | 版权、数据来源与免责声明 |

## 数据边界

内置图鉴只来自《幻兽小百科》的离线资源，包含：

- 物品名称与中文别名；
- 物品图标（按 SHA-256 去重）；
- 212 条图鉴链的系列名、成员与等级顺序；未入链的 761 件物品归入“附录”系列。

**没有导入**描述、属性、概率、掉落、商店、价格、配置表行等任何其他数据。内置词条在本机可编辑；删除后可通过“设置 → 恢复初始内容”找回名称和图标。攻略、数据表、图片、视频和设置完全由用户在本机创建。

## 验收状态

1.1.1 是**可构建、可运行的候选版**。已在 Pixel 6 API 35 模拟器验证：五栏顺序、首页、图鉴 2554 条 / 213 系列、攻略多级文件夹与链接跳转、词条编辑、系列与单条长图、空表长图、视频导入与播放、全量备份往返、小工具计算、图标切换。

尚未实测：从真实 1.1 安装库升级并逐项比对数据、攻略修订完整流程与视频回滚、300 行表全量查询与多行粘贴、真实 1.1 备份导入、深色/超大字体/读屏、Android 8–11 真机。详见 [1.1.1更新文档.md](1.1.1更新文档.md)。

## 版本

| 版本 | 日期 | 说明 |
| --- | --- | --- |
| v1.1.1 | 2026-12-12 | 视觉与写作体验优化、修订与来源字段、SQLite v3 / ZIP schema 3 |
| v1.1.0 | 2026-12-11 | 攻略/图鉴/数据表/小工具/备份的完整离线基线 |
| v1.0 Demo | 2026-12-10 | 首个可运行演示版 |

## 许可

- 源代码与文档：MIT License，见 [LICENSE](LICENSE)。
- 《幻兽爱合成》的游戏名称、图标及其他游戏素材，版权归原权利方所有。本仓库仅在个人学习与离线查阅范围内使用这些素材，不作商业用途；如权利方提出要求，将移除相关内容。详见 [NOTICE.md](NOTICE.md)。
