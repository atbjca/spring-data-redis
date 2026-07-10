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

版本号 MUST 遵循 `X.Y.Z-nes.patch.N-SNAPSHOT` 格式，并与 data 线其他 NES fork（`spring-data-commons` / `spring-data-keyvalue`）版本号保持一致，锚定在上游最后正式发布号 `3.5.13`（而非当前上游快照号 `3.5.14`）。

#### Scenario: 版本格式

- **WHEN** 检查 `pom.xml` 的 `version`
- **THEN** 版本号为 `3.5.13-nes.patch.1-SNAPSHOT`

### Requirement: 依赖坐标联动

本项目的运行时依赖中，凡属 NES fork 家族的坐标 MUST 同步替换为 fork 坐标，避免同时引入官方坐标与 NES 坐标的重复制品。第三方库（非 Spring 家族）坐标 MUST 保持上游不变。

替换后的 Spring 家族依赖坐标如下：

| 依赖 | 原坐标 | NES fork 坐标 | 作用域 |
|------|--------|--------------|--------|
| spring-data-keyvalue | `org.springframework.data:spring-data-keyvalue:${springdata.keyvalue}` | `cn.bjca.footstone.bpring.data:bjca-footstone-bpring-data-keyvalue:3.5.13-nes.patch.1-SNAPSHOT` | compile |
| spring-tx | `org.springframework:spring-tx` | `cn.bjca.footstone.bpring:bjca-footstone-bpring-tx:6.2.19-nes.patch.1-SNAPSHOT` | compile |
| spring-oxm | `org.springframework:spring-oxm` | `cn.bjca.footstone.bpring:bjca-footstone-bpring-oxm:6.2.19-nes.patch.1-SNAPSHOT` | compile |
| spring-aop | `org.springframework:spring-aop` | `cn.bjca.footstone.bpring:bjca-footstone-bpring-aop:6.2.19-nes.patch.1-SNAPSHOT` | compile |
| spring-context-support | `org.springframework:spring-context-support` | `cn.bjca.footstone.bpring:bjca-footstone-bpring-context-support:6.2.19-nes.patch.1-SNAPSHOT` | compile |

> `spring-data-commons` 经 `spring-data-keyvalue` 传递，其坐标由 keyvalue fork 决定；本项目属性 `${springdata.commons}` 若被父 POM / keyvalue 引用，MUST 对齐 `3.5.13-nes.patch.1-SNAPSHOT`。

第三方库 MUST 保持上游坐标不变：

| 依赖 | 坐标 | 作用域 |
|------|------|--------|
| jedis | `redis.clients:jedis:6.0.0` | optional |
| lettuce-core | `io.lettuce:lettuce-core:6.6.0.RELEASE` | optional |
| netty-* | `io.netty:*:4.1.121.Final`（经 lettuce 传递，版本视 cve-remediation 定） | compile / test |
| jackson-databind / jackson-core / jsr310 | `com.fasterxml.jackson.*:2.19.4` | optional |
| commons-beanutils | `commons-beanutils:commons-beanutils:1.9.4`（版本视 CVE-2025-48734 应对定） | optional |
| commons-pool2 | `org.apache.commons:commons-pool2:2.11.1` | optional |
| reactor-core | `io.projectreactor:reactor-core` | optional |
| micrometer-* | `io.micrometer:*` | optional |
| kotlin-* / kotlinx-* | `org.jetbrains.kotlin*` | optional |
| xstream | `com.thoughtworks.xstream:xstream:1.4.21` | test |

> framework 依赖版本 `6.2.19-nes.patch.1-SNAPSHOT` 已在本地 `~/.m2/repository/cn/bjca/footstone/bpring/` 核实可解析。原 `pom.xml` 中 `spring-tx` / `spring-oxm` / `spring-aop` / `spring-context-support` 未显式声明版本（由父 POM 传递管理）；改 fork 坐标后 MUST 显式声明版本（建议用属性 `${bpring.framework}` 统一管理）。

#### Scenario: NES 家族依赖替换

- **WHEN** 检查发布 POM 的 `<dependencies>`
- **THEN** `spring-data-keyvalue` / `spring-tx` / `spring-oxm` / `spring-aop` / `spring-context-support` 均指向 `cn.bjca.footstone.bpring*` 坐标并带显式 fork 版本
- **AND** 运行时（compile）作用域 MUST NOT 出现 `org.springframework*` 官方坐标

#### Scenario: 第三方依赖保持原样

- **WHEN** 检查 `jedis` / `lettuce` / `jackson-*` / `commons-*` / `netty` / `micrometer` / `kotlin` / `xstream` 等第三方依赖坐标
- **THEN** GroupId / ArtifactId 保持上游官方值不变

#### Scenario: 依赖树无官方 Spring 双份制品

- **WHEN** 执行 `./mvnw -s settings.xml dependency:tree`
- **THEN** compile 作用域的 Spring 家族制品 MUST 全部为 fork 坐标
- **AND** MUST NOT 同时出现官方 `org.springframework*` 与 fork 坐标的双份运行时制品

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

由于本项目 compile 依赖 `bjca-footstone-bpring-data-keyvalue`，并经其传递依赖 commons / framework fork，构建前 MUST 确保这些兄弟 fork 制品已先行构建并部署至本地 `~/.m2` 或内网私服，否则依赖无法解析。

#### Scenario: 兄弟 fork 制品缺失时的构建

- **WHEN** 本地 `~/.m2` 与内网私服均无 `bjca-footstone-bpring-data-keyvalue:3.5.13-nes.patch.1-SNAPSHOT` 或其传递的 commons / framework fork
- **THEN** 构建 MUST 明确失败并提示先构建对应 fork（不得回退到官方坐标）

#### Scenario: 前置制品已就绪

- **WHEN** 构建前核验 `~/.m2`
- **THEN** MUST 确认 `bjca-footstone-bpring-data-keyvalue` / `bjca-footstone-bpring-data-commons:3.5.13-nes.patch.1-SNAPSHOT`、`bjca-footstone-bpring-tx/oxm/aop/context-support:6.2.19-nes.patch.1-SNAPSHOT`、`spring-data-parent:3.5.13` 均可解析

