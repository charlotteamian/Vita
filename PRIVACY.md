# 隐私政策与数据边界 / Privacy Policy & Data Boundaries

**最后更新：2026 年**

Vita 是一款**本地优先（Local-First）**的开源 Android 健康与生活记录应用。Vita **不运营任何自有后端服务器**，不植入广告、埋点统计或第三方追踪 SDK。本文说明你的数据如何存储在手机本地、何时会在你明确操作下发起网络请求，以及你如何完整掌控或清除自己的数据。

---

## 1. 本地存储与系统备份保护

- **纯本地数据库**：你的步数、运动、睡眠、心率、压力、身体电量、血氧、体重、情绪日志、自定义习惯、可选生理周期记录、天气缓存及已归档的 Garmin 原始 JSON，全部存储在设备私有空间的 Room SQLite 数据库中。
- **敏感凭据本地加密**：用户配置的 AI API Key 按服务商独立隔离，并通过 Android Keystore（AES-256-GCM）加密存储；Garmin 登录态凭据仅保留在设备本地应用私有目录，绝不随代码或备份公开。
- **禁止系统静默上传**：应用在 Android 清单中显式关闭系统自动备份（`android:allowBackup="false"`），并在 `backup_rules.xml` 与 `data_extraction_rules.xml` 中排除本地数据库、SharedPreferences 与 DataStore 目录，防止健康数据、登录会话或 API Key 经由 Google 云端备份或设备迁移被静默同步出本机。

## 2. 手动备份与口令加密（SAF）

- Vita 通过 Android **存储访问框架（SAF）** 提供 JSON 全量导出与导入功能，备份文件的保存路径与读取来源完全由你手动选择。
- **可选口令加密**：导出时可选择设置口令，使用 **PBKDF2-HMAC-SHA256 + AES-256-GCM**（随机盐与随机 IV）加密为标准封装格式，同时也向后兼容旧版明文 JSON 备份导入。
- **备份范围**：备份仅包含健康与生活记录，**绝不包含** Garmin 登录凭据、AI API Key 或应用偏好设置。

## 3. Health Connect 权限范围

当你主动授予 Android Health Connect 权限时，Vita 仅在以下范围内读写数据（支持部分授权，未授权项目自动跳过）：

- **读取权限**：步数、距离、活动消耗热量、总消耗热量、爬楼层数、心率、静息心率、睡眠记录、运动记录、体重；当开启可选生理周期功能时，包含经期流量与生理周期记录。
- **写入权限**：仅在开启生理周期功能并由你手动记录经期时，将手动经期流量写回 Health Connect（并在删除时按确定性记录标识同步移除），不会修改其他健康记录。
- 未使用的传感器与高敏感权限（如速度、身高、体脂、高频采样传感器等）均未声明。

## 4. 网络通信边界（按需直连）

Vita 默认离线运行，并在系统层与应用层均禁止明文 HTTP（`usesCleartextTraffic="false"` 与 `network_security_config.xml`）。仅当你主动启用或触发对应功能时，设备才会通过 HTTPS 直连以下外部端点：

| 功能 | 目标端点 | 触发条件 | 传输内容与隐私控制 |
|---|---|---|---|
| **Garmin 同步（可选）** | `connect.garmin.com` / `connect.garmin.cn` | 你主动登录国际区或中国区账号并执行同步（或开启后台同步） | 设备直连 Garmin 官方服务拉取你的个人健康与运动数据；不经过任何 Vita 中转服务器。 |
| **AI 洞察（可选 BYOK）** | 你在设置中选定服务商的 HTTPS 端点（DeepSeek / Claude / OpenAI / Kimi / 通义千问 / 智谱 / Gemini / OpenRouter / 自定义 HTTPS OpenAI 兼容端点） | 你主动填写自己的 API Key、确认数据发送提示，并手动点击生成「今日简报」或「趋势分析」 | 仅在主动触发时发送聚合健康摘要、睡眠/运动统计、情绪标签与备注、习惯完成概况，以及（仅当开启周期追踪且存在记录时）周期摘要。数据留存、处理条款与计费均遵循所选 AI 服务商的隐私政策。 |
| **天气背景（可选）** | `https://api.open-meteo.com` | 你在设置中显式开启天气并授予「大致位置」（`ACCESS_COARSE_LOCATION`）权限 | 请求前会将经纬度四舍五入至小数点后 1 位（约 **11 km** 粗略网格精度），从不请求或传输精确 GPS 坐标。 |
| **应用更新检查（可选）** | `https://api.github.com/repos/charlotteamian/Vita/releases/latest`、`github.com`、`release-assets.githubusercontent.com` | 你在设置页手动点击「检查更新」 | 获取最新 Release 元数据与安装包；下载后在本地校验包名、版本号、固定签名证书 SHA-256 与 APK 文件 SHA-256，校验通过后交由 Android 系统安装器由你确认安装。 |

## 5. 你的控制权与一键清除全部数据

- **随时撤销授权**：你可随时在系统设置中撤回 Health Connect、位置、活动识别或通知权限，也可在应用内退出 Garmin 账号、关闭生理周期记录或删除已保存的 AI API Key。
- **一键清除全部数据**：在 **设置 → 清除全部数据** 中，你可以一键停止计步传感器、清空全部 Room 数据库表、清除 DataStore 偏好设置与 Android Keystore 中的加密密钥、清理已下载的更新缓存 APK，并在本地退出所有已登录的 Garmin 区服会话。

## 6. 医疗与非避孕免责声明

Vita 仅用于个人健康数据聚合、生活习惯记录与信息参考。**Vita 不是医疗器械**，其展示的指标、状态参考分、异常提醒、可选生理周期预测（含易孕窗口 / 低受孕概率期估算）以及可选 AI 生成解读，均**不构成任何医疗诊断、治疗、预防建议，也不得作为避孕或医疗决策的依据**。如有任何健康问题或症状，请咨询具备资质的医疗专业人员。

## 7. 第三方商标与非官方集成声明

Garmin®、Apple Health®、Samsung Health®、Xiaomi / Mi Fitness®、Fitbit®、Google Health Connect™、Open-Meteo、DeepSeek、Claude（Anthropic）、OpenAI、Kimi（Moonshot）、通义千问（Qwen）、智谱（Zhipu）、Gemini 与 OpenRouter 均为其各自所有者的商标或注册商标。Vita 是一个独立的开源项目，与上述任何公司或品牌均无隶属、合作、授权或背书关系。

---

## English Summary

Vita is a **local-first, open-source Android health tracker** with **no Vita backend server, no ads, and no analytics/tracking SDKs**.

- **On-Device Storage & Backup Protection**: All health metrics, workouts, sleep, moods, habits, optional cycle logs, and raw Garmin archives live locally in a private Room SQLite database. Android automatic cloud backup and device-to-device transfer are explicitly disabled (`android:allowBackup="false"`, with database, SharedPreferences, and DataStore excluded) so sensitive health records and credentials never upload silently. AI API keys are stored per-provider using **Android Keystore (AES-256-GCM)**.
- **Optional Encrypted SAF Backups**: Manual JSON export/import via Android Storage Access Framework supports optional passphrase encryption (**PBKDF2-HMAC-SHA256 + AES-256-GCM**) as well as backward-compatible plaintext JSON. Backups never include Garmin credentials, AI API keys, or app preferences.
- **Health Connect Scope**: Reads Steps, Distance, Active/Total Calories, Floors Climbed, Heart Rate, Resting Heart Rate, Sleep, Exercise Sessions, Weight, and (when cycle tracking is enabled) Menstruation Flow/Period. Writes Menstruation Flow only when manually logged by the user.
- **Strict HTTPS-Only External Requests (Opt-In Only)**:
  - **Garmin Direct Sync** (`connect.garmin.com` / `connect.garmin.cn`): Direct device-to-Garmin sync when signed in.
  - **BYOK AI Insights** (9 HTTPS-only provider presets or custom HTTPS OpenAI-compatible URL): Disabled by default; requires your own API key and explicit consent. Sends aggregated health summaries, mood notes, habit summaries, and (only if enabled & present) cycle context directly to your chosen provider under that provider's privacy policy.
  - **Optional Weather** (`api.open-meteo.com`): Opt-in coarse location rounded to `0.1°` (**~11 km**); exact GPS is never requested or sent.
  - **GitHub Releases Update Check** (`api.github.com` / `github.com`): On-demand check in Settings; verifies package ID, version code, pinned signing certificate SHA-256, and APK SHA-256 before invoking the system installer.
- **One-Click Clear All Data**: Settings includes **Clear All Data**, which stops sensors, wipes all Room tables, clears DataStore preferences and Keystore secrets, removes cached update APKs, and signs out local Garmin sessions.
- **Medical & Trademark Disclaimers**: Vita is for general wellness and informational use only—not a medical device, and cycle predictions must **never** be used for contraception or medical decisions. All third-party product and brand names (Garmin, Apple, Samsung, Xiaomi, Fitbit, Google Health Connect, etc.) are trademarks of their respective owners; Vita is an independent, unofficial open-source project.
