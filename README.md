<div align="center">

# Vita

**把多源健康数据与日常记录留在手机本地，安静地读懂身体变化。**  
*A local-first, open-source Android health tracker that unifies your wearables, phone sensor, sleep, moods, and habits.*

[![Latest Release](https://img.shields.io/github/v/release/charlotteamian/Vita?style=flat-square&color=0ea5e9&label=Release)](https://github.com/charlotteamian/Vita/releases/latest)
[![Android CI](https://img.shields.io/github/actions/workflow/status/charlotteamian/Vita/android-ci.yml?branch=main&style=flat-square&label=Android%20CI)](https://github.com/charlotteamian/Vita/actions/workflows/android-ci.yml)
[![Android 9+](https://img.shields.io/badge/Android-9%2B%20(API%2028)-3DDC84?style=flat-square&logo=android&logoColor=white)](#快速上手)
[![Kotlin & Compose](https://img.shields.io/badge/Kotlin%20%2B%20Compose-Material%203-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](#技术栈与本地构建)
[![License: MIT](https://img.shields.io/badge/License-MIT-22c55e?style=flat-square)](LICENSE)

[下载最新版](https://github.com/charlotteamian/Vita/releases/latest) · [界面预览](#界面预览) · [隐私与数据边界](PRIVACY.md) · [更新日志](CHANGELOG.md) · [English](README.en.md)

</div>

---

## 为什么做 Vita

- **多源聚合，没有手表也能用**  
  打通 **Garmin（国际区 / 中国区）**、**Android Health Connect**（桥接三星、小米、Fitbit 等设备）、**Apple 健康 ZIP / XML 历史导入**，以及**手机内置计步器**。无需绑定单一硬件生态，零手表设备也能直接开始记录。
- **真正读懂身体节律**  
  基于 **60 天个人基线** 的每日状态参考分、**四阶段睡眠分期与时区修正**、可在设置中自由开关的**贝叶斯生理周期预测**，再加上**时刻制情绪日志**与**自定义习惯打卡**，把客观生理指标与主观感受放在同一时间轴里。
- **数据完全归你所有**  
  默认纯本地 **Room SQLite** 存储、关闭 Android 系统云端自动备份；支持基于 SAF 的**可选 AES-256-GCM 口令加密 JSON 备份**与设置页**一键清除全部数据**。AI 洞察完全按需启用，支持 **9 家大模型 API 直连（BYOK）**，零中转服务器、零广告、零埋点。

---

## 界面预览

> 截图展示位已预留于 [`docs/assets/`](docs/assets/README.md)。将脱敏真机截图放入该目录后，取消下方表格注释即可在首页展示。

<!--
| 今日总览 | 情绪与习惯记录 | 数据统计与日历 | AI 趋势洞察 |
| :---: | :---: | :---: | :---: |
| ![今日总览](docs/assets/today.png) | ![情绪与习惯记录](docs/assets/record.png) | ![数据统计与日历](docs/assets/data.png) | ![AI 趋势洞察](docs/assets/trends.png) |
-->

---

## 核心页面一览

Vita 采用简洁的四标签底部导航（设置入口收纳于「今日」页右上角）：

| 页面 | 核心能力 |
|---|---|
| **今日** | 查看步数、运动、睡眠、心率、压力、身体电量、血氧等当天指标，自定义首页指标卡片开关与每日目标（步数 / 活动热量 / 运动时长）；查看 60 天个人基线状态参考分、今日简报与异常提醒。 |
| **记录** | 以时刻为单位记录一天中的多次情绪标签与备注，支持自定义情绪与任意时刻提醒；建立并管理个人习惯、日历补打卡与连续记录；可选开启生理周期与经间出血/症状记录。 |
| **数据** | 按日、周、月、年与全部历史查看多维度统计图表，通过数据日历快速回看任意一天；查看四阶段睡眠与运动详情，自由编辑运动标题、分类与备注，并可浏览已归档的 Garmin 日明细。 |
| **趋势** | 由**可选的 BYOK AI 洞察**驱动：在设置中配置自有大模型 API Key 后，按需生成中长期健康趋势分析与多指标关联解读并保存在本地；未配置时清晰引导完成设置，绝不后台静默上传数据。 |

> 其他通用能力：深色 / 浅色 / 跟随系统主题、公制 / 英制单位切换、自定义步幅、防窥隐私屏、可选夜间短步行过滤、首次启动新手引导与内置帮助中心。

---

## 可选 AI 洞察（BYOK 直连）

AI 洞察默认关闭，需由你在 **设置 → AI 洞察** 中填入自己的 API Key 并确认数据发送说明后才会启用。所有请求由手机**仅通过 HTTPS 直连**目标服务商，API Key 按服务商独立隔离并通过 **Android Keystore（AES-256-GCM）** 加密保存；提示词性别中立，并随系统语言自动适配中文或英文。

内置 9 个直连预设：

| 服务商 | 默认协议 | 默认模型示例 | 端点 |
|---|---|---|---|
| **DeepSeek** | OpenAI Compatible | `deepseek-chat` | `https://api.deepseek.com/v1` |
| **Claude** | Anthropic Messages | `claude-sonnet-4-6` | `https://api.anthropic.com` |
| **OpenAI** | OpenAI Compatible | `gpt-5.1` | `https://api.openai.com/v1` |
| **Kimi** | OpenAI Compatible | `kimi-latest` | `https://api.moonshot.cn/v1` |
| **通义千问** | OpenAI Compatible | `qwen-plus` | `https://dashscope.aliyuncs.com/compatible-mode/v1` |
| **智谱** | OpenAI Compatible | `glm-4.6` | `https://open.bigmodel.cn/api/paas/v4` |
| **Gemini** | OpenAI Compatible | `gemini-2.5-flash` | `https://generativelanguage.googleapis.com/v1beta/openai` |
| **OpenRouter** | OpenAI Compatible | `anthropic/claude-sonnet-4.5` | `https://openrouter.ai/api/v1` |
| **自定义** | OpenAI Compatible | 自定义模型名 | 任意 `https://` 兼容端点 |

---

## 快速上手

支持 **Android 9 及以上（API 28+）**。

1. **下载并安装 APK**  
   前往 [GitHub Releases](https://github.com/charlotteamian/Vita/releases/latest) 下载 `Vita-<版本>.apk` 并安装。首次启动会自动进入**新手引导**，后续也可随时在 **设置 → 帮助中心** 查阅各数据源接入与常见问题。  
   > 已有通过本仓库 Releases 安装的旧版用户直接覆盖安装即可，**切勿先卸载或清除数据**；安装后可在 **设置 → 检查更新** 获取并校验后续版本。
2. **连接你的数据来源**  
   在 **账号授权 / 设置** 中按需启用：
   - **Health Connect**：授予所需读写权限（支持部分授权），同步三星、小米、Fitbit 等手表/手环写入系统的数据；
   - **Garmin 同步**：直连登录国际区或中国区账号，按需拉取增量或历史数据；
   - **Apple 健康导入**：选择导出的 `export.zip` 或 `export.xml` 导入历史记录；
   - **手机内置计步器**：无穿戴设备时直接启用本机步数传感器。
3. **按需配置偏好、AI 与备份**  
   在 **设置** 中调整主题、单位制、每日目标与生理周期开关；需要时配置 BYOK AI Key，并通过 SAF 导出**支持口令加密的 JSON 备份**妥善保存。

---

## 隐私与网络边界

Vita **不自建后端、不收集遥测、不包含广告**。常规健康数据完全留在你的手机本地。

```mermaid
flowchart LR
    subgraph Sources["数据来源（本地 / 按需同步）"]
        HC["Android Health Connect"]
        AH["Apple 健康 ZIP / XML"]
        Sensor["手机内置计步器 & 手动记录"]
        Garmin["Garmin 国际区 / 中国区"]
    end

    subgraph Device["用户手机（Vita 本地沙盒）"]
        DB["Room SQLite 本地数据库"]
        KS["Android Keystore + DataStore"]
        SAF["SAF JSON 备份（可选 AES-256-GCM 加密）"]
    end

    subgraph OptionalNet["可选外部 HTTPS 端点（均需主动触发）"]
        AI["自选 AI 服务商 HTTPS API（BYOK）"]
        Weather["Open-Meteo（仅 ~11 km 粗略坐标）"]
        GH["GitHub Releases（手动检查更新）"]
    end

    HC --> DB
    AH --> DB
    Sensor --> DB
    Garmin <-->|"HTTPS 直连"| DB
    DB <--> SAF
    DB -. "主动触发分析" .-> AI
    KS -. "按需读取本机加密 Key" .-> AI
    Device -. "开启天气后按需查询" .-> Weather
    Device -. "手动检查更新" .-> GH
```

完整数据与网络清单（详情请参阅 [PRIVACY.md](PRIVACY.md)）：

| 组件 / 端点 | 访问时机 | 存储或传输范围 |
|---|---|---|
| **本地 Room 数据库 & Android Keystore** | 始终离线本机处理 | 所有健康指标、日志与本地加密密钥；已禁用 Android 系统云备份与设备自动迁移（`allowBackup="false"`）。 |
| **Garmin 同步**（`connect.garmin.com` / `connect.garmin.cn`） | 仅在登录并手动/定时同步时 | 手机直连 Garmin 官方服务拉取健康与运动数据，不经过第三方中转。 |
| **可选 BYOK AI 洞察**（所选服务商 HTTPS 端点） | 仅配置 Key、确认提示并主动点击分析时 | 仅发送聚合健康摘要、情绪备注、习惯概况及（启用周期时）周期上下文；强制 `https://`。 |
| **可选天气背景**（`api.open-meteo.com`） | 仅显式开启天气并授权粗略位置时 | 经纬度四舍五入至 `0.1°`（约 **11 km** 粗略精度），从不传输精确 GPS。 |
| **GitHub 更新检查**（`api.github.com` / `github.com`） | 仅在设置页点击「检查更新」时 | 拉取最新版本清单与 APK，本地核验包名、版本、签名指纹与 SHA-256 后交由系统安装。 |

如需彻底退出，可随时在 **设置 → 清除全部数据** 一键清空所有本地健康记录、偏好设置、加密密钥、更新缓存与 Garmin 本地会话。

---

## 技术栈与本地构建

- **技术栈**：Kotlin 2.0.21 · Jetpack Compose（Material 3）· Navigation Compose · Room 2.6.1（KSP）· Android Health Connect · WorkManager · Jetpack DataStore · Vico 2.0 · OkHttp 4.12 · kotlinx.serialization
- **环境要求**：JDK 17、Android SDK 35（`minSdk = 28`，`targetSdk = 35`）、Python 3.10+（发布校验单测）

```bash
# 运行单元测试、编译 Debug 与启用 R8 混淆的开源 Release APK
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease

# 运行 Android Lint 与发布工具单元测试
./gradlew :app:lintDebug
python3 -m unittest discover -s scripts -p 'test_*.py'
```

- 参与开发与代码规范：[贡献指南](CONTRIBUTING.md)
- 版本管理、签名校验与构建类型说明：[发布与构建指南](docs/releases.md)
- 安全模型与漏洞私有上报：[安全政策](SECURITY.md)

---

## 免责声明与开源许可

> **医疗与非避孕免责声明**：Vita 仅用于个人健康记录、运动复盘与信息参考，**不是医疗器械**。应用内的所有指标、基线状态参考分、异常提醒、可选生理周期预测（含易孕期 / 低受孕概率期估算）及可选 AI 解读均**不构成任何医疗诊断、治疗或专业医学建议，也不得用于避孕或临床决策**。如有健康疑虑，请咨询专业医疗人员。

> **第三方商标与非官方集成声明**：Garmin®、Apple Health®、Samsung Health®、Xiaomi / Mi Fitness®、Fitbit®、Google Health Connect™ 及所列各 AI / 天气服务品牌均为其各自所有者的商标或注册商标。Vita 为独立开源项目，与上述任何企业或机构无隶属、授权或背书关系。

本项目基于 [MIT License](LICENSE) 开源发布。Copyright © 2026 Vita Contributors.
