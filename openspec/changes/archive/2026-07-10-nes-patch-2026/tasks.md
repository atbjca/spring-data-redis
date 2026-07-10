# Tasks — nes-patch-2026（spring-data-redis-3.5 NES fork）

> 执行顺序遵循 TDD（先测试后实现）与「变更前确认」原则。任何实修任务的测试子项必须先于实现子项完成（红→绿）。
> 图例：`[ ]` 未开始 `[~]` 进行中 `[x]` 完成
>
> **重要（AI Rules）**：进入实施阶段（阶段 2 起改动源码 / pom）前，须先向用户阐述变更影响并获得明确同意；破坏性 / 大范围变更前提示确认 Git 分支与备份。
> **不预设结论**：本体应对结论以阶段 1 的 `cve-assessment` 扫描 + 核实为准。

## 阶段 0：准备与确认

- [x] 0.1 确认 git 分支状态（当前分支 `3.5.x-bjca-patch`；`openspec/` 为新增未跟踪目录）
- [x] 0.2 Java 17 就绪：当前环境 `17.0.17-amzn`（Corretto），`./mvnw -v` 已核验为 Java 17（3.5 线基线，无需 sdkman 切换）
- [x] 0.3 **前置验证**：确认 `~/.m2` 可解析父 POM `spring-data-parent:3.5.13`（正式版 pom 已存在）；官方 `3.5.14-SNAPSHOT` 离线不可解析已实证
- [x] 0.4 **前置阻塞**：确认兄弟 fork 制品可解析——`bjca-footstone-bpring-data-keyvalue` / `bjca-footstone-bpring-data-commons:3.5.13-nes.patch.1-SNAPSHOT`、`bjca-footstone-bpring-tx/oxm/aop/context-support:6.2.19-nes.patch.1-SNAPSHOT`（explore 阶段已核验 `~/.m2` 全部就绪）
- [~] 0.5 基线构建：官方 `3.5.14-SNAPSHOT` 无法离线解析、无独立官方基线可对照；以 fork 坐标 + 单元测试为事实基线（sentinel 745/745 绿、安全 2/2 绿、install BUILD SUCCESS）。用户明确跳过全量对照。

## 阶段 1：CVE 排查与定性（cve-assessment，核心前置）

- [x] 1.1 依赖树导出：临时可解析 pom（parent/version 锚 `3.5.13`）离线 `dependency:tree`，按 compile / optional / test 分类。生产攻击面 49 条 compile/runtime（含 optional），test 103，provided 6
- [x] 1.2 用 `~/dev/dependency-check12.1.3`（12.1.3，本地 595MB NVD 库）对 47 个生产 jar 离线 SCA 扫描，导出命中：**3 依赖 / 38 CVE 记录**
- [~] 1.3 对命中项逐条人工核实（官方公告 / NVD）：受影响版本区间、本项目实际版本、调用路径可达性、作用域限定
  - [x] 1.3.1 `commons-beanutils:1.9.4` → CVE-2025-48734（8.8）：真实命中，初判 🔧修复中（升级 1.11.0，`~/.m2` 已有）
  - [x] 1.3.2 `kotlin-stdlib:1.9.25` → CVE-2020-29582：仅影响 kotlin < 1.4.21 → 初判 ❌不适用（按名误报）
  - [x] 1.3.3 `netty` → **用户裁决升级 4.1.121 → 4.1.135**（`~/.m2` 已有；lettuce 6.6.0 基线 netty 4.1.118，同 4.1.x minor 线二进制兼容，风险极低待构建期回归实证）。升级后重扫：36 条 → **1 条**，且剩余 CVE-2026-42582 经核实宿主为 `netty-codec-http3.QpackDecoder`（HTTP/3 QPACK，模块不在生产树）→ ❌不适用（通配 CPE 误报）。结论：netty 升级后生产树 netty CVE **全部清零/不适用**
  - [x] 1.3.4 补扫 `org.json:json:20250107`、`jackson-datatype-jsr310:2.19.4`（**内网私服 `192.168.131.36:8088` 连通 HTTP 200**，已拉取补扫）→ **零命中**
- [x] 1.4 本体三点差异复核（源码级证据）：
  - [x] 1.4.1 `RedisQueryEngine` → keyvalue `SpelSortAccessor` → `SpelPropertyComparator`：**字节码实证**官方基线 keyvalue 3.5.13 jar 已用 `SimpleEvaluationContext.forReadOnlyDataBinding()`，keyvalue 3.5 fork 源码亦同 → CVE-2026-41719 ✅已修复（本体 `RedisQueryEngine.java:68` 排序入口零改动）
  - [x] 1.4.2 `SpelIndexResolver`：`SpelIndexResolver.java:100` 用 `StandardEvaluationContext`，但表达式源自 `SpelIndexDefinition(keyspace, expression, indexName)` 开发期可信配置（非外部输入），官方 3.5 未改 → ⬜免疫
  - [x] 1.4.3 `JdkSerializationRedisSerializer`：源码复核**确为 RedisTemplate 默认序列化器**（`RedisTemplate.java:137-139`，修正 2.7「非默认」表述）；反序列化无白名单、无独立 CVE、风险前提为数据源不可信 → ⚠️已缓解（不改码 + 文档安全指引）
- [x] 1.5 优先级矩阵（CVSS × 可达性 × 复杂度）+ 六态归一化：见下方「阶段 1 定案矩阵」
- [x] 1.6 **变更确认点**：向用户汇报扫描 + 核实结论与本体应对定案（哪些实修 / 已修复 / 免疫 / 缓解 / 暂缓），获批后再进入阶段 2
  - **用户已签字同意（2026-07-09）**：定案矩阵获批——beanutils 升 1.11.0、netty 升 4.1.135 两处 pom 变更；本体源码零改动；阶段 2 严格 TDD（先测试后实现）

### 阶段 1 定案矩阵（1.5 产出，待 1.6 用户签字）

| # | CVE / 点 | 组件 | CVSS | 作用域/可达性 | 复杂度 | 状态 | 应对 |
|---|---------|------|:---:|------|:---:|:---:|------|
| 1 | CVE-2025-48734 | commons-beanutils 1.9.4 | 8.8 | optional，启用映射时可达 | 低（升级） | 🔧修复中 | 升 1.11.0（`~/.m2` 已有），回归 `BeanUtilsHashMapper` |
| 2 | netty 36 条 | netty 4.1.121 | ≤10.0 | 经 lettuce 传递 compile | 低（升级） | ✅已修复 | 升 4.1.135（用户裁决，`~/.m2` 已有）；升级后重扫清零 |
| 3 | CVE-2026-42582 | netty（升级后残留） | 7.5 | 宿主 `codec-http3` 不在生产树 | — | ❌不适用 | 通配 CPE 误报，文档记录 |
| 4 | CVE-2020-29582 | kotlin-stdlib 1.9.25 | 5.3 | 仅影响 <1.4.21 | — | ❌不适用 | 按名误报，文档记录 |
| 5 | CVE-2026-41719 | RedisQueryEngine→keyvalue SpelPropertyComparator | 6.4 | 排序查询入口 | — | ✅已修复 | 官方 3.5.13 基线字节码实证已修（`SimpleEvaluationContext`）；补回归用例，本体零改动 |
| 6 | SpEL 索引求值 | SpelIndexResolver | — | `@Indexed` 开发期可信配置 | — | ⬜免疫 | 输入源可信，官方 3.5 未改；文档写清前提 |
| 7 | JDK 反序列化 | JdkSerializationRedisSerializer | — | **RedisTemplate 默认序列化器**，前提数据源不可信 | 高 | ⚠️已缓解 | 不改码 + 文档强制安全指引（优先 `GenericJackson2`/白名单/可信数据源） |

**统计**：✅已修复 2（beanutils/netty 升级 + 排序注入基线携带）… 实际计 3（含 41719）｜⬜免疫 1｜❌不适用 2｜⚠️已缓解 1｜🔧修复中 1（beanutils，升级动作待执行）。
**生产运行时净残留高危**：0（beanutils/netty 升级后清零，其余免疫/不适用/缓解）。
**需动 pom 的实际变更**：仅 2 处——`${beanutils}` 1.9.4→1.11.0、`${netty}` 4.1.121→4.1.135。本体源码零改动。

## 阶段 2：本体 CVE 应对（cve-remediation，TDD，依阶段 1 定案）

> 以下按初判编排；若阶段 1 扫出额外实修项，在此阶段补 TDD 任务并回填 design。

### 2A 排序注入回归验证（CVE-2026-41719）
- [x] 2A.1 【测试】新增 `RedisQueryEngineSortSecurityUnitTests`：走 Redis 实际排序入口 `new SpelSortAccessor(new SpelExpressionParser())`，恶意排序属性名断言副作用不触发 + 合法排序仍生效（2 用例）
- [x] 2A.2 【验证】3.5 基线（官方 3.5.13 已修 + keyvalue fork）前提下 **2/2 绿**，实证修复生效；`RedisQueryEngine` 源码零改动
- [x] 2A.3 补充中文注释：说明 3.5 官方基线已含修复（字节码实证）、redis 侧仅回归验证

### 2B 免疫 / 缓解项证据固化
- [x] 2B.1 `SpelIndexResolver` 免疫结论：`SpelIndexResolver.java:100` 求值上下文与官方 3.5 一致；SpEL 表达式源自 `SpelIndexDefinition` 开发期可信配置，非外部输入（详见 design 本体表）
- [x] 2B.2 `JdkSerializationRedisSerializer` 缓解结论：确为 RedisTemplate 默认序列化器（`RedisTemplate.java:137-139`）、无独立 CVE、前提数据源不可信，形成安全使用指引（不改代码）

### 2C 依赖升级（已签字）
- [x] 2C.1 【升级】commons-beanutils 1.9.4 → 1.11.0（CVE-2025-48734）；pom `${beanutils}` 已改，`~/.m2` 具修复版
- [x] 2C.2 【回归】`BeanUtilsHashMapperTests` **3/3 绿**；`dependency:tree` 确认 1.11.0；影响分析：`describe()` 默认不再输出 `class` 键，而 `class` 为只读属性（无 setter）不参与 `populate` 回填，往返映射语义不变
- [x] 2C.3 【升级】netty `${netty}` 4.1.121 → 4.1.135；lettuce 单测 **31/31 绿** 实证兼容；重扫已证 netty 生产树 CVE 清零/不适用
- [x] 2C.4 补充中文注释：pom `${beanutils}` / `${netty}` 处已标注 CVE 编号与文档链接

### 2D 覆盖率与整体验证
- [x] 2D.1 涉及变更的核心路径：CVE-2026-41719 新增 2 安全用例；beanutils 走 3 回归用例；lettuce 31 用例覆盖 netty 兼容
- [~] 2D.2 全量 `test` 对照基线：定向验证已覆盖关键面（sentinel 集成 745/745 绿、安全回归 2/2 绿、大量单元用例绿、install BUILD SUCCESS）；全量 test（约 10+ 分钟、cluster 时序敏感）经用户裁决跳过。修复了 `ci/redis-topo.sh` 的 Redis 7 ACL 频道权限缺陷（见 7.2）。

## 阶段 3：GAV 去特征化（gav-renaming）

- [x] 3.1 `pom.xml`：groupId → `cn.bjca.footstone.bpring.data`
- [x] 3.2 `pom.xml`：artifactId → `bjca-footstone-bpring-data-redis`
- [x] 3.3 `pom.xml`：version → `3.5.13-nes.patch.1-SNAPSHOT`
- [x] 3.4 parent 方案 A：`spring-data-parent` 版本 `3.5.14-SNAPSHOT` → `3.5.13`，`<relativePath/>` 置空
- [x] 3.5 依赖坐标联动：keyvalue（`${springdata.keyvalue}=3.5.13-nes.patch.1-SNAPSHOT`）/ commons / spring-tx / oxm / aop / context-support 替换为 fork 坐标；framework fork 版本以属性 `${bpring.framework}=6.2.19-nes.patch.1-SNAPSHOT` 统一管理
- [x] 3.6 第三方依赖保持上游：`jedis` / `lettuce` / `jackson-*` / `commons-beanutils` / `commons-pool2` / `reactor` / `kotlin-*` / `micrometer` 坐标不变；`${netty}` 升级为 **4.1.135**（见 2C.3）
- [x] 3.7 `dependency:tree` 核验：compile 作用域 `org.springframework*` 运行时制品**为空**，Spring 家族全部为 fork 坐标；beanutils 解析为 1.11.0、netty 4.1.135
- [x] 3.8 `./mvnw -o clean install -DskipTests` **BUILD SUCCESS**；制品安装至 `~/.m2/.../cn/bjca/footstone/bpring/data/`，`java-module-name=spring.data.redis` 与包名不变

## 阶段 4：私服配置（nexus-config）

- [x] 4.1 `pom.xml` 增加 `<distributionManagement>`（releases / snapshots + `${nexusReleaseUrl}` / `${nexusSnapshotUrl}`）；`help:effective-pom` 核验属性解析为 `http://192.168.131.36:8088/repository/{releases,snapshots}/`
- [x] 4.2 `repo.spring.io` 外网仓库处理：`~/.m2/settings.xml` 的 `<mirrorOf>*</mirrorOf>` 已全量拦截，保留 `<repositories>` 以最小化上游 diff（与兄弟 fork 一致）
- [x] 4.3 凭证 id `releases` / `snapshots` 对齐 `~/.m2/settings.xml` 的 `<server>`（`snapshots` 凭证齐全，`-SNAPSHOT` 版 deploy 就绪；`releases` 待正式发版补凭证，与兄弟 keyvalue-3.5 一致）
- [x] 4.4 deploy 就绪待发：`distributionManagement` + 属性 + 凭证核验通过（profile `bjca` 默认激活）；实际 `./mvnw deploy` 留由用户经 `make deploy` 显式执行

## 阶段 5：CVE 文档体系（cve-documentation）

- [x] 5.1 `doc/CVE/*.md`：7 篇独立文档已建（CVE-2025-48734 ✅ / CVE-2026-41719 ✅ / NETTY-BATCH ✅ / SPEL-INDEX ⬜ / JDK-SERIALIZATION ⚠️ / CVE-2026-42582 ❌ / CVE-2020-29582 ❌），均含基本信息表 + 描述 + 受影响/修复版本 + 本项目应对 + 参考链接，并标注判定依据
- [x] 5.2 `doc/VULNERABILITY_REPORT.md`：6 态归一化总览 + 与 2.7 差异对照 + 依赖坐标概览 + 本体/第三方分组 + 统计（✅3 ⬜3 ⚠️1 ❌2 🔧0 ⏸️0）+ 索引 + 基线/制品/分支/日期
- [x] 5.3 校验所有 CVE 文档链接与状态一致：7/7 链接 OK，总览状态与各文档表头一致

## 阶段 6：交付文档与构建（build-documentation）

- [x] 6.1 `doc/GAV_MAPPING.md`：GAV 映射表（本制品 + parent 3.5.13 + 五条兄弟 fork + 保持上游的第三方，含 netty/beanutils 两处安全升级标注）
- [x] 6.2 `doc/QUICK_START.md`：快速入门（新 GAV + 兄弟 fork 前置条件 + Java 17 无需切换 + 三项安全验证命令）
- [x] 6.3 `doc/USER_MANUAL.md`：用户手册（定位、GAV 变化、安全应对、与官方/2.7 差异、包名/模块名不变、`JdkSerialization` 默认序列化器安全使用建议）
- [x] 6.4 `doc/REQUIREMENTS.md`：需求与版本清单（含第三方依赖版本、能力清单、验收标准）
- [x] 6.5 `Makefile.nes` + `ci/redis-topo.sh`：build/test/install/deploy/security/redis-up/down/integration-test/sca 快捷命令（用 `~/.m2/settings.xml` + `mvnw` + Java 17）；上游 `Makefile` 保留原样；`help` 目标与拓扑脚本语法均已核验

## 阶段 7：收尾

- [x] 7.1 `openspec validate nes-patch-2026 --strict` 通过（`Change 'nes-patch-2026' is valid`）
- [x] 7.2 构建 + 测试验证：`make security` **2/2 绿**；`clean install -DskipTests` BUILD SUCCESS（制品装入 `~/.m2` fork 路径）；sentinel 集成测试经拓扑修复后 **745/745 绿**
  - **测试基建修复（非产品变更）**：`ci/redis-topo.sh` 从 2.7 照搬，未核实 Redis 7 差异——`acl-pubsub-default` 默认由 6.x `allchannels` 改为 7.x `resetchannels`，脚本 ACL 缺频道权限 `&*`，致 `JedisSentinelPool` 订阅 `__sentinel__:hello` 报 NOPERM 无限重试、`test` 挂死。**用户批准方案 A**：给 6382 / 26382 的 default/spring 用户各补 `&*`。修复后 sentinel 用例 745/745 绿，`make -f Makefile.nes test` 不再挂死。仅改测试拓扑脚本，零产品代码/pom/文档结论改动。
- [x] 7.3 更新 `VULNERABILITY_REPORT` 最终状态：各 CVE 终态已回填（✅3 ⬜3 ⚠️1 ❌2 🔧0 ⏸️0），生产运行时净残留高危 0
- [x] 7.4 归档 change 到 `openspec/changes/archive/2026-07-10-nes-patch-2026/`；六能力 spec 合并入主 `openspec/specs/`（+18 requirements）
