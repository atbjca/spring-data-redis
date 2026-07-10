# Tasks — nes-patch-2026（spring-data-redis-2.7 NES fork）

> 执行顺序遵循 TDD（先测试后实现）与「变更前确认」原则。任何实修任务的测试子项必须先于实现子项完成（红→绿）。
> 图例：`[ ]` 未开始 `[~]` 进行中 `[x]` 完成
>
> **重要（AI Rules）**：进入实施阶段（阶段 1 起）前，须先向用户阐述变更影响并获得明确同意；破坏性 / 大范围变更前提示确认 Git 分支与备份。
> **不预设结论**：本体应对结论以阶段 1 的 `cve-assessment` 扫描 + 核实为准。

## 阶段 0：准备与确认

- [x] 0.1 确认 git 分支状态干净、已备份（当前分支 `2.7.x-bjca-patch`）
- [x] 0.2 用 sdkman 选定并验证 Java 8（`8.0.482-kona`）：`sdk use java 8.0.482-kona` 后 `./mvnw -v` 显示 Java 8（注意 `mvnw` 默认解析到 Java 17，须显式切换）
- [x] 0.3 **前置验证**：确认 `~/.m2` / 内网私服可解析父 POM `spring-data-parent:2.7.18`（已确认 `~/.m2` 存在）
- [x] 0.4 **前置阻塞**：确认兄弟 fork 制品可解析——`bjca-footstone-bpring-data-keyvalue:2.7.18-nes.patch.1-SNAPSHOT`、`bjca-footstone-bpring-data-commons`、`bjca-footstone-bpring-context/tx/oxm/aop/context-support:5.3.39-nes.patch.1-SNAPSHOT`（explore 阶段已核验 `~/.m2` 全部就绪）
- [x] 0.5 基线构建：官方坐标 `2.7.19-SNAPSHOT` 无法离线解析（仅存于外网 `repo.spring.io`，被内网 `mirrorOf=*` 阻断），故基线定为「fork 坐标 + 单元测试」。全量单测 1288 通过、18 失败（全部集中于 `LettuceConnectionUnitTests`）。**对照实验**：将 5 条 Spring 依赖临时换回官方坐标（`~/.m2` 有官方 keyvalue 2.7.18 正式版 + spring 5.3.31）跑同一批测试，结果同为 5 Failures + 13 Errors = 18 失败，逐条一致 → **实证这 18 个失败为环境性/预存（Mockito 4.11 + Kona JDK 8 mock 基础设施），与 GAV/fork 改造无关**；本体测试全绿。对照后已从 `/tmp/pom.fork.xml` 恢复 fork pom。

## 阶段 1：CVE 排查与定性（cve-assessment，核心前置）

- [x] 1.1 `./mvnw -s settings.xml dependency:tree` 导出全依赖树，按 compile / optional / test 作用域分类，标注每条依赖安全状态来源（本体 / 兄弟 fork 继承 / 第三方上游）
- [x] 1.2 用 `~/dev/dependency-check`（12.1.3，568MB 本地 NVD 库）对全依赖树执行本地 SCA 扫描，导出命中 CVE 清单（71 唯一 CVE / 8 依赖）
- [x] 1.3 对命中项逐条人工核实（官方公告 / NVD）：受影响版本区间、本项目实际版本、调用路径可达性、作用域限定
- [x] 1.4 本体三点差异复核（源码级证据）：
  - [x] 1.4.1 `RedisQueryEngine` → keyvalue `SpelSortAccessor` → `SpelPropertyComparator`（fork 内已含 CVE-2026-41719 修复 `SimpleEvaluationContext.forReadOnlyDataBinding()`）→ 排序注入修复继承自 keyvalue fork
  - [x] 1.4.2 `SpelIndexResolver` 2.7 vs 3.5 比对 + 确认表达式输入源为 `@Indexed` 注解（⬜免疫）
  - [x] 1.4.3 `JdkSerializationRedisSerializer` 评估反序列化风险与作用域（⚠️已缓解，非默认序列化器 + 无独立 CVE）
- [x] 1.5 产出优先级矩阵（CVSS × 可达性 × 复杂度），每条 CVE 归一化为六态之一
- [x] 1.6 **变更确认点**：向用户汇报扫描 + 核实结论与本体应对定案（哪些实修 / 继承 / 免疫 / 缓解 / 暂缓），获批后再进入阶段 2
  - 用户裁决：netty → ⚠️已缓解（不升级，optional 不传递 + RESP 不触发受影响协议 codec）；commons-beanutils → 🔧修复中（升级 1.9.4→1.11.0，`~/.m2` 已有修复版）

## 阶段 2：本体 CVE 应对（cve-remediation，TDD，依阶段 1 定案）

> 以下按初判编排；若阶段 1 扫出额外实修项，在此阶段补 TDD 任务并回填 design。

### 2A 排序注入继承验证（CVE-2026-41719）
- [x] 2A.1 【测试】新增 `RedisQueryEngineSortSecurityUnitTests`：走 Redis 实际排序入口 `new SpelSortAccessor(new SpelExpressionParser())`，经恶意排序属性名断言恶意 SpEL 副作用不触发 + 合法排序仍生效（2 用例）
- [x] 2A.2 【验证】依赖 keyvalue fork 前提下 2/2 绿，实证修复继承生效；字节码级确认官方 keyvalue 2.7.18 为漏洞版（`StandardEvaluationContext`）、fork 为修复版（`SimpleEvaluationContext`）→ 测试鉴别力成立；`RedisQueryEngine` 源码无需改动
- [x] 2A.3 补充中文注释：说明修复由 keyvalue fork 承载、redis 侧仅回归验证

### 2B 免疫 / 缓解项证据固化
- [x] 2B.1 `SpelIndexResolver` 免疫结论：2.7 与官方 3.5 求值上下文代码完全一致（仅行号差异，官方 3.5 亦未改 → 非漏洞点）；SpEL 表达式源自 `SpelIndexDefinition`（`@Indexed`/编程式可信配置，非外部输入）
- [x] 2B.2 `JdkSerializationRedisSerializer` 缓解结论：非默认序列化器、需显式配置、无独立 CVE，形成安全使用指引（不改代码）

### 2C 若存在实修项（条件触发）
- [x] 2C.1 【实修】commons-beanutils 1.9.4 → 1.11.0（CVE-2025-48734，用户裁决升级）；`~/.m2` 已具修复版
- [x] 2C.2 【回归】`BeanUtilsHashMapperTests` 3/3 绿；`dependency:tree` 确认 1.11.0；影响分析：`describe()` 默认不再输出 `class`，往返映射不受影响
- [x] 2C.3 补充中文注释：pom `<beanutils>` 处标注 CVE 编号与文档链接

### 2D 覆盖率与整体验证
- [x] 2D.1 涉及实修的核心类：CVE-2026-41719 新增 2 安全用例；beanutils 走既有 3 回归用例；SpEL 排序安全路径覆盖
- [x] 2D.2 **集成基线（podman 完整拓扑）**：单容器复刻上游 Makefile 拓扑（standalone 6379 + replica 6380/6381 + auth 6382 + sentinel 26379-26382 + cluster 7379-7382，12 端口 1:1 发布）。全量 `test` 跑 **18423 tests**，24 项失败/错误**全部环境性、零 fork 回归**：18 项 Lettuce mock 单测（Mockito 4.11+Kona JDK8，已证官方坐标同样失败）+ 6 项 redis:7 vs 上游 6.2.6 版本差异（SCAN 游标 ×4、CONFIG GET 键 ×2）。安全测试全绿

## 阶段 3：GAV 去特征化（gav-renaming）

- [x] 3.1 `pom.xml`：groupId → `cn.bjca.footstone.bpring.data`
- [x] 3.2 `pom.xml`：artifactId → `bjca-footstone-bpring-data-redis`
- [x] 3.3 `pom.xml`：version → `2.7.18-nes.patch.1-SNAPSHOT`
- [x] 3.4 parent 方案 A：`spring-data-parent` 版本 `2.7.19-SNAPSHOT` → `2.7.18`，`<relativePath/>` 置空
- [x] 3.5 依赖坐标联动：`spring-data-keyvalue`（`${springdata.keyvalue}`）/ `spring-tx` / `spring-oxm` / `spring-aop` / `spring-context-support` 五条替换为 fork 坐标；framework fork 版本以属性 `${bpring.framework}=5.3.39-nes.patch.1-SNAPSHOT` 统一管理
- [x] 3.6 第三方依赖保持上游：`jedis` / `lettuce` / `netty` / `jackson-*` / `commons-beanutils` / `commons-pool2` / `reactor` / `kotlin-*` / `xstream` 坐标不变
- [x] 3.7 `dependency:tree` 核验：compile 作用域 `org.springframework*` 运行时制品**为空**，Spring 家族（含传递的 commons/context/expression/beans/core/jcl）全部为 fork 坐标；beanutils 解析为 1.11.0
- [x] 3.8 `./mvnw -o clean install -DskipTests` **BUILD SUCCESS**；制品 `bjca-footstone-bpring-data-redis-2.7.18-nes.patch.1-SNAPSHOT`（jar + sources + pom）安装至 `~/.m2/.../cn/bjca/footstone/bpring/data/`，`java-module-name=spring.data.redis` 与包名不变

## 阶段 4：私服配置（nexus-config）

- [x] 4.1 `pom.xml` 增加 `<distributionManagement>`（releases / snapshots + `${nexusReleaseUrl}` / `${nexusSnapshotUrl}`）；`help:effective-pom` 核验属性解析为 `http://192.168.131.36:8088/repository/releases|snapshots/`
- [x] 4.2 `repo.spring.io` 的 `spring-snapshot` / `spring-milestone` 外网仓库保留不删——`~/.m2/settings.xml` 的 `<mirror><mirrorOf>*</mirrorOf>`（内网 Nexus）已全量拦截，外网永不被访问，删与不删等效；保留以最小化对上游 diff（与兄弟 fork keyvalue 做法一致）
- [x] 4.3 凭证 id `releases` / `snapshots` 对齐 `~/.m2/settings.xml` 的 `<server>`；项目内 `settings.xml` 保持上游占位（与 keyvalue fork 一致），发布凭证由 `~/.m2` 承载
- [~] 4.4 deploy 就绪待发：`distributionManagement` + 属性 + 凭证均已核验通过；实际 `./mvnw deploy` 发布 SNAPSHOT 到内网 Nexus 为对外发布动作 + 需内网连通，留由用户经 `make deploy` 显式执行

## 阶段 5：CVE 文档体系（cve-documentation）

- [x] 5.1 `doc/CVE/*.md`：为每条纳入评估的 CVE 建独立文档（基本信息表 + 描述 + 受影响 / 修复版本 + 本项目应对 + 参考链接）；继承 / 免疫 / 缓解型标注判定依据。已建：CVE-2025-48734、CVE-2026-41719、CVE-2023-35116、CVE-2020-29582、NETTY-BATCH（netty 系列合并文档）、JDK-SERIALIZATION
- [x] 5.2 `doc/VULNERABILITY_REPORT.md`：6 态归一化总览 + 依赖版本概览（含第三方与作用域）+ 按状态分组 + 统计 + 索引 + 基线 / 制品 / 分支 / 日期。SCA 权威清单：dependency-check 12.1.3 全量扫 96 制品，fork 坐标零命中
- [x] 5.3 校验所有 CVE 文档链接与状态一致

## 阶段 6：交付文档与构建（build-documentation）

- [x] 6.1 `doc/GAV_MAPPING.md`：GAV 映射表（本制品 + parent + 五条兄弟 fork + 保持上游的第三方）
- [x] 6.2 `doc/QUICK_START.md`：快速入门（新 GAV + 兄弟 fork 前置条件 + Java 8 工具链）
- [x] 6.3 `doc/USER_MANUAL.md`：用户手册（定位、GAV 变化、安全应对、与官方差异、包名 / 模块名不变、`JdkSerialization` 安全使用建议）
- [x] 6.4 `doc/REQUIREMENTS.md`：需求与版本清单（含第三方依赖版本）
- [x] 6.5 `Makefile.nes`：build / test / install / deploy / security + podman `redis-up` / `redis-down` / `integration-test` 快捷命令（上游 `Makefile` 保留原样，NES 命令独立承载）；`ci/redis-topo.sh` 单容器完整拓扑经实测就绪（standalone/replica/auth/sentinel/cluster 全绿）

## 阶段 7：收尾

- [x] 7.1 `openspec validate nes-patch-2026 --strict` 通过（openspec 1.3.1：`Change 'nes-patch-2026' is valid`）
- [x] 7.2 全量构建 + 测试最终验证：`make -f Makefile.nes install` **BUILD SUCCESS**（jar+sources+pom 安装至 `~/.m2/.../cn/bjca/footstone/bpring/data/`）；`make -f Makefile.nes security` **2/2 绿**
- [x] 7.3 更新 `VULNERABILITY_REPORT` 最终状态：各 CVE 终态已回填（✅ CVE-2025-48734；⬜ CVE-2026-41719/SpelIndexResolver/CVE-2020-29582；⚠️ netty 系列/JdkSerialization；❌ CVE-2023-35116/全 test 作用域命中）
- [x] 7.4 归档 change 到 `openspec/changes/archive/`（六能力 spec 合并主 specs）：`openspec archive` 完成，归档为 `2026-07-10-nes-patch-2026`，6 spec（+18 requirements）合并进 `openspec/specs/`，无活跃 change 剩余
