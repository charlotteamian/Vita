<div align="center">

<h1>Vita</h1>

<p><strong>本地优先、隐私友好的 Android 个人健康与生活追踪助手</strong></p>

<p>
  <a href="https://github.com/charlotteamian/Vita/releases/latest"><img src="https://img.shields.io/github/v/release/charlotteamian/Vita?style=flat-square&label=Release" alt="Latest Release" /></a>
  <a href="https://github.com/charlotteamian/Vita/actions/workflows/android-ci.yml"><img src="https://github.com/charlotteamian/Vita/actions/workflows/android-ci.yml/badge.svg" alt="Android CI" /></a>
  <img src="https://img.shields.io/badge/Android-9%2B%20(API%2028%2B)-3DDC84?style=flat-square" alt="Android 9+" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-blue?style=flat-square" alt="MIT License" /></a>
</p>

<p>
  <a href="README.en.md">English</a> ·
  <a href="PRIVACY.md">隐私声明</a> ·
  <a href="CHANGELOG.md">更新日志</a> ·
  <a href="https://github.com/charlotteamian/Vita/releases/latest">下载 APK</a>
</p>

</div>

---

Vita 将手环、手表与日常记录统一保存在你自己的手机里，**无自建后台、无遥测统计、无广告**，不依赖云端账号即可随时随地查看与分析个人健康数据。

## 界面预览

| 今日概览 | 日常记录 | 数据统计 | 趋势洞察 |
| :---: | :---: | :---: | :---: |
| <img src="docs/assets/today.png" alt="今日概览" width="210" /> | <img src="docs/assets/record.png" alt="日常记录" width="210" /> | <img src="docs/assets/data.png" alt="数据统计" width="210" /> | <img src="docs/assets/trends.png" alt="趋势洞察" width="210" /> |

## 核心功能

### 1. 多源数据聚合（仅限受支持数据源）
- **Garmin 直连同步**：支持 Garmin 国际区（`garmin.com`）与中国区（`garmin.cn`）直连同步步数、心率、睡眠分期、压力、身体电量与运动记录。
- **Android Health Connect**：通过系统标准健康接口汇聚已授权应用写入的健康数据。
- **Apple 健康历史导入**：支持解析 iOS 导出的 `export.zip` / `export.xml`，完整迁移历史健康档案。
- **手机内置计步器**：在未佩戴 Garmin 手表时，利用设备计步传感器自动补齐日常步数。

### 2. 四大核心页面
- **今日**：步数、运动、睡眠、心率/静息心率、身体电量与压力摘要、状态评分与异常提醒，以及每日心情速记与 AI 今日简报。
- **记录**：日程规划、习惯打卡、多维心情轨迹（含日期补记与天气标记）与生理期记录及贝叶斯周期预测。
- **数据**：步数、心率、睡眠、运动与压力/身体电量分项深度图表，支持日期切换与 Garmin / 手机数据细节查看。
- **趋势**：支持周、月、年跨度对比分析、长期规律洞察与 AI 周报/月报总结。

### 3. 可选自带密钥 AI 洞察（BYOK）
- 默认完全关闭，仅在你主动配置 API Key 并点击分析时才向所选服务商发起 HTTPS 请求；密钥按服务商分项使用 Android Keystore + AES-256-GCM 加密存储。
- 内置 **DeepSeek、Claude、OpenAI、Kimi、通义千问（Qwen）、智谱（Zhipu）、Gemini、OpenRouter** 以及 **自定义 HTTPS OpenAI 兼容端点**。

### 4. 个性化与细节体验
- 支持浅色、深色与跟随系统主题，提供中/英文界面、公制/英制单位切换以及自定义每日目标和首页卡片布局。
- 支持通知权限管理、自定义情绪提醒时段、凌晨零散步行过滤，以及系统最近任务隐私防截屏开关。

## 隐私与备份

- **本地存储与受控网络**：常规健康记录保存在本地 Room SQLite 数据库，已禁用系统云备份（`allowBackup="false"`）。仅在你主动启用对应功能时访问网络：Garmin 官方接口、Open-Meteo 粗略天气（经纬度保留 1 位小数，约 11 km 精度）、自选 AI 服务商以及手动检查 GitHub Releases 更新（内置 SHA-256 与签名校验）。详细数据边界与权限说明请阅读 [PRIVACY.md](PRIVACY.md)。
- **加密备份与一键清除**：支持通过系统文件选择器导出或导入 JSON 备份（可选 passphrase 的 AES-256-GCM 加密），也可随时一键彻底清空全部本地数据。

## 安装与构建

前往 [GitHub Releases](https://github.com/charlotteamian/Vita/releases/latest) 下载最新签名 APK 安装使用。

> **覆盖升级提示**：保留数据升级时请直接覆盖安装新版本 APK，**切勿先卸载旧版**，否则应用私有数据会被系统一并删除。

<details>
<summary>从源码构建与技术栈</summary>

- **技术栈**：Kotlin 2.0.21 · Jetpack Compose (Material 3) · Navigation Compose · Room 2.6.1 (KSP) · Android Health Connect · WorkManager · Jetpack DataStore · Vico 2.0 · OkHttp 4.12 · kotlinx.serialization
- **环境要求**：Android Studio（含 JDK 17+）、Android SDK Platform 35、`minSdk 28`

```bash
# 运行单元测试并构建 Debug / Release APK
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease

# 运行 Lint 与脚本单测
./gradlew :app:lintDebug
python3 -m unittest discover -s scripts -p 'test_*.py'
```

更多说明见 [CONTRIBUTING.md](CONTRIBUTING.md)、[docs/releases.md](docs/releases.md) 与 [SECURITY.md](SECURITY.md)。

</details>

## 免责声明与开源许可

- **健康与非医疗声明**：本应用内的健康统计、趋势分析、生理期与受孕窗口推算以及 AI 解读仅供参考与日常健康管理，**不构成医疗诊断、治疗建议或避孕依据**；如有身体不适或专业疑问，请咨询执业医师。
- **第三方商标声明**：Garmin®、Apple Health®、Google Health Connect™ 及各可选 AI 与天气服务均为各自权利人所有，本项目与上述实体无任何官方关联或背书关系。
- **开源协议**：基于 [MIT License](LICENSE) 开源。
