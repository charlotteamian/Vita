## 变更摘要 / Summary

<!-- 请简明说明本次 PR 解决了什么问题或新增了哪些能力 -->

- 关联 Issue / Related issue: #

## 变更类型 / Type of Change

- [ ] Bug 修复 / Bug fix
- [ ] 新功能 / New feature
- [ ] 重构或性能优化 / Refactor or performance improvement
- [ ] 安全加固 / Security hardening
- [ ] 文档或构建脚本更新 / Documentation or build/CI update

## 验证清单 / Verification Checklist

- [ ] `./gradlew :app:testDebugUnitTest` 通过
- [ ] `./gradlew :app:lintDebug` 通过
- [ ] `./gradlew :app:assembleDebug` 编译通过（如涉及发布或 R8，已验证 `:app:assembleRelease`）
- [ ] `python3 -m unittest discover -s scripts -p 'test_*.py'` 通过（如涉及发布脚本或配置）
- [ ] 新增用户可见文案均已写入 `strings.xml`（无硬编码界面文本）
- [ ] 如修改 Room 表结构：已递增数据库版本、添加无损 `Migration` 并提交导出 schema JSON
- [ ] 已确认不包含个人健康数据、API Key、凭据、私钥或本机绝对路径
- [ ] 如新增权限或外部网络请求：已同步更新 `PRIVACY.md` 与 `README.md` / `README.en.md`

## 界面截图 / Screenshots (if applicable)

<!-- 如有 UI 改动，请附上脱敏/测试数据截图 -->
