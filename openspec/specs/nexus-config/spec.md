# nexus-config Specification

## Purpose
TBD - created by archiving change nes-patch-2026. Update Purpose after archive.
## Requirements
### Requirement: Nexus 私服发布配置

`pom.xml` MUST 通过 `<distributionManagement>` 配置内网 Nexus 私服作为构件发布目标，URL 使用属性占位以便环境隔离。

#### Scenario: distributionManagement 配置

- **WHEN** 检查 `pom.xml`
- **THEN** MUST 存在 `<distributionManagement>`，包含 `releases`（`${nexusReleaseUrl}`）与 `snapshots`（`${nexusSnapshotUrl}`）两个仓库

#### Scenario: 属性由 settings 提供

- **WHEN** 执行发布
- **THEN** `${nexusReleaseUrl}` / `${nexusSnapshotUrl}` MUST 由 `~/.m2/settings.xml` 的 profile 属性解析
- **AND** server 凭证 id `releases` / `snapshots` MUST 与 settings 中一致

### Requirement: 私服依赖解析

构建 MUST 优先从内网 Nexus 私服解析依赖。目标 RELEASE 只能在本地验证和 Nexus 不存在性检查通过后发布一次。

#### Scenario: RELEASE 依赖从私服解析
- **WHEN** 协调主会话执行已记录的增量本地 install
- **THEN** 所有内部依赖从本地仓库或 Nexus RELEASE 解析
- **AND** 不使用内部 SNAPSHOT 仓库作为回退

#### Scenario: RELEASE 发布
- **WHEN** 协调主会话确认完整 publication 集不存在并执行获准的 no-clean deploy
- **THEN** `3.5.13-nes.patch.1` 发布到 `${nexusReleaseUrl}` 对应的 releases 仓库
- **AND** 不覆盖、删除或重发既有 RELEASE

