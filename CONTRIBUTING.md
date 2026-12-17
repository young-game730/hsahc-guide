# 参与开发

感谢你查看这个项目。它是一个个人自用的离线攻略 App，代码结构简单，欢迎提 Issue 或 PR，但请先阅读下面的边界。

## 项目边界

- 项目保持**完全离线**：不声明 `INTERNET` 权限，不引入账号、云同步、广告或统计 SDK。
- 不接收游戏客户端修改、破解、外挂、私服、自动化脚本或绕过游戏限制的代码。
- 内置资料只允许收录有来源、可核对、允许分享的内容；不收录未授权的付费内容、私密聊天记录或含个人信息的截图。
- 不提交他人的个人备份、私密图片/视频，以及任何 token、keystore、服务器私钥或真实域名凭据。

## 构建环境

- JDK 17
- Android SDK Platform 35
- Gradle 8.11.1（仓库自带 wrapper，首次运行会自动下载）

```bash
# Windows
gradlew.bat assembleDebug

# Linux / macOS
./gradlew assembleDebug
```

如果 Gradle 找不到 Android SDK，请设置 `ANDROID_HOME`，或在项目根目录创建 `local.properties`：

```properties
sdk.dir=/path/to/Android/Sdk
```

`local.properties` 已被 `.gitignore` 忽略，不要提交。

Release 构建默认使用 `~/.android/debug.keystore` 签名，仅用于侧载测试：

```bash
gradlew.bat assembleRelease
```

正式分发时请修改 `app/build.gradle` 中的 `signingConfigs.release`，使用自己的签名密钥，并且不要把密钥和密码提交到仓库。

## 代码结构

```text
app/src/main/java/com/zc/hsahcguide/
  data/       数据模型、SQLite、图片/视频存储、备份、种子数据、偏好设置
  content/    Markdown 子集、搜索、计算器
  export/     分享长图渲染
  vm/         AppViewModel
  ui/         Compose 页面与组件
```

新增功能请尽量沿用现有分层：数据读写放在 `data/`，纯逻辑放在 `content/`，UI 状态收敛到 `AppViewModel`。

## 提交内容

1. Fork 仓库并从 `main` 创建分支。
2. 保持改动聚焦，一个 PR 解决一个问题。
3. 提交前至少完成一次 `assembleDebug`，并在模拟器或真机启动检查。
4. PR 描述中写明：改动目的、验证方式、涉及的数据来源（如有）。
5. 提交信息建议使用 `feat:`、`fix:`、`docs:`、`refactor:`、`test:` 等前缀。

## 报告问题

提 Issue 时请包含：

- App 版本（例如 1.1.1 / versionCode 3）；
- 设备型号、Android 版本；
- 复现步骤、期望结果与实际结果；
- 相关截图或日志（注意先裁掉昵称、联盟、充值记录等个人信息）。

**不要**在 Issue 中上传完整的备份 ZIP 或包含隐私的照片/视频。

## 数据贡献

- 游戏数值、概率、价格、掉落等资料必须注明来源、适用版本和获取日期；没有可靠来源的内容只作为待核实笔记，不写成确定数据。
- 攻略正文请使用自己的话整理；引用他人内容需获得授权并标注作者/出处。
- 内置图鉴结构调整（系列、图鉴链、别名）请在 PR 中说明依据。

## 许可

提交代码即表示同意以本仓库的 [MIT License](LICENSE) 授权。游戏名称、图标等第三方素材不包含在该授权内，详见 [NOTICE.md](NOTICE.md)。
