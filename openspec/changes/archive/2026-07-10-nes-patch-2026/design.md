# Design — nes-patch-2026（spring-data-redis-2.7 NES fork）

> 本文档记录 spring-data-redis-2.7 NES fork 改造的技术设计与关键决策。
> 遵循 TDD：确需实修的本体点先写触发用例，再改业务代码；继承 / 免疫 / 缓解项以证据链论证。
> **不预设结论**：本体应对结论以 `cve-assessment` 阶段 dependency-check 扫描 + 官方通告核实为准。

## Context

| 项 | 值 |
|----|-----|
| 基线版本 | 上游 `2.7.19-SNAPSHOT`；改造后锚定已发布正式版 `2.7.18` 为基线与 parent 版本 |
| 目标版本 | `2.7.18-nes.patch.1-SNAPSHOT` |
| 构建工具 | Maven（`mvnw`，本项目自带 wrapper） |
| 私服 | 内网 Nexus（release / snapshot / 聚合 maven-public） |
| Git 分支 | `2.7.x-bjca-patch` |
| Java | **硬约束：产物必须兼容 Java 8**。工具链 `8.0.482-kona`（sdkman）。`mvnw` 默认解析到 Java 17，构建前须切换。修复 / 测试代码只用 Java 8 API 与语法（禁 var、List.of、Map.of 等 Java 9+） |
| 源码规模 | 539 main / 313 test Java 文件（约 keyvalue 的 7×） |

**核心约束**：`spring-data-redis` 2.7.x 属 EOL，官方仅在 3.5.x / 4.0.x 维护。本 fork 承担 NES 角色。

**与 keyvalue fork 的本质区别**：keyvalue 是 CVE-2026-41719 的**漏洞宿主本体**，必须自身实修 `SpelPropertyComparator`；redis 的排序注入链路 `RedisQueryEngine → SpelSortAccessor` 中，`SpelSortAccessor` / `SpelPropertyComparator` 均属 keyvalue 制品，redis 依赖 keyvalue fork 后修复**自动继承**（见 Decisions 决策 4）。因此 redis 本体大概率**零实修**，核心工作在依赖攻击面盘点与 GAV / 私服 / 文档。

**已完成的前置侦察（源码级证据，非臆测）**：

| 本体点 | 2.7 vs 本地 3.5 参照 | 初判 | 证据 |
|--------|---------------------|:---:|------|
| `RedisQueryEngine` | **逐行一致**，官方未改 | ✅继承 | 两版均 `new SpelSortAccessor(new SpelExpressionParser())`；修复在 keyvalue 层 |
| `core/convert/SpelIndexResolver` | **逐行一致**（`StandardEvaluationContext` 未变） | ⬜免疫 | 表达式源自 `@Indexed(expression=...)` 开发期可信配置，非外部输入；官方 3.5 亦未改 |
| `serializer/JdkSerializationRedisSerializer` | 用 spring-core `DeserializingConverter`，无类型白名单 | ⚠️缓解 / ❌不适用 | 非默认序列化器，需显式配置 + 可信数据源；无针对本组件的 CVE 编号 |

## Goals / Non-Goals

**Goals：**

- 完成一次系统的依赖攻击面盘点（dependency-check + 人工核实），对每条命中项给出 6 态归一化判定。
- 对经核实确有真实攻击面的本体代码，按 TDD backport 官方修复或实施缓解；对继承 / 免疫项给出证据链。
- 完成 GAV 去特征化，使 SCA 工具不再按官方坐标误报，且不破坏下游 `import` / JPMS `requires`。
- 配置内网 Nexus 私服，隔离外网依赖下载与制品发布。
- 交付完整文档体系：漏洞报告、每 CVE 独立文档、用户手册、快速入门、GAV 映射、需求清单、Makefile。

**Non-Goals：**

- 不对第三方依赖（`jedis` / `lettuce` / `netty` / `jackson` / `commons-beanutils` / `commons-pool2`）做 fork 去特征化，仅评估其版本是否需升级。
- 不 fork `spring-data-build`（parent），采用方案 A 锚定正式版 `2.7.18`。
- 不重复登记 framework / commons / keyvalue 已在各自 fork 修复的 CVE（仅登记本项目本体与直接依赖攻击面）。
- 不改动 Java 包名 `org.springframework.data.redis.*` 与模块名 `spring.data.redis`。
- 不引入项目未使用的第三方库或设计模式。

## Decisions

### 决策 1：构建工具 — Maven + Java 8

`spring-data-redis` 2.7 自带 `mvnw`，与 keyvalue fork 一致。**不引入 gradle**（gradle 要求针对 framework / kafka 那类 gradle 项目）。工具链 `8.0.482-kona`；构建统一用 `~/.m2/settings.xml`（内网 Nexus 镜像 + `nexusReleaseUrl` / `nexusSnapshotUrl` profile 属性）。

**替代方案**：迁移到 gradle —— 否决，无收益且扩大改动面、违背「不擅自引入」原则。

### 决策 2：GAV 去特征化命名（沿用 keyvalue 规范）

| 坐标 | 原值 | 新值 |
|------|------|------|
| groupId | `org.springframework.data` | `cn.bjca.footstone.bpring.data` |
| artifactId | `spring-data-redis` | `bjca-footstone-bpring-data-redis` |
| version | `2.7.19-SNAPSHOT` | `2.7.18-nes.patch.1-SNAPSHOT` |
| java-module-name | `spring.data.redis` | **保持不变** |

依赖坐标联动（Spring 家族换 fork，第三方保持上游）：

| 依赖 | 原坐标 | 新坐标 |
|------|--------|--------|
| spring-data-keyvalue | `org.springframework.data:spring-data-keyvalue` | `cn.bjca.footstone.bpring.data:bjca-footstone-bpring-data-keyvalue:2.7.18-nes.patch.1-SNAPSHOT` |
| spring-tx | `org.springframework:spring-tx` | `cn.bjca.footstone.bpring:bjca-footstone-bpring-tx:5.3.39-nes.patch.1-SNAPSHOT` |
| spring-oxm | `org.springframework:spring-oxm` | `cn.bjca.footstone.bpring:bjca-footstone-bpring-oxm:5.3.39-nes.patch.1-SNAPSHOT` |
| spring-aop | `org.springframework:spring-aop` | `cn.bjca.footstone.bpring:bjca-footstone-bpring-aop:5.3.39-nes.patch.1-SNAPSHOT` |
| spring-context-support | `org.springframework:spring-context-support` | `cn.bjca.footstone.bpring:bjca-footstone-bpring-context-support:5.3.39-nes.patch.1-SNAPSHOT` |
| jedis / lettuce / netty / jackson-* / commons-beanutils / commons-pool2 / reactor / kotlin-* | 上游 | **保持上游**（第三方，仅评估版本） |

> 注：原 `pom.xml` 中 `spring-tx` / `spring-oxm` / `spring-aop` / `spring-context-support` 未显式声明版本（由父 POM 传递管理）。改 fork 坐标后版本不再由官方父 POM 覆盖，须显式指定 `5.3.39-nes.patch.1-SNAPSHOT`（可用属性 `${bpring.framework}` 统一管理），具体在实现阶段核验依赖树后定。

### 决策 3：Parent 处理 — 方案 A（保留原坐标，版本锁正式版 2.7.18）

```
✅ 方案 A：保留 org.springframework.data.build:spring-data-parent，版本 2.7.18
   方案 B：同步 fork spring-data-build ──（未采用）工作量翻倍
   方案 C：扁平化去 parent            ──（未采用）丢失大量 plugin 管理
```

```xml
<parent>
  <groupId>org.springframework.data.build</groupId>
  <artifactId>spring-data-parent</artifactId>
  <version>2.7.18</version>   <!-- 原为 2.7.19-SNAPSHOT，改为已发布正式版 -->
  <relativePath/>
</parent>
```

理由：parent 只在构建期解析、不进发布制品 GAV 特征（SCA 扫的是制品自身坐标，已去特征化）；引用已发布 `2.7.18` 正式版彻底消除 SNAPSHOT 父 POM 私服解析不到的风险；`~/.m2` 已确认可解析。

### 决策 4：本体 CVE 应对 — 以「继承 + 免疫 + 缓解」为主线，实修待定案

**不预设 redis 有本体实修 CVE**。基于源码级前置侦察，初判如下（正式结论待 `cve-assessment`）：

- **CVE-2026-41719（SpEL 排序注入）→ ✅继承**：`RedisQueryEngine` 2.7 与 3.5 逐行一致，注入点与修复点均在 keyvalue 的 `SpelPropertyComparator`。redis 依赖 keyvalue fork（`2.7.18-nes.patch.1`，已含表达式简化 + `SimpleEvaluationContext.forReadOnlyDataBinding` + Java 常量比较器三处修复）后自动获得修复。**redis 侧仅补一条集成回归用例**（经 redis repository 排序查询验证注入被阻断），不改 redis 源码。
- **SpelIndexResolver（SpEL 二级索引）→ ⬜免疫**：表达式来自 `@Indexed(expression=...)` 注解，属开发期可信配置而非外部输入；官方 3.5 亦保留 `StandardEvaluationContext` 未改。判免疫，文档写清「输入源可信」的前提。
- **JdkSerializationRedisSerializer（JDK 反序列化）→ ⚠️缓解 / ❌不适用**：无类型白名单，但非默认序列化器、需显式配置 + 官方文档明确要求可信数据源；无针对本组件的独立 CVE 编号。判缓解并在文档给出「使用建议：优先 `GenericJackson2` / 白名单 / 仅可信数据」的安全指引。spring-core `DeserializingConverter` 自身安全修复归 framework fork。

**替代方案**：预先假定 redis 需实修某 CVE —— 否决，违背「不预设、避免知识幻觉」原则。若 `cve-assessment` 扫出确需实修的本体或依赖项，届时以 TDD 补充 `cve-remediation` 任务并回填本设计。

### 决策 5：CVE 排查方式 — dependency-check 扫描 + 人工核实并行

redis 依赖攻击面比 keyvalue 厚，采用 `~/dev/dependency-check` 做 SCA 扫描（离线本地库），命中项再以官方公告 / NVD 逐条人工核实适用性。重点区分作用域：

| 依赖 | scope / optional | 生产运行时攻击面 |
|------|:---:|:---:|
| jedis 3.8.0 / lettuce 6.1.10 | optional | 仅当用户显式启用对应驱动 |
| jackson-databind / jackson-core / jsr310 | optional | 仅当用户启用 Jackson 序列化 |
| commons-beanutils 1.9.4 | optional | 仅当用户启用相关映射 |
| commons-pool2 2.11.1 | optional | 连接池，常用 |
| netty 4.1.79（epoll/kqueue native） | **test** | 不进生产制品 |
| xstream 1.4.20 | **test** | 不进生产制品 |

「optional / test 作用域」是判定「不适用 / 免疫」的重要依据，须在文档中显式说明，避免 SCA 按坐标误判高危。

### 决策 6：私服配置（沿用 keyvalue）

`pom.xml` 增加 `<distributionManagement>`，URL 由 `${nexusReleaseUrl}` / `${nexusSnapshotUrl}` 提供（`~/.m2/settings.xml` profile）；server 凭证 id = `releases` / `snapshots`。

## Risks / Trade-offs

| 风险 | 缓解 |
|------|------|
| 构建依赖顺序：redis 依赖 keyvalue fork 及传递的 commons / framework fork | 已确认 `~/.m2` 全部可解析（keyvalue `2.7.18-nes.patch.1`、commons、context/tx/oxm/aop/context-support `5.3.39-nes.patch.1`、parent `2.7.18`）；缺失时显式失败不回退官方坐标 |
| `mvnw` 默认 Java 17，产物须兼容 Java 8 | 阶段 0 强制 `sdk use java 8.0.482-kona` 并 `./mvnw -v` 核验 |
| `spring-tx` / `spring-oxm` 等改 fork 坐标后版本失去父 POM 托管 | 显式声明 `5.3.39-nes.patch.1-SNAPSHOT`；构建后 `dependency:tree` 核验官方 Spring 坐标清零 |
| 排序继承判定若有误（keyvalue fork 未真正修复排序链路） | redis 侧补集成回归用例实证注入被阻断，而非仅靠传递依赖假设 |
| 依赖树可能同时带入官方与 fork 双份 Spring 制品 | `dependency:tree` 核验；参照 keyvalue 阶段 2.8 的经验排查传递官方坐标 |
| 反序列化缓解判定被 SCA 质疑 | 文档给出前提条件与安全使用指引，不声称「已修复」 |

## Migration Plan

1. **前置**（阶段 0）：确认分支干净、Java 8 就绪、fork 制品可解析。
2. **扫描定性**（cve-assessment）：dependency-check + 人工核实，产出优先级矩阵，定案本体 / 依赖应对。
3. **本体应对**（cve-remediation，TDD）：按定案结果，对实修项红→绿；对继承项补回归；对免疫 / 缓解项固化证据。
4. **GAV + 私服**（gav-renaming / nexus-config）：改坐标、配私服、核验依赖树与发布 POM。
5. **文档**（cve-documentation / build-documentation）：漏洞报告、CVE 文档、交付文档、Makefile。
6. **收尾**：`openspec validate --strict`、全量构建测试、归档。

**回滚策略**：所有改动在 `2.7.x-bjca-patch` 分支进行，破坏性 / 大范围变更前提示确认 Git 状态与备份；坐标改动失败时保留原 `pom.xml` git 版本可即时还原。

## Open Questions

1. `cve-assessment` 扫描后，`jedis` / `lettuce` / `commons-pool2` / `jackson` 是否存在需升级的高危项？升级是否受 Java 8 与 API 兼容约束？→ 扫描后定案。
2. `spring-tx` / `spring-oxm` / `spring-aop` / `spring-context-support` 改 fork 坐标后，版本是否需全部显式声明、是否引入 BOM 统一托管？→ 依赖树核验后定。
3. 是否存在 redis 本体（非依赖、非上述三点）的其他真实攻击面？→ 以扫描 + 3.5 差异复核为准，不预设。
