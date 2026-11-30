# 构建类型、发布流程与签名维护

本文档说明 Vita 的构建变体定位、GitHub Releases 自动化发布流水线、签名校验机制以及本地构建方法。

---

## 构建类型说明

Vita 在 `app/build.gradle.kts` 中提供三种构建类型，分别面向开源自构建、官方 OTA 更新渠道与日常开发：

| 构建类型 | 包名 (`applicationId`) | 特性 | 适用场景 |
|---|---|---|---|
| **`release`**（开源标准构建） | `com.vita.healthtracker` | 启用 R8 代码混淆与资源缩减（`isMinifyEnabled = true`、`isShrinkResources = true`），非可调试 | 自行从源码编译、社区 Fork 或使用自有签名证书独立分发 |
| **`personal`**（官方 GitHub OTA 渠道） | `com.vita.healthtracker.debug` | `isDebuggable = false`，绑定 `distribution.properties` 中锁定的发布证书指纹 | 本仓库 [charlotteamian/Vita](https://github.com/charlotteamian/Vita) 的官方 GitHub Releases 渠道，确保已有用户原地无损覆盖升级 |
| **`debug`**（本地开发构建） | `com.vita.healthtracker.debug` | `versionNameSuffix = "-debug"`，使用本机开发签名 | 日常开发与本地调试（不可直接覆盖官方 OTA 安装包） |

### 官方 OTA 渠道的稳定发布身份

为保障已通过本仓库历史版本安装的设备可平滑覆盖更新而不丢失本地健康数据库，`personal` 渠道在 `distribution.properties` 中固定了包名、仓库坐标与发布证书 SHA-256 指纹：

```text
applicationId=com.vita.healthtracker.debug
updateRepository=charlotteamian/Vita
signingCertificateSha256=71b7801a44bd4ee9227e4c0e97e40c5b4b9432db68622a18c0aa58e65c7bb048
```

- 相同的包名、固定签名证书与严格递增的 `versionCode` 共同保证原地升级安全。
- **既有用户更新时切勿先卸载旧应用或清除应用数据**；如系统安装器提示签名不兼容，请保留现有应用并核对 APK 来源与校验值。
- `distribution.properties` 仅保存公开校验标识；签名私钥**永不提交到 Git**，也不随 APK、Release 或日志公开。

---

## 发布新版本流程（Maintainers）

1. 在 `main` 分支合入已通过审查的改动，并同步更新 `CHANGELOG.md` 中对应版本号的变更说明。
2. 编辑根目录 `version.properties`，同时递增 `versionCode` 与 `versionName`（例如 `versionCode=3`、`versionName=0.3.0`）。
3. 确认 **Android CI**（`.github/workflows/android-ci.yml`）全部通过（包含 `scripts` Python 单测、Android 单元测试、Lint 与 debug 编译）。
4. 通过以下任一方式触发 **Publish Android update**（`.github/workflows/android-release.yml`）：
   - 在 GitHub 仓库进入 **Actions → Publish Android update → Run workflow**，选择 `main` 分支运行；或
   - 推送与 `version.properties` 匹配的语义化标签（例如 `v0.3.0`）。请勿同时手动触发并推送同一标签。
5. 发布完成后，检查 [GitHub Releases](https://github.com/charlotteamian/Vita/releases) 页面中的版本说明与全部附件。

> 发布门禁（`scripts/check_release_version.py`）会自动拒绝重复标签、版本号倒退或缺少 `release-manifest.json` 的历史基线；若需修复已发布版本的问题，应递增版本并发布新版本，而非篡改旧 Release 附件或覆盖旧标签。

---

## 发布产物与端到端校验

`Publish Android update` 工作流会执行 `personal` 变体的单元测试、Lint 检查与签名编译，随后运行 `scripts/verify_apk.py` 强制核对 `applicationId`、`versionCode`、`versionName`、`debuggable=false` 与固定签名证书 SHA-256，生成以下三个标准附件：

| 附件 | 用途 |
|---|---|
| `Vita-<版本>.apk` | 经签名的 Android 安装包 |
| `release-manifest.json` | 供应用内「设置 → 检查更新」核验的版本、包名、签名指纹与 APK SHA-256 清单 |
| `SHA256SUMS` | 发布附件的 SHA-256 校验值文件，方便用户离线手工校验 |

应用内更新器下载 APK 后，会在本地完成清单校验与 SHA-256 比对，再交由 Android 系统安装器经用户确认安装（首次使用需按系统提示允许安装未知来源应用）。升级前建议在设置页导出 JSON 备份（可选口令加密）；备份涵盖健康与生活记录，不包含 Garmin 凭据、AI API Key 或应用偏好设置。

---

## GitHub 签名 Secrets 配置（官方 OTA 渠道）

官方发布流水线在 **Settings → Secrets and variables → Actions → Repository secrets** 中读取以下四项机密变量：

| Secret 名称 | 说明 |
|---|---|
| `VITA_SIGNING_KEYSTORE_B64` | 既有发布 keystore 的 Base64 编码内容 |
| `VITA_SIGNING_STORE_PASSWORD` | keystore 密码 |
| `VITA_SIGNING_KEY_ALIAS` | 私钥 alias |
| `VITA_SIGNING_KEY_PASSWORD` | 私钥密码 |

- 若更换维护环境，应从安全的离线加密备份中恢复既有 keystore，**不要重新生成新证书覆盖原密钥**，也不要通过修改 `distribution.properties` 中的指纹绕过校验。
- 签名私钥备份必须存放在仓库外部的安全离线介质中，绝不可上传至公开仓库或 Release 附件。

---

## 本地构建与校验

环境要求：**JDK 17**、**Android SDK 35**（含 `platforms;android-35` 与 `build-tools;35.0.0`）与 **Python 3.10+**。

### 1. 开源标准构建（任何贡献者 / 用户）

```bash
export JAVA_HOME="/path/to/jdk-17"
export ANDROID_HOME="/path/to/android-sdk"

# 运行单元测试、Lint 与开源 Release APK 编译（启用 R8 混淆与资源缩减）
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease

# 运行发布校验脚本单元测试
python3 -m unittest discover -s scripts -p 'test_*.py'
```

生成的开源 Release APK 位于 `app/build/outputs/apk/release/`（如需使用自有证书签名，可在本地使用 `apksigner` 或配置私有 `signingConfigs`）。

### 2. 官方 OTA 渠道本地构建（需持有对应发布密钥）

可通过环境变量指定 keystore 路径与凭据（切勿写入仓库文件）：

```bash
export VITA_SIGNING_KEYSTORE_PATH="/secure/offline/path/vita-release.keystore"
export VITA_SIGNING_STORE_PASSWORD="..."
export VITA_SIGNING_KEY_ALIAS="..."
export VITA_SIGNING_KEY_PASSWORD="..."

./gradlew :app:testPersonalUnitTest :app:lintPersonal :app:assemblePersonal
python3 scripts/verify_apk.py \
  --apk app/build/outputs/apk/personal/app-personal.apk \
  --output-dir build/distribution
```

校验通过的产物会输出至 `build/distribution/`。

---

## 数据库迁移与验证边界

- Vita 的 Room 数据库**不启用破坏性迁移兜底**。每次数据结构变动都必须递增 `VitaDatabase` 版本、编写无损 `Migration` 并提交导出 schema JSON（`app/schemas/`）。
- 仓库缺少早期历史 v4 schema，因此自动化流程无法声称对包含 v4 在内的全部远古版本完成了端到端自动迁移验证。
- CI 与 `scripts/verify_apk.py` 负责验证编译、单测、Lint、包标识与签名完整性；真实设备上的原地覆盖安装、历史健康数据保留、系统权限与第三方同步链路，仍需在有真实数据的 Android 设备上回归确认。
