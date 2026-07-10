# 需求与版本清单 — Spring Data Redis NES Fork

## 一、需求背景

Spring Data Redis 官方 `3.5.x` 版本线**仍在维护**（非 EOL），但企业内部出于统一安全治理需在此版本线上：

1. 系统盘点本体与依赖安全漏洞，形成可审计的 6 态归一化结论（本体大多由官方基线 `3.5.13` 携带修复）；
2. 对真实需处置项应对：commons-beanutils 访问控制升级、netty 系列 CVE 升级；
3. 去特征化 Maven 坐标，规避 SCA 工具按官方 GAV 特征误报 CVE；
4. 通过内网私服（Nexus）分发；
5. 保持 API / 包名 / 模块名不变，下游零改动升级。

## 二、能力清单（对应 openspec change `nes-patch-2026`）

| 能力 | 说明 | 状态 |
|------|------|:---:|
| cve-assessment | 全量依赖攻击面盘点（dependency-check SCA + 人工核实）与 CVE 适用性 6 态归一化 | ✅ |
| cve-remediation | 本体 CVE 应对：CVE-2026-41719 基线携带回归验证 + commons-beanutils / netty 升级 | ✅ |
| cve-documentation | `VULNERABILITY_REPORT.md` + 7 篇独立 CVE 文档 | ✅ |
| gav-renaming | GAV 去特征化 + 依赖坐标联动 + parent 处理 | ✅ |
| nexus-config | 私服 `distributionManagement` 配置 | ✅ |
| build-documentation | 交付文档（用户手册 / 快速入门 / GAV 映射 / 需求 / Makefile） | ✅ |

## 三、版本清单

| 组件 | 版本 |
|------|------|
| 本项目 | `bjca-footstone-bpring-data-redis:3.5.13-nes.patch.1-SNAPSHOT` |
| Parent | `org.springframework.data.build:spring-data-parent:3.5.13`（官方正式版） |
| spring-data-keyvalue (fork) | `3.5.13-nes.patch.1-SNAPSHOT` |
| spring-data-commons (fork，传递) | `3.5.13-nes.patch.1-SNAPSHOT` |
| Spring Framework (fork) | `6.2.19-nes.patch.1-SNAPSHOT` |
| Java | **17**（Corretto `17.0.17-amzn`；Spring 6.2 基线） |
| Maven | 项目自带 `mvnw`（Maven 3.9.x） |
| jedis | 6.0.0（第三方，optional，保持上游） |
| lettuce-core | 6.6.0.RELEASE（第三方，optional，保持上游） |
| commons-beanutils | **1.11.0**（第三方，optional，安全升级 CVE-2025-48734） |
| netty | **4.1.135.Final**（第三方，经 lettuce 传递，安全升级） |
| commons-pool2 | 2.11.1（第三方，optional，保持上游） |
| jackson-* | 2.19.4（第三方，optional，保持上游） |
| kotlin-stdlib | 1.9.25（第三方，optional，保持上游） |
| xstream | 1.4.21（第三方，test，保持上游） |

## 四、约束与非目标

**约束**：
- 基于 Java 17 工具链（Spring 6.2 基线；可用 `var` / `List.of` 等 JDK 9+ API，与官方 3.5 一致）。
- 构建离线优先，走内网私服（`http://192.168.131.36:8088`）；缺 fork 制品时明确失败，不回退官方坐标。
- 遵循 TDD（测试先行）与变更前确认；破坏性/大范围变更前确认 Git 分支与备份。

**非目标**：
- 不 fork `spring-data-build`（parent 用上游正式版 `3.5.13`）。
- 不对第三方库（jedis / lettuce / netty / jackson / commons-* / reactor / kotlin / xstream）做 fork 去特征化，仅评估版本。
- 不改动 Java 包名 `org.springframework.data.redis.*` 与模块名 `spring.data.redis`。
- 不重复登记 framework / commons / keyvalue 已在各自 fork 或官方基线修复的 CVE。

## 五、验收标准

| 项 | 标准 | 结果 |
|----|------|:---:|
| 依赖攻击面 | dependency-check 全量扫描 + 人工核实，每条 CVE 归一化为 6 态 | ✅ |
| 本体应对 | CVE-2026-41719 安全回归 2/2 绿；commons-beanutils 升级后 `BeanUtilsHashMapper` 回归 3/3 绿；netty 升级 lettuce 31/31 绿 | ✅ |
| 去特征化 | 发布制品运行时无官方 Spring 坐标；包名 / 模块名不变 | ✅ |
| 依赖收敛 | classpath 无官方 / fork 双份 Spring 制品（`dependency:tree` 核验清零，netty 4.1.135、beanutils 1.11.0） | ✅ |
| 私服发布 | `distributionManagement` 属性解析为私服 URL（`help:effective-pom` 核验） | ✅ |
| 文档 | 用户手册 + 快速入门 + GAV 映射 + CVE 报告齐备 | ✅ |
| 构建 | `clean install -DskipTests` BUILD SUCCESS，制品安装至 `~/.m2` fork 路径 | ✅ |
| 全量测试 | 与基线对照，安全测试全绿，失败项为环境性（需真实 Redis 拓扑） | 阶段 7 复核 |
