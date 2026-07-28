# gav-renaming Specification

## Purpose
TBD - created by archiving change nes-patch-2026. Update Purpose after archive.
## Requirements
### Requirement: GroupId 去特征化

本项目发布坐标的 GroupId MUST 从 `org.springframework.data` 重命名为 `cn.bjca.footstone.bpring.data`，以规避 SCA 工具按官方 GAV 特征误报 CVE。

`cn.bjca.footstone.bpring.data` 与同属 data 线的 `spring-data-commons` / `spring-data-keyvalue` NES fork 共用同一 GroupId（`.data` 后缀），与 framework 线（`cn.bjca.footstone.bpring`，无后缀）区分。

#### Scenario: GroupId 重命名

- **WHEN** 构建并发布本项目
- **THEN** 发布 POM 中的 `groupId` 为 `cn.bjca.footstone.bpring.data`

#### Scenario: Java 包名保持不变

- **WHEN** 下游项目依赖本项目
- **THEN** Java 源码中的 `import org.springframework.data.redis.*` 无需修改
- **AND** 仅 Maven 坐标发生变化

### Requirement: ArtifactId 去特征化

本项目的 ArtifactId MUST 从 `spring-data-redis` 重命名为 `bjca-footstone-bpring-data-redis`，遵循家族统一规则 `spring-<x>` → `bjca-footstone-bpring-<x>`。

#### Scenario: 主制品重命名

- **WHEN** 构建本项目
- **THEN** 发布的 ArtifactId 为 `bjca-footstone-bpring-data-redis`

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

### Requirement: Parent 引用处理

parent MUST 保留原坐标 `org.springframework.data.build:spring-data-parent`，**不 fork `spring-data-build`**，并锚定上游已正式发布的稳定版本 `3.5.13`（而非当前上游快照 `3.5.14-SNAPSHOT`，也不改为 `-nes.patch` 版本）。该正式版 parent 已存在于本地 `~/.m2/repository/org/springframework/data/build/spring-data-parent/3.5.13/`，本地与内网私服均可解析。

> 决策理由：parent POM 仅提供依赖管理与插件配置，不构成运行时制品，也不携带需去特征化的运行时 GAV 特征。锚定上游正式发布的 `3.5.13` 可避免额外 fork `spring-data-build`，简化维护链路，并消除官方 `3.5.14-SNAPSHOT` parent 离线不可解析的风险（已实证）。子项目自身发布版本 `3.5.13-nes.patch.1-SNAPSHOT` 与 parent 版本 `3.5.13` 无需一致。

#### Scenario: 父 POM 坐标与版本

- **WHEN** 检查 `pom.xml` 的 `<parent>`
- **THEN** groupId 为 `org.springframework.data.build`，artifactId 为 `spring-data-parent`，version 为 `3.5.13`
- **AND** `<relativePath/>` 置空，强制从仓库解析

#### Scenario: 父 POM 可解析

- **WHEN** 执行 `./mvnw -s settings.xml clean install`
- **THEN** 构建能从 `~/.m2` 或内网私服成功解析 `spring-data-parent:3.5.13`
- **AND** 构建产物不残留官方运行时 GAV 特征

### Requirement: JPMS 模块名保持

`java-module-name`（`spring.data.redis`）MUST 保持不变，避免破坏下游 JPMS `requires` 声明。

#### Scenario: 模块名不变

- **WHEN** 检查发布制品的自动模块名
- **THEN** 自动模块名仍为 `spring.data.redis`

### Requirement: 构建依赖顺序约束

本项目构建前 MUST 确保 Framework `6.2.19-nes.patch.1`、Data Commons / KeyValue `3.5.13-nes.patch.1` 已达到 `nexus-verified` 或更高状态。

#### Scenario: RELEASE 前置制品已就绪
- **WHEN** Redis RELEASE 准备开始
- **THEN** 三个上游均可从 Nexus RELEASE 解析
- **AND** 缺失时构建明确失败，不回退官方或 SNAPSHOT 坐标

