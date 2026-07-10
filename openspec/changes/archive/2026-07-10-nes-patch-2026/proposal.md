## Why

`spring-data-redis` 2.7.x 已随 Spring Data 2021.2.x 版本线进入开源生命周期终点（EOL），官方不再为该版本线发布安全补丁。BJCA 维护分支 `2.7.x-bjca-patch` 需要建立标准的 **NES（Never-Ending Support）安全维护流程**，与 `spring-framework-5.3`、`spring-kafka-2.9`、`spring-boot-2.7`、`spring-data-commons-2.7`、`spring-data-keyvalue-2.7` 已完成或进行中的 NES fork 对齐，解决四个问题：

1. **CVE 排查与应对**：本项目运行时依赖比 `spring-data-keyvalue` 厚得多（`jedis` / `lettuce` / `netty` / `jackson-databind` / `commons-beanutils` 等），需完成一次系统的攻击面盘点，逐条给出适用性判定与应对（实修 / 继承 / 免疫 / 缓解）。
2. **私服隔离**：统一依赖下载与构件发布渠道，通过内网 Nexus 私服隔离外网。
3. **GAV 去特征化**：重命名 Maven 坐标，规避 SCA 工具按官方 GAV 特征误报 CVE。
4. **文档化**：建立完整的漏洞报告体系与交付文档。

**与 keyvalue fork 的定位差异（初判，待 `cve-assessment` 定案）**：`spring-data-keyvalue` 是 SpEL 排序注入（CVE-2026-41719）的**漏洞宿主本体**，必须自身实修；而 `spring-data-redis` 经初步源码侦察，其排序链路 `RedisQueryEngine → SpelSortAccessor` 复用 keyvalue 组件，修复**继承**自 keyvalue fork（已部署），本体更偏向「依赖继承 + 免疫 / 缓解」路线。**本提案不预设结论，正式定性以 `cve-assessment` 阶段的 dependency-check 扫描 + 官方通告核实为准，避免知识幻觉。**

## What Changes

- **CVE 全量排查（`cve-assessment`）**：用 `~/dev/dependency-check` 对全依赖树做 SCA 扫描，结合官方通告 / NVD 人工核实，输出优先级矩阵。重点覆盖真实运行时与可选依赖：`jedis:3.8.0`、`lettuce-core:6.1.10.RELEASE`、`netty:4.1.79.Final`、`jackson-databind`、`commons-beanutils:1.9.4`、`commons-pool2:2.11.1`。
- **本体 CVE 应对（`cve-remediation`，TDD）**：对经核实确有真实攻击面的本体代码 backport 官方修复或实施缓解；对继承 / 免疫项给出证据链。初判候选点（**均待定案，不预设**）：
  - `RedisQueryEngine → SpelSortAccessor`（源自 keyvalue）：CVE-2026-41719 排序注入，修复继承自 keyvalue fork，redis 侧补回归验证。
  - `SpelIndexResolver`：SpEL 二级索引求值，2.7 与本地 3.5 参照逐行一致、官方从未改（表达式来自 `@Indexed(expression=...)` 开发期可信配置）→ 初判 ⬜免疫。
  - `JdkSerializationRedisSerializer`：JDK 原生反序列化，需显式配置 + 可信数据源 → 初判 ⚠️已缓解 / ❌不适用，文档写清前提。
- **GAV 去特征化（`gav-renaming`）**：
  - GroupId: `org.springframework.data` → `cn.bjca.footstone.bpring.data`
  - ArtifactId: `spring-data-redis` → `bjca-footstone-bpring-data-redis`
  - Version: `2.7.19-SNAPSHOT` → `2.7.18-nes.patch.1-SNAPSHOT`
  - 依赖坐标联动：`spring-data-keyvalue` / `spring-tx` / `spring-oxm` / `spring-aop` / `spring-context-support` 五条替换为 NES fork 坐标。
  - 第三方依赖（`jedis` / `lettuce` / `netty` / `jackson` / `commons-beanutils` / `commons-pool2` 等）保持上游坐标不 fork。
  - Parent `spring-data-parent` 保留原坐标、锚定上游正式版 `2.7.18`（方案 A，本地 `~/.m2` 已可解析）。
- **私服配置（`nexus-config`）**：`pom.xml` 增加 `<distributionManagement>`，`settings.xml` 对齐内网 Nexus。
- **CVE 文档体系（`cve-documentation`，参考 `spring-boot-2.7/doc/`）**：
  - `doc/VULNERABILITY_REPORT.md`：漏洞状态总览，6 态归一化（✅已修复 / ⬜免疫 / ❌不适用 / 🔧修复中 / ⚠️已缓解 / ⏸️暂缓）。
  - `doc/CVE/CVE-xxxx.md`：每个 CVE 一个独立文档。
- **交付文档与构建（`build-documentation`）**：`doc/USER_MANUAL.md`、`doc/QUICK_START.md`、`doc/GAV_MAPPING.md`、`doc/REQUIREMENTS.md`、`Makefile`（build / test / install / deploy / security），基于 Maven + Java 8（`8.0.482-kona`）。

## Capabilities

### New Capabilities

- `cve-assessment`：SCA 扫描 + CVE 适用性分析 + 优先级矩阵（redis 侧依赖攻击面更重）。
- `cve-remediation`：本体 CVE 的 backport 修复与缓解（TDD 驱动），含继承 / 免疫项的证据链。
- `cve-documentation`：漏洞报告与 CVE 独立文档体系（6 态归一化）。
- `gav-renaming`：GAV 去特征化重命名逻辑与依赖坐标联动规则。
- `nexus-config`：Nexus 私服配置与发布管理。
- `build-documentation`：构建、发布与交付文档。

### Modified Capabilities

- （无——本项目此前无 openspec 受管能力）

## Impact

- **源码（本体应对，范围待 `cve-assessment` 定案）**：`src/main/java/org/springframework/data/redis/core/RedisQueryEngine.java`、`core/convert/SpelIndexResolver.java`、`serializer/JdkSerializationRedisSerializer.java` 及其单元测试。
- **测试（TDD 先行）**：对确定实修的本体点新增注入 / 缓解触发用例；核心业务逻辑测试覆盖度须 ≥ 60%（纯配置、简单数据模型豁免）。
- **构建配置**：`pom.xml`（groupId / artifactId / version / parent / dependencies / distributionManagement / java-module-name）、`settings.xml`。
- **新增文件**：`Makefile`、`doc/VULNERABILITY_REPORT.md`、`doc/CVE/*.md`、`doc/USER_MANUAL.md`、`doc/QUICK_START.md`、`doc/GAV_MAPPING.md`、`doc/REQUIREMENTS.md`。
- **下游影响**：依赖方需更新 GAV 坐标（Java `import` 与 JPMS `requires` 无需改动，包名 `org.springframework.data.redis.*` 与模块名 `spring.data.redis` 保持不变）。
- **风险点**：
  - **构建依赖顺序**：本项目 compile 依赖 `bjca-footstone-bpring-data-keyvalue`，并经 keyvalue 传递依赖 commons / framework fork。已确认 `~/.m2` 全部可解析（keyvalue `2.7.18-nes.patch.1`、commons、context/tx/oxm/aop/context-support `5.3.39-nes.patch.1`、parent 正式版 `2.7.18`）。
  - **工具链**：`mvnw` 默认走 Java 17，产物必须兼容 Java 8，构建前须切至 `8.0.482-kona`。
  - **本体修复语义**：任何 SpEL / 序列化行为改动须确保不破坏正常功能（现有测试全绿 + 新增边界与注入用例）。
  - **可选依赖判定**：`jedis` / `lettuce` / `jackson` / `commons-beanutils` 均为 `optional`，`netty` / `xstream` 为 `test` scope，须区分「生产运行时攻击面」与「构建 / 测试期攻击面」，避免误判高危。
