## MODIFIED Requirements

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
