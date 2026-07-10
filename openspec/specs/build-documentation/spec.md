# build-documentation Specification

## Purpose
TBD - created by archiving change nes-patch-2026. Update Purpose after archive.
## Requirements
### Requirement: 交付文档完整性

MUST 提供面向使用者与运维的交付文档，至少包含用户手册与快速入门。

#### Scenario: 快速入门

- **WHEN** 查看 `doc/QUICK_START.md`
- **THEN** MUST 包含最小化的依赖引入、构建、测试步骤，使用新 GAV 坐标（`cn.bjca.footstone.bpring.data:bjca-footstone-bpring-data-redis`）
- **AND** MUST 说明构建前需先行部署 keyvalue / commons / framework fork 的前置条件与 Java 17 工具链要求

#### Scenario: 用户手册

- **WHEN** 查看 `doc/USER_MANUAL.md`
- **THEN** MUST 说明本 fork 的定位、GAV 变化、安全应对内容（排序注入由官方 3.5 基线 + keyvalue fork 携带、索引免疫、序列化缓解指引）、与官方版本的差异
- **AND** MUST 说明 Java 包名（`org.springframework.data.redis.*`）与 JPMS 模块名（`spring.data.redis`）保持不变，下游 `import` / `requires` 无需修改
- **AND** MUST 给出 `JdkSerializationRedisSerializer` 的安全使用建议（优先带白名单的序列化器、仅用于可信数据源）

#### Scenario: 需求与版本清单

- **WHEN** 查看 `doc/REQUIREMENTS.md`
- **THEN** MUST 列出目标版本、依赖版本清单（含第三方 jedis / lettuce / netty / jackson / commons 版本）、CVE 应对范围、Java 17 基线

#### Scenario: GAV 映射表

- **WHEN** 查看 `doc/GAV_MAPPING.md`
- **THEN** MUST 提供原始 GAV 与 NES GAV 的对照表（含本制品、parent、五条兄弟 fork 依赖、以及保持上游的第三方依赖）

### Requirement: 构建快捷命令

MUST 提供 `Makefile` 封装常用 Maven 构建命令，基于 Maven + Java 17。

#### Scenario: Makefile 目标

- **WHEN** 查看 `Makefile`
- **THEN** MUST 至少包含 `build`、`test`、`install`、`deploy` 目标
- **AND** 各目标 MUST 使用项目 / `~/.m2` 的 `settings.xml` 与 `mvnw`
- **AND** MUST 提供 `security`（依赖扫描）目标或等价的 SCA 快捷命令

#### Scenario: Java 17 工具链约束

- **WHEN** 通过 Makefile 执行构建
- **THEN** MUST 确保使用 Java 17 工具链（3.5 线基线）
- **AND** 构建产物 target 以官方 parent `3.5.13` 配置为准

