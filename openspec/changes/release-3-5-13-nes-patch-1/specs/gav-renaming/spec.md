## MODIFIED Requirements

### Requirement: 版本号规范化

版本号 MUST 遵循 `X.Y.Z-nes.patch.N` RELEASE 格式，并与 Data Commons / KeyValue `3.5.13-nes.patch.1` 对齐。

#### Scenario: RELEASE 版本格式
- **WHEN** 检查 `pom.xml` 的 `version`
- **THEN** 版本号为 `3.5.13-nes.patch.1`

### Requirement: 依赖坐标联动

本项目运行时的 NES 家族依赖 MUST 全部使用已发布并经 Nexus 验证的 RELEASE 坐标，不得混入内部 SNAPSHOT。第三方库坐标与已批准安全版本保持不变。

#### Scenario: NES 家族 RELEASE 依赖
- **WHEN** 检查项目和生成 POM
- **THEN** Data KeyValue / Commons 使用 `3.5.13-nes.patch.1`
- **AND** Spring Framework 依赖使用 `6.2.19-nes.patch.1`
- **AND** 内部 `cn.bjca.footstone` 依赖版本不以 `-SNAPSHOT` 结尾

### Requirement: 构建依赖顺序约束

本项目构建前 MUST 确保 Framework `6.2.19-nes.patch.1`、Data Commons / KeyValue `3.5.13-nes.patch.1` 已达到 `nexus-verified` 或更高状态。

#### Scenario: RELEASE 前置制品已就绪
- **WHEN** Redis RELEASE 准备开始
- **THEN** 三个上游均可从 Nexus RELEASE 解析
- **AND** 缺失时构建明确失败，不回退官方或 SNAPSHOT 坐标
