## Why

`spring-data-redis` 3.5.x 属 Spring Data 2025.0.x 版本线，官方仍在维护（与 2.7.x EOL 处境不同）。BJCA 维护分支 `3.5.x-bjca-patch` 需要建立与 `spring-framework-6.2`、`spring-data-commons-3.5`、`spring-data-keyvalue-3.5`、`spring-boot-3.5` 等已完成 / 进行中的 NES（Never-Ending Support）fork 对齐的标准安全维护流程，解决四个问题：

1. **CVE 排查与应对**：本项目运行时依赖较厚（`jedis` / `lettuce` / `netty` / `jackson-databind` / `commons-beanutils` 等），需完成一次系统的攻击面盘点，逐条给出适用性判定与应对（实修 / 继承 / 免疫 / 缓解）。
2. **私服隔离**：统一依赖下载与构件发布渠道，通过内网 Nexus 私服隔离外网。
3. **GAV 去特征化**：重命名 Maven 坐标，规避 SCA 工具按官方 GAV 特征误报 CVE。
4. **文档化**：建立完整的漏洞报告体系与交付文档。

**与 2.7 fork 的定位差异（关键，已实证）**：2.7.x 已 EOL，SpEL 排序注入（CVE-2026-41719）等本体漏洞官方永不修复，2.7 fork 需靠继承 keyvalue fork；而 **3.5.x 官方仍在维护，CVE-2026-41719 已由官方在 spring-data 3.5.12 修复，本项目基线 `3.5.13` 天然携带修复**。经 explore 阶段 dependency-check 实扫（47 生产 jar / 本地 NVD 库），3.5 本体几乎零实修，攻击面收敛到少数第三方依赖。**本提案不预设结论，正式定性以 `cve-assessment` 阶段的 dependency-check 扫描 + 官方通告核实为准，避免知识幻觉与刻舟求剑。**

## What Changes

- **CVE 全量排查（`cve-assessment`）**：用 `~/dev/dependency-check12.1.3`（12.1.3，本地 595MB NVD 库）对全依赖树做离线 SCA 扫描，结合官方通告 / NVD 人工核实，输出优先级矩阵。explore 阶段初扫命中（**待正式核实**）：
  - `commons-beanutils:1.9.4` → CVE-2025-48734（**8.8 HIGH**），真实命中，`~/.m2` 已有修复版 1.11.0（兄弟 2.7 fork 已裁决升级）→ 初判 🔧修复中候选。
  - `netty:4.1.121.Final` → 原始命中 36 条，但生产树**不含 `netty-codec-http` / `netty-codec-http2` 模块**，大量 HTTP/HTTP2/请求走私类 CVE 宿主模块缺席 → 初判绝大多数 ⬜免疫 / ❌不适用；仅宿主落在 `codec` / `handler` / `common` / `transport` 且 Redis(RESP) 场景可达的少数条目需逐条核实。
  - `kotlin-stdlib:1.9.25` → CVE-2020-29582，该 CVE 仅影响 kotlin < 1.4.21 → 初判 ❌不适用（按名误报）。
  - 补扫：`org.json:json:20250107`、`jackson-datatype-jsr310:2.19.4`（`~/.m2` 仅元数据无 jar），正式阶段从私服补 jar 后补扫或人工核实。
- **本体 CVE 应对（`cve-remediation`，TDD）**：对经核实确有真实攻击面的本体代码 backport 官方修复或缓解；对继承 / 免疫项给出证据链。初判候选点（**均待定案，不预设**）：
  - `RedisQueryEngine → SpelSortAccessor`（源自 keyvalue）：CVE-2026-41719 排序注入，官方 3.5.12 已修 + keyvalue 3.5 fork 亦含修复，本项目基线 3.5.13 天然携带 → 初判 ✅已修复（本体零改动，补回归验证）。
  - `SpelIndexResolver`：SpEL 二级索引求值，表达式来自 `@Indexed(expression=...)` 开发期可信配置，官方 3.5 未改 → 初判 ⬜免疫。
  - `JdkSerializationRedisSerializer`：JDK 原生反序列化，需显式配置 + 可信数据源 → 初判 ⚠️已缓解 / ❌不适用，文档写清前提。
- **GAV 去特征化（`gav-renaming`）**：
  - GroupId: `org.springframework.data` → `cn.bjca.footstone.bpring.data`
  - ArtifactId: `spring-data-redis` → `bjca-footstone-bpring-data-redis`
  - Version: `3.5.14-SNAPSHOT` → `3.5.13-nes.patch.1-SNAPSHOT`（锚定上游正式版 `3.5.13`，与 data 线兄弟 fork 对齐）
  - 依赖坐标联动：`spring-data-keyvalue` / `spring-tx` / `spring-oxm` / `spring-aop` / `spring-context-support` 五条替换为 NES fork 坐标（keyvalue/commons `3.5.13-nes.patch.1`，framework `6.2.19-nes.patch.1`）。
  - 第三方依赖（`jedis` / `lettuce` / `netty` / `jackson` / `commons-beanutils` / `commons-pool2` 等）保持上游坐标不 fork。
  - Parent `spring-data-parent` 保留原坐标、锚定上游正式版 `3.5.13`（方案 A，本地 `~/.m2` 已可解析）。
- **私服配置（`nexus-config`）**：`pom.xml` 增加 `<distributionManagement>`，`settings.xml` 对齐内网 Nexus。
- **CVE 文档体系（`cve-documentation`，参考 `spring-boot-2.7/doc/`）**：
  - `doc/VULNERABILITY_REPORT.md`：漏洞状态总览，6 态归一化（✅已修复 / ⬜免疫 / ❌不适用 / 🔧修复中 / ⚠️已缓解 / ⏸️暂缓）。
  - `doc/CVE/CVE-xxxx.md`：每个 CVE 一个独立文档。
- **交付文档与构建（`build-documentation`）**：`doc/USER_MANUAL.md`、`doc/QUICK_START.md`、`doc/GAV_MAPPING.md`、`doc/REQUIREMENTS.md`、`Makefile`（build / test / install / deploy / security），基于 Maven + Java 17。

## Capabilities

### New Capabilities

- `cve-assessment`：SCA 扫描 + CVE 适用性分析 + 优先级矩阵（区分本体 / 依赖、按 netty 子模块可达性精判）。
- `cve-remediation`：本体 CVE 的 backport 修复与缓解（TDD 驱动），含继承 / 免疫项的证据链。
- `cve-documentation`：漏洞报告与 CVE 独立文档体系（6 态归一化）。
- `gav-renaming`：GAV 去特征化重命名逻辑与依赖坐标联动规则。
- `nexus-config`：Nexus 私服配置与发布管理。
- `build-documentation`：构建、发布与交付文档。

### Modified Capabilities

- （无——本项目此前无 openspec 受管能力）

## Impact

- **源码（本体应对，范围待 `cve-assessment` 定案）**：`src/main/java/org/springframework/data/redis/core/RedisQueryEngine.java`、`core/convert/SpelIndexResolver.java`、`serializer/JdkSerializationRedisSerializer.java` 及其单元测试（本体源码规模 554 main / 323 test）。
- **测试（TDD 先行）**：对确定实修的本体点新增触发用例；核心业务逻辑测试覆盖度须 ≥ 60%（纯配置、简单数据模型豁免）。
- **构建配置**：`pom.xml`（groupId / artifactId / version / parent / dependencies / distributionManagement / java-module-name）、`settings.xml`。
- **新增文件**：`Makefile`、`doc/VULNERABILITY_REPORT.md`、`doc/CVE/*.md`、`doc/USER_MANUAL.md`、`doc/QUICK_START.md`、`doc/GAV_MAPPING.md`、`doc/REQUIREMENTS.md`。
- **下游影响**：依赖方需更新 GAV 坐标（Java `import` 与 JPMS `requires` 无需改动，包名 `org.springframework.data.redis.*` 与模块名 `spring.data.redis` 保持不变）。
- **风险点**：
  - **构建依赖顺序**：本项目 compile 依赖 `bjca-footstone-bpring-data-keyvalue`，并经 keyvalue 传递依赖 commons / framework fork。已确认 `~/.m2` 全部可解析（keyvalue / commons `3.5.13-nes.patch.1`、framework `6.2.19-nes.patch.1`、parent 正式版 `3.5.13`）。
  - **工具链**：3.5 线基线为 Java 17（Spring 6.2），当前环境已为 `17.0.17-amzn`（Corretto），符合要求；产物 target 以官方 parent `3.5.13` 配置为准。
  - **本体修复语义**：任何 SpEL / 序列化行为改动须确保不破坏正常功能（现有测试全绿 + 新增边界与注入用例）。
  - **可选依赖判定**：`jedis` / `lettuce` / `jackson` / `commons-beanutils` 均为 `optional`，`netty` 传递为 compile（经 lettuce）但部分子模块 test，`xstream` 为 test scope，须区分「生产运行时攻击面」与「构建 / 测试期攻击面」，避免误判高危。
  - **SCA 误报**：netty 36 条初扫命中含大量宿主模块缺席的误报，须按子模块可达性逐条核实并在文档写清，避免按坐标粗报误导。
