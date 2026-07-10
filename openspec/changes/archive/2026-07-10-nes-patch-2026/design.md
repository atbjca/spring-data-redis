# Design — nes-patch-2026（spring-data-redis-3.5 NES fork）

> 本文档记录 spring-data-redis-3.5 NES fork 改造的技术设计与关键决策。
> 遵循 TDD：确需实修的本体点先写触发用例，再改业务代码；继承 / 免疫 / 缓解项以证据链论证。
> **不预设结论**：本体应对结论以 `cve-assessment` 阶段 dependency-check 扫描 + 官方通告核实为准。

## Context

| 项 | 值 |
|----|-----|
| 基线版本 | 上游 `3.5.14-SNAPSHOT`；改造后锚定已发布正式版 `3.5.13` 为基线与 parent 版本 |
| 目标版本 | `3.5.13-nes.patch.1-SNAPSHOT`（与 data 线兄弟 fork keyvalue / commons 对齐） |
| 构建工具 | Maven（`mvnw`，本项目自带 wrapper；Maven 3.9.16） |
| 私服 | 内网 Nexus（release / snapshot / 聚合 maven-public，`http://192.168.131.36:8088`） |
| Git 分支 | `3.5.x-bjca-patch` |
| Java | **3.5 线基线 Java 17**（Spring 6.2）。当前环境已为 `17.0.17-amzn`（Corretto），`./mvnw -v` 已核验；无需切换（与 2.7 的 Java 8/kona 约束不同） |
| 源码规模 | 554 main / 323 test Java 文件 |

**核心约束**：`spring-data-redis` 3.5.x 属官方**仍在维护**的版本线（非 EOL）。本 fork 承担 NES 角色，但本体安全修复大概率已由官方基线携带。

**与 2.7 fork 的本质区别（已实证）**：

| 维度 | 2.7（EOL） | 3.5（本项目，官方维护） |
|------|-----------|------------------------|
| 本体 SpEL 排序注入 CVE-2026-41719 | 官方永不修，靠继承 keyvalue fork | 官方 3.5.12 已修，基线 `3.5.13` 天然携带 → ✅已修复 |
| Java 工具链 | Java 8 / `8.0.482-kona` | Java 17 / Corretto `17.0.17` |
| framework fork 版本 | `5.3.39-nes.patch.1` | `6.2.19-nes.patch.1` |
| 攻击面重心 | 本体继承 + 依赖 + GAV + 文档 | 依赖精判 + GAV + 私服 + 文档（本体近零实修） |

**已完成的前置侦察（explore 阶段实证，非臆测）**：

### dependency-check 实扫结果（12.1.3 + 本地 NVD 595MB，离线，47 生产 jar）

| 依赖 | 原始命中 | 甄别结论（已核实） | 结论 |
|------|:---:|------|:---:|
| `commons-beanutils:1.9.4` | CVE-2025-48734（8.8 HIGH） | 真实命中，`~/.m2` 已有修复版 1.11.0 | 🔧修复中（升 1.11.0） |
| `netty:4.1.121.Final` | 36 CVE | **用户裁决升级 4.1.135**（lettuce 6.6.0 基线 4.1.118，同 minor 线兼容）。升级后重扫 36→1，剩 CVE-2026-42582 宿主为 `codec-http3.QpackDecoder`（模块不在树）→ 误报 | ✅升级 + 剩余 ❌不适用 |
| `kotlin-stdlib:1.9.25` | CVE-2020-29582（5.3） | 该 CVE 仅影响 kotlin < 1.4.21 → 按名误报 | ❌不适用 |
| `org.json:json:20250107` / `jackson-datatype-jsr310:2.19.4` | — | **私服（192.168.131.36:8088，HTTP 200）补 jar 后重扫** | ⬜零命中 |

> netty 升级实证：4.1.121→4.1.135 后 dependency-check 命中 **36 → 1**，唯一剩项 CVE-2026-42582 宿主 `io.netty.handler.codec.http3.QpackDecoder` 属 `netty-codec-http3` 模块，本项目生产树不含（仅 buffer/codec/common/handler/resolver/transport/transport-native-unix-common）→ 通配 CPE `netty:netty:*` 误报。

> 生产树实含的 netty 子模块：`buffer / codec / common / handler / resolver / transport / transport-native-unix-common`（**7 个**，无 `codec-http` / `codec-http2` / `codec-haproxy` / `codec-memcache`）。
> 未扫到的生产 jar（`~/.m2` 仅元数据）：`org.json:json:20250107`、`jackson-datatype-jsr310:2.19.4`。

### 本体三点差异复核（源码级证据）

| 本体点 | 源码事实 | 结论 | 证据 |
|--------|---------|:---:|------|
| `RedisQueryEngine` | 排序入口仍为 `new SpelSortAccessor(new SpelExpressionParser())`（`core/RedisQueryEngine.java:68`）；本体无自研比较器，修复在 keyvalue 层 | ✅已修复 | **字节码实证**：官方基线 keyvalue 3.5.13 jar 内 `SpelPropertyComparator` 已用 `SimpleEvaluationContext.forReadOnlyDataBinding()`（禁构造器/方法/T() 引用），keyvalue 3.5 fork 源码亦同 → CVE-2026-41719 官方基线天然修复 |
| `core/convert/SpelIndexResolver` | `SpelIndexResolver.java:100` 用 `StandardEvaluationContext`，但表达式来自 `SpelIndexDefinition(keyspace, expression, indexName)` 开发期索引配置，rootObject 仅为被读取实体数据 | ⬜免疫 | 表达式源为可信开发期配置（`@Indexed`/编程式），非外部输入；官方 3.5 未改该上下文 |
| `serializer/JdkSerializationRedisSerializer` | **是 RedisTemplate 默认序列化器**（`RedisTemplate.java:137-139`，未显式配置时 new 它）；反序列化走 spring-core `DeserializingConverter`(`DefaultDeserializer`)，**无类型白名单** | ⚠️已缓解 | **修正 2.7 表述**：非「非默认序列化器」而是默认；无独立 CVE 编号，但反序列化风险真实存在，前提为数据源不可信。缓解：文档强制「优先 `GenericJackson2`/白名单、仅可信数据源」，`DeserializingConverter` 自身修复归 framework fork |

## Goals / Non-Goals

**Goals：**

- 完成一次系统的依赖攻击面盘点（dependency-check + 人工核实），对每条命中项给出 6 态归一化判定。
- 对经核实确有真实攻击面的本体代码，按 TDD backport 官方修复或实施缓解；对继承 / 免疫项给出证据链。
- 完成 GAV 去特征化，使 SCA 工具不再按官方坐标误报，且不破坏下游 `import` / JPMS `requires`。
- 配置内网 Nexus 私服，隔离外网依赖下载与制品发布。
- 交付完整文档体系：漏洞报告、每 CVE 独立文档、用户手册、快速入门、GAV 映射、需求清单、Makefile。

**Non-Goals：**

- 不对第三方依赖（`jedis` / `lettuce` / `netty` / `jackson` / `commons-beanutils` / `commons-pool2`）做 fork 去特征化，仅评估其版本是否需升级。
- 不 fork `spring-data-build`（parent），采用方案 A 锚定正式版 `3.5.13`。
- 不重复登记 framework / commons / keyvalue 已在各自 fork 或官方基线修复的 CVE（仅登记本项目本体与直接依赖攻击面）。
- 不改动 Java 包名 `org.springframework.data.redis.*` 与模块名 `spring.data.redis`。
- 不引入项目未使用的第三方库或设计模式。

## Decisions

### 决策 1：构建工具 — Maven + Java 17

`spring-data-redis` 3.5 自带 `mvnw`，与 data 线兄弟 fork 一致。**不引入 gradle**（gradle 要求针对 framework / kafka 那类 gradle 项目）。3.5 线基线为 Java 17（Spring 6.2），当前环境已为 Corretto `17.0.17`，无需 sdkman 切换；构建统一用 `~/.m2/settings.xml`（内网 Nexus 镜像 + `nexusReleaseUrl` / `nexusSnapshotUrl` profile 属性）。

**替代方案**：迁移到 gradle —— 否决，无收益且扩大改动面、违背「不擅自引入」原则。

### 决策 2：GAV 去特征化命名（沿用 data 线规范）

| 坐标 | 原值 | 新值 |
|------|------|------|
| groupId | `org.springframework.data` | `cn.bjca.footstone.bpring.data` |
| artifactId | `spring-data-redis` | `bjca-footstone-bpring-data-redis` |
| version | `3.5.14-SNAPSHOT` | `3.5.13-nes.patch.1-SNAPSHOT` |
| java-module-name | `spring.data.redis` | **保持不变** |

依赖坐标联动（Spring 家族换 fork，第三方保持上游）：

| 依赖 | 原坐标 | 新坐标 |
|------|--------|--------|
| spring-data-keyvalue | `org.springframework.data:spring-data-keyvalue` | `cn.bjca.footstone.bpring.data:bjca-footstone-bpring-data-keyvalue:3.5.13-nes.patch.1-SNAPSHOT` |
| spring-tx | `org.springframework:spring-tx` | `cn.bjca.footstone.bpring:bjca-footstone-bpring-tx:6.2.19-nes.patch.1-SNAPSHOT` |
| spring-oxm | `org.springframework:spring-oxm` | `cn.bjca.footstone.bpring:bjca-footstone-bpring-oxm:6.2.19-nes.patch.1-SNAPSHOT` |
| spring-aop | `org.springframework:spring-aop` | `cn.bjca.footstone.bpring:bjca-footstone-bpring-aop:6.2.19-nes.patch.1-SNAPSHOT` |
| spring-context-support | `org.springframework:spring-context-support` | `cn.bjca.footstone.bpring:bjca-footstone-bpring-context-support:6.2.19-nes.patch.1-SNAPSHOT` |
| jedis / lettuce / netty / jackson-* / commons-beanutils / commons-pool2 / reactor / kotlin-* / micrometer | 上游 | **保持上游**（第三方，仅评估版本） |

> 注：原 `pom.xml` 中 `spring-tx` / `spring-oxm` / `spring-aop` / `spring-context-support` 未显式声明版本（由父 POM 传递管理）。改 fork 坐标后版本不再由官方父 POM 覆盖，须显式指定 `6.2.19-nes.patch.1-SNAPSHOT`（可用属性 `${bpring.framework}` 统一管理），具体在实现阶段核验依赖树后定。keyvalue / commons fork 版本由 `${springdata.keyvalue}` / `${springdata.commons}` 属性管理，改为 `3.5.13-nes.patch.1-SNAPSHOT`。

### 决策 3：Parent 处理 — 方案 A（保留原坐标，版本锁正式版 3.5.13）

```
✅ 方案 A：保留 org.springframework.data.build:spring-data-parent，版本 3.5.13
   方案 B：同步 fork spring-data-build ──（未采用）工作量翻倍
   方案 C：扁平化去 parent            ──（未采用）丢失大量 plugin 管理
```

```xml
<parent>
  <groupId>org.springframework.data.build</groupId>
  <artifactId>spring-data-parent</artifactId>
  <version>3.5.13</version>   <!-- 原为 3.5.14-SNAPSHOT，改为已发布正式版 -->
  <relativePath/>
</parent>
```

理由：parent 只在构建期解析、不进发布制品 GAV 特征（SCA 扫的是制品自身坐标，已去特征化）；引用已发布 `3.5.13` 正式版彻底消除 SNAPSHOT 父 POM 私服解析不到的风险；`~/.m2` 已确认可解析（`spring-data-parent-3.5.13.pom` 存在）。explore 阶段已实证：官方 `3.5.14-SNAPSHOT` parent 离线不可解析（仅存于外网 `repo.spring.io`，被内网 `mirrorOf=*` 阻断），锚定 `3.5.13` 正式版后依赖树可离线全解析。

### 决策 4：本体 CVE 应对 — 以「官方已修 + 免疫 + 缓解」为主线，实修待定案

**不预设 redis 有本体实修 CVE**。基于源码级前置侦察 + 3.5 官方在维护的事实，初判如下（正式结论待 `cve-assessment`）：

- **CVE-2026-41719（SpEL 排序注入）→ ✅已修复**：与 2.7 fork「靠继承」不同，3.5 官方已在 spring-data 3.5.12 修复该漏洞，本项目基线 `3.5.13` 天然携带；且依赖的 keyvalue 3.5 fork（`3.5.13-nes.patch.1`）亦含修复。`RedisQueryEngine` 排序入口 `core/RedisQueryEngine.java:68` 仍为 `new SpelSortAccessor(new SpelExpressionParser())`，修复落点在 keyvalue 的 `SpelPropertyComparator`。**redis 侧仅补一条集成回归用例**实证注入被阻断，不改 redis 源码。
- **SpelIndexResolver（SpEL 二级索引）→ ⬜免疫**：表达式来自 `@Indexed(expression=...)` 注解，属开发期可信配置而非外部输入；官方 3.5 未改。判免疫，文档写清「输入源可信」的前提。
- **JdkSerializationRedisSerializer（JDK 反序列化）→ ⚠️已缓解**：反序列化无类型白名单，且经源码复核**确为 RedisTemplate 默认序列化器**（`RedisTemplate.java:137-139`，用户未显式配置时启用；此处修正兄弟 2.7 design「非默认」的表述）；无针对本组件的独立 CVE 编号，但反序列化风险在「数据源不可信」前提下真实存在。判 `⚠️已缓解`（不改代码），在文档给出「使用建议：优先 `GenericJackson2` / 白名单序列化器、仅可信数据源」的安全指引。spring-core `DeserializingConverter` 自身安全修复归 framework fork。

**替代方案**：预先假定 redis 需实修某 CVE —— 否决，违背「不预设、避免知识幻觉」原则。若 `cve-assessment` 扫出确需实修的本体或依赖项，届时以 TDD 补充 `cve-remediation` 任务并回填本设计。

### 决策 5：CVE 排查方式 — dependency-check 扫描 + 人工核实并行，按 netty 子模块可达性精判

redis 依赖攻击面比 keyvalue 厚，采用 `~/dev/dependency-check12.1.3`（12.1.3，本地 NVD 595MB）做离线 SCA 扫描，命中项再以官方公告 / NVD 逐条人工核实适用性。重点区分作用域与宿主模块可达性：

| 依赖 | scope / optional | 生产运行时攻击面 |
|------|:---:|:---:|
| jedis 6.0.0 / lettuce 6.6.0 | optional | 仅当用户显式启用对应驱动 |
| jackson-databind / jackson-core / jsr310 2.19.4 | optional | 仅当用户启用 Jackson 序列化 |
| commons-beanutils 1.9.4 | optional | 仅当用户启用相关映射；**CVE-2025-48734 真实命中** |
| commons-pool2 2.11.1 | optional | 连接池，常用 |
| netty 4.1.121（经 lettuce 传递） | compile（部分子模块） | **仅 7 个子模块进树，无 http/http2 codec** |
| kotlin-* / kotlinx-* | optional | 仅 Kotlin 扩展 |
| xstream 1.4.21 | **test** | 不进生产制品 |

**netty 精判方法**：dependency-check 按产品名+版本粗匹配，把全部 netty CVE 算到 `netty-transport` 头上。须逐条查 CVE 的宿主 artifact——落在 `netty-codec-http` / `http2` 的（走私、HTTP DoS 类）因模块缺席判 ⬜免疫 / ❌不适用；落在 `codec` / `handler` / `common` / `transport` 的再叠加 Redis(RESP) 场景可达性判断。应对候选：netty 升级到 boot-3.5 采用的版本（如 4.1.135）。**「按坐标粗报 vs 按模块可达性精判」的差异是文档核心价值。**

### 决策 6：私服配置（沿用 data 线）

`pom.xml` 增加 `<distributionManagement>`，URL 由 `${nexusReleaseUrl}` / `${nexusSnapshotUrl}` 提供（`~/.m2/settings.xml` profile）；server 凭证 id = `releases` / `snapshots`。

## Risks / Trade-offs

| 风险 | 缓解 |
|------|------|
| 构建依赖顺序：redis 依赖 keyvalue fork 及传递的 commons / framework fork | 已确认 `~/.m2` 全部可解析（keyvalue / commons `3.5.13-nes.patch.1`、framework `6.2.19-nes.patch.1`、parent `3.5.13`）；缺失时显式失败不回退官方坐标 |
| `spring-tx` / `spring-oxm` 等改 fork 坐标后版本失去父 POM 托管 | 显式声明 `6.2.19-nes.patch.1-SNAPSHOT`（属性统一管理）；构建后 `dependency:tree` 核验官方 Spring 坐标清零 |
| SpEL 排序修复判定若有误（官方基线未真正修复） | redis 侧补集成回归用例实证注入被阻断，而非仅靠「官方已修」假设 |
| 依赖树可能同时带入官方与 fork 双份 Spring 制品 | `dependency:tree` 核验；参照兄弟 fork 经验排查传递官方坐标 |
| netty SCA 36 条误报被 SCA 工具或审计方质疑 | 文档逐条给出宿主 artifact + 模块可达性 + 作用域，不按坐标粗判 |
| 反序列化缓解判定被 SCA 质疑 | 文档给出前提条件与安全使用指引，不声称「已修复」 |
| 两个生产 jar（json / jsr310）`~/.m2` 无 jar 未扫 | 正式阶段从内网私服补 jar 后补扫，或按版本人工核实 NVD |

## Migration Plan

1. **前置**（阶段 0）：确认分支干净、Java 17 就绪、fork 制品可解析。
2. **扫描定性**（cve-assessment）：dependency-check + 人工核实，产出优先级矩阵，定案本体 / 依赖应对。
3. **本体应对**（cve-remediation，TDD）：按定案结果，对实修项红→绿；对已修复项补回归；对免疫 / 缓解项固化证据。
4. **GAV + 私服**（gav-renaming / nexus-config）：改坐标、配私服、核验依赖树与发布 POM。
5. **文档**（cve-documentation / build-documentation）：漏洞报告、CVE 文档、交付文档、Makefile。
6. **收尾**：`openspec validate --strict`、全量构建测试、归档。

**回滚策略**：所有改动在 `3.5.x-bjca-patch` 分支进行，破坏性 / 大范围变更前提示确认 Git 状态与备份；坐标改动失败时保留原 `pom.xml` git 版本可即时还原。

## Open Questions

1. `cve-assessment` 正式核实后，netty 36 条中真正宿主模块进树且 RESP 可达的有几条？是否需升级 netty，升级是否受 lettuce / Java 17 兼容约束？→ 逐条核实后定案。
2. `commons-beanutils` 是否升级到 1.11.0（`~/.m2` 已有）？升级对 `BeanUtilsHashMapper` 往返映射语义是否有影响（`describe()` 默认不再输出 `class`）？→ 影响分析 + 回归后定。
3. `spring-tx` / `spring-oxm` / `spring-aop` / `spring-context-support` 改 fork 坐标后，版本是否需全部显式声明、是否引入 BOM 统一托管？→ 依赖树核验后定。
4. 两个未扫 jar（`org.json:json:20250107` / `jackson-datatype-jsr310:2.19.4`）补扫后是否有新命中？→ 私服补 jar 后定。
5. 是否存在 redis 本体（非依赖、非上述三点）的其他真实攻击面？→ 以扫描 + 3.5 官方源码差异复核为准，不预设。
