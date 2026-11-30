# 贡献指南 / Contributing to Vita

感谢你关注并愿意参与 **Vita** 的开源开发！无论是修复 Bug、优化交互、完善翻译，还是补充单元测试与文档，都非常欢迎提交 Issue 或 Pull Request。

---

## 技术栈与架构概览

- **语言与平台**：Kotlin 2.0.21（JVM target 17），Android `minSdk = 28`（Android 9），`compileSdk / targetSdk = 35`
- **构建工具**：Android Gradle Plugin 8.7.3，Gradle 8.9，KSP 2.0.21-1.0.28
- **UI 与导航**：Jetpack Compose（BOM 2024.12.01）、Material 3、Navigation Compose、Vico 2.0 图表库
- **数据与持久化**：Room 2.6.1（导出 schema 与无损迁移）、Jetpack DataStore、Android Keystore、kotlinx.serialization
- **同步与网络**：Android Health Connect SDK、WorkManager、OkHttp 4.12（仅 HTTPS）
- **依赖注入**：采用轻量化手动依赖容器 `AppContainer` 与 `VitaViewModelFactory`，不引入 Hilt/Dagger

代码分层位于 `app/src/main/java/com/vita/healthtracker/`：

- `data/`：Room 实体/DAO/迁移、Health Connect、Garmin 同步、Apple 健康导入、手机计步器、加密备份、BYOK AI 客户端、更新器与仓储层
- `domain/`：健康状态基线评分、睡眠解析、运动分类与跨源去重、周期模型与异常检测等纯业务逻辑
- `ui/`：主题、导航、通用组件与各功能页面（`today`、`life`、`stats`、`trends`、`settings`、`onboarding`、`help` 等）

---

## 本地开发环境与常用命令

### 环境要求

- **JDK 17**（推荐使用 Android Studio 自带 JBR 或 Eclipse Temurin 17）
- **Android SDK 35**（`platforms;android-35` 与 `build-tools;35.0.0`）
- **Python 3.10+**（用于运行 `scripts/` 下的发布校验单元测试）

将仓库克隆到本地后，在根目录配置 `local.properties`（已被 `.gitignore` 忽略），指向你的 Android SDK 路径，或设置 `ANDROID_HOME` 环境变量。

### 常用构建与验证命令

```bash
# 运行 Android 单元测试
./gradlew :app:testDebugUnitTest

# 运行 Android Lint 静态检查
./gradlew :app:lintDebug

# 编译 Debug APK（包名 com.vita.healthtracker.debug）
./gradlew :app:assembleDebug

# 编译开源 Release APK（包名 com.vita.healthtracker，启用 R8 混淆与资源缩减）
./gradlew :app:assembleRelease

# 运行发布校验脚本单元测试
python3 -m unittest discover -s scripts -p 'test_*.py'
```

> 说明：提交 PR 前，请至少确保 `:app:testDebugUnitTest`、`:app:lintDebug`、`:app:assembleDebug` 与 `scripts` Python 单测全部通过。

---

## 编码与提交规范

### 1. 代码风格与健壮性
- 优先使用不可变 `data class`、纯函数与清晰的状态模型，避免全局可变状态与隐式副作用。
- 所有外部数据源调用（Health Connect、Garmin API、Open-Meteo、AI API、SAF 文件读写）必须妥善捕获异常并保持对 `CancellationException` 的重新抛出，确保设备不支持或断网时应用不崩溃。
- 网络请求必须强制使用 `https://`，不得引入明文 HTTP 或关闭证书校验。
- **Garmin 认证流程稳定性**：除非 Issue 明确针对登录故障并经过充分验证，否则请勿随意改动 `GarminAuthClient.kt` 的 SSO / Cookie / OAuth 认证逻辑。

### 2. 文案与多语言
- 所有用户可见文案应放入 `app/src/main/res/values/strings.xml`（及对应的多语言资源目录），避免在 Composable 或 ViewModel 中硬编码界面文本。
- 新增面向用户的提示、设置项或免责声明时，保持表述中性、普适，不带个人化假设。

### 3. Room 数据库变更规则
- Vita **不启用破坏性迁移兜底**，以保护用户本地健康历史数据。
- 任何表结构变更都必须：
  1. 递增 `VitaDatabase` 版本号；
  2. 在 `VitaMigrations.kt` 中编写并注册对应的无损 `Migration`；
  3. 提交 KSP 自动生成的 schema JSON（`app/schemas/.../<version>.json`）；
  4. 补充相应的单元测试验证迁移或 schema 结构。

### 4. 安全与隐私红线
- **严禁提交**个人健康导出文件、数据库文件（`*.db`）、备份 JSON、账号凭据、AI API Key、签名私钥（`*.keystore` / `*.jks`）或任何包含个人本地绝对路径的配置。
- 如涉及新权限或新外部网络端点，请同步更新 [PRIVACY.md](PRIVACY.md) 与 `README.md` / `README.en.md`。

---

## Pull Request 流程

1. 先搜索现有 [Issues](https://github.com/charlotteamian/Vita/issues) 或新建 Issue 讨论较大的架构/功能改动。
2. Fork 仓库并从 `main` 拉出语义清晰的分支（如 `fix/sleep-timezone`、`feat/metric-unit-toggle`）。
3. 保持提交原子化、说明清晰，为新逻辑或修复的 Bug 补充单元测试。
4. 若修改了界面，请在 PR 描述中附上深色/浅色模式截图（**请务必使用脱敏或测试数据，勿暴露个人隐私与真实凭据**）。
5. 确认 GitHub Actions **Android CI** 检查全部变绿。

向本仓库提交贡献即表示你同意你的代码按照 [MIT License](LICENSE) 开源分发。
