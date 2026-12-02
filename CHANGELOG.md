# Changelog

本文档记录 Vita 的重要版本变更，遵循 [Keep a Changelog](https://keepachangelog.com/zh-CN/1.1.0/) 规范与[语义化版本](https://semver.org/lang/zh-CN/)。

## [Unreleased]

---

## [0.3.0] - 2026-12-02

面向公开开源与通用用户体验的全面重构、安全加固与活动圆环日历升级。

### Added
- **活动圆环日历与统一习惯补打卡**：数据页月历升级为三圈同心活动圆环（步数 / 活动热量 / 运动时长）并叠加习惯打卡微角标，支持在主日历中统一完成习惯补打卡与每日闭环查看；默认每日目标调整为 10,000 步 / 400 kcal / 30 分钟运动时长（均可在设置中自定义）。
- **首次启动引导与帮助中心**：新增首次启动多步骤新手引导，并在设置页提供可随时回看的「帮助中心」。
- **加密 JSON 备份**：SAF 导出/导入新增可选口令加密（PBKDF2-HMAC-SHA256 + AES-256-GCM），同时保持向后兼容旧版明文 JSON 备份。
- **Android Keystore 密钥隔离存储**：AI API Key 改为按服务商预设独立存储，并由 Android Keystore（AES-256-GCM）加密保护，支持无缝迁移历史明文配置。
- **通用偏好与自定义设置**：新增主题模式（深色 / 浅色 / 跟随系统）、公制/英制单位切换、可自定义每日目标（步数 / 活动热量 / 运动时长）与步幅、可选生理周期总开关、可选防窥/隐私屏开关、任意时刻情绪提醒，以及可选夜间短步行过滤开关。
- **一键清除全部数据**：在设置页提供一键清空全部本地健康记录、偏好设置、加密凭据、更新缓存与 Garmin 本地会话的能力。
- **开源治理与文档**：新增 `LICENSE`（MIT）、`PRIVACY.md`、`CHANGELOG.md`、`CONTRIBUTING.md`、`SECURITY.md`、`README.en.md` 以及 GitHub Issue / PR 模板。

### Changed
- **AI 洞察全面转向 HTTPS 直连（BYOK）**：强制仅允许 `https://` 端点，拒绝明文 HTTP；重构 AI 提示词为性别中立并自动适配系统语言（中文 / English），仅在开启生理周期且存在记录时附带周期上下文；首次发送前需明确确认隐私提示。
- **天气位置粗化保护**：Open-Meteo 天气查询经纬度四舍五入至小数点后 1 位（约 11 km 粗略精度），避免暴露精确位置。
- **Android 清单与构建安全加固**：关闭 `allowBackup` 与 `usesCleartextTraffic`，新增 `network_security_config.xml` 并完善云备份/设备迁移排除规则；移除 6 项未使用的 Health Connect 权限与高频传感器权限；为开源 `release` 构建启用 R8 代码混淆与资源缩减，并替换占位启动图标为定制 Vita 自适应图标。
- **运动分类与周期术语中性化**：保留各数据源的规范运动类型（不再强制将高心率步行/徒步归入「强度健身」）；将周期模型中的「安全期」调整为更严谨的中性表述「低受孕概率期」。
- **文档与发布流程通用化**：清理仓库内个人笔记与私有环境引用，改进 GitHub Release 自动说明生成并保留安装包校验流水线。

### Fixed
- **Health Connect 同步修复**：补齐全部 7 类记录的分页游标（`pageToken`）遍历；按已授权权限交集执行按日聚合，避免部分授权导致快照丢失；独立记录 Health Connect 同步游标，并正确汇总每日运动时长与纯心率/体重日期。
- **Garmin 同步与并发修复**：引入 `SyncMutex` 串行协调手动与后台同步并消除 Cookie 并发修改风险；修复睡眠与 Body Battery 接口解析、静态心率 `0` 值与 BMR 热量重复累加问题；为 Android 15（`targetSdk=35`）前台服务补齐 `onTimeout` 处理与取消竞态保护。
- **Apple 健康导入修复**：增加多来源优先级去重、睡眠片段 90 分钟间隔聚类（避免跨白天午睡合并）、SQLite 事务分批写入（≤500 条/批）与 ZIP 解压体积上限保护。
- **手机计步器与统计逻辑修复**：修复首次读取系统累计步数导致当日步数异常暴涨的问题，补齐 `ACTIVITY_RECOGNITION` 权限检查并保护更高来源的里程与热量数据；修复跨源去重时已删除运动被复活、午睡覆盖主睡眠以及 `SpO₂ = 0` 触发误报的问题。
- **数据库与周期记录升级**：Room 升级至 v17（含 `MIGRATION_16_17` 无损迁移与导出 schema），为经间出血引入结构化 `recordType` 字段，并支持向 Health Connect 的幂等写入与删除同步。

### Removed
- **移除徽章成就体系**：移除记录页徽章板块与成就弹窗，完整保留习惯管理、日历补打卡与连续记录功能。
- **移除局域网 AI 桥接服务**：彻底移除旧版局域网桥接组件与明文 HTTP 桥接模式，统一采用安全直连 BYOK HTTPS API。
- **清理个人开发备忘文件**：移除仓库根目录的个人工作流备忘与私有环境说明文档。

---

## [0.2.0]

### Added
- **签名发布与应用内更新**：接入 GitHub Actions 签名发布流水线、`scripts/verify_apk.py` 校验脚本、`release-manifest.json` 与 `SHA256SUMS`，在设置页支持检查、下载、本地校验并调用系统安装器完成覆盖更新。
- **四标签导航架构**：重构底部导航为「今日 / 记录 / 数据 / 趋势」，将设置收纳至今日页右上角入口。
- **多来源与深度健康视图**：新增 Apple 健康 ZIP/XML 导入、手机内置计步器、Garmin 原始数据日视图、四阶段睡眠详情、身体电量全天曲线、天气背景关联、时刻制情绪日志、自定义习惯与经间出血/症状记录。

### Changed
- 优化统计页图表切换稳定性与月/年聚合展示，新增数据日历、回到今日与运动记录本地编辑能力。
- 强化后台同步调度（WorkManager 与同步前台服务）及跨源运动去重。

---

## [0.1.0]

### Added
- **初始版本发布**：基于 Kotlin、Jetpack Compose、Room 与 Android Health Connect 搭建纯本地健康追踪应用。
- 支持今日健康总览、日/周/月/年统计图表、手动生理周期记录与预测、SAF JSON 备份导入导出以及后台定时同步。

[Unreleased]: https://github.com/charlotteamian/Vita/compare/v0.3.0...HEAD
[0.3.0]: https://github.com/charlotteamian/Vita/compare/v0.2.0...v0.3.0
[0.2.0]: https://github.com/charlotteamian/Vita/releases/tag/v0.2.0
[0.1.0]: https://github.com/charlotteamian/Vita/releases/tag/v0.1.0
