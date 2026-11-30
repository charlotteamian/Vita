# 安全政策 / Security Policy

## 支持的版本 / Supported Versions

安全修复仅针对最新稳定发布版本与 `main` 分支提供。

| 版本 | 是否支持安全更新 |
|---|---|
| 最新 Release / `main` | ✅ 支持 |
| 更早版本 | ❌ 请升级至最新版本 |

---

## 报告安全漏洞 / Reporting a Vulnerability

如果你发现了与数据安全、凭据保护、加密备份、网络传输或更新校验相关的潜在漏洞，**请勿通过公开 Issue 披露细节**。

请通过 GitHub 私有安全通告渠道提交报告：

- 👉 [提交私有安全报告（GitHub Security Advisories）](https://github.com/charlotteamian/Vita/security/advisories/new)

请在报告中尽量提供以下信息（提交前请先脱敏个人健康数据与真实密钥）：

1. 漏洞类型与受影响模块（如本地存储、AI 客户端、导入解析、应用更新等）；
2. 受影响的 Vita 版本号、Android 系统版本与复现步骤；
3. 预期安全行为与实际风险影响评估；
4. 如已有修复思路或补丁建议，也欢迎一并附上。

维护者会在收到报告后尽快确认、评估影响并协调修复与披露时间表。

---

## 安全模型概览 / Security Model Summary

Vita 的设计以「最小权限 + 本地优先 + 传输强加密」为核心原则：

- **本地数据与自动备份隔离**：健康数据库与应用配置默认仅存于 Android 应用沙盒内；显式禁用系统云备份与设备迁移（`android:allowBackup="false"` 及显式排除规则），防止敏感数据静默外泄。
- **硬件/系统级密钥保护**：AI API Key 按服务商独立存储，并通过 Android Keystore（AES-256-GCM）加密；切换服务商不会跨端点复用密钥。
- **全链路 HTTPS**：系统层通过 `android:usesCleartextTraffic="false"` 与 `network_security_config.xml` 禁止明文 HTTP，应用层 AI 直连客户端同样拒绝非 `https://` URL。
- **可选加密导出备份**：手动 SAF JSON 备份支持口令加密（PBKDF2-HMAC-SHA256 + AES-256-GCM，随机盐与随机 IV），且导出内容不包含登录会话、API Key 或应用设置。
- **签名更新校验**：应用内 GitHub 更新流程在调用系统安装器前，会核对 `applicationId`、更高的 `versionCode`、固定签名证书 SHA-256 与 APK SHA-256 校验值；发布端由 `scripts/verify_apk.py` 强制门禁检查。
- **输入边界防护**：Apple 健康 ZIP 导入实施解压体积上限与事务分批写入；JSON 备份读取限制最大体量；Open-Meteo 天气请求强制将坐标粗化至 ~11 km。

### 安全边界说明

以下场景超出了应用自身可以完全保证的防护边界：

- 已被 Root、解锁 Bootloader 或感染恶意特权软件的设备环境；
- 你主动启用 BYOK AI 洞察后，所选第三方 AI 服务商侧的数据留存与合规策略；
- 第三方非官方接口（如 Garmin 网页/移动接口）上游策略变更。
