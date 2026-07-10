# 需求与版本清单 — Spring Data Redis NES Fork

## 一、需求背景

Spring Data Redis 官方 `2.7.x` 版本线已 EOL，不再提供开源安全补丁。企业内部需在此版本线上：

1. 应对本体与依赖安全漏洞（排序链路 SpEL 注入继承修复、commons-beanutils 访问控制升级修复）；
2. 去特征化 Maven 坐标，规避 SCA 工具对 EOL 版本线的 CVE 误报；
3. 通过内网私服（Nexus）分发；
4. 保持 API / 包名 / 模块名不变，下游零改动升级。

## 二、能力清单（对应 openspec change `nes-patch-2026`）

| 能力 | 说明 | 状态 |
|------|------|:---:|
| cve-assessment | 全量依赖攻击面盘点（dependency-check SCA + 人工核实）与 CVE 适用性 6 态归一化 | ✅ |
| cve-remediation | 本体 CVE 应对：CVE-2026-41719 继承验证 + commons-beanutils 升级修复 | ✅ |
| cve-documentation | `VULNERABILITY_REPORT.md` + 独立 CVE 文档 | ✅ |
| gav-renaming | GAV 去特征化 + 依赖坐标联动 + parent 处理 | ✅ |
| nexus-config | 私服 `distributionManagement` 配置 | ✅ |
| build-documentation | 交付文档（用户手册 / 快速入门 / GAV 映射 / 需求 / Makefile） | ✅ |

## 三、版本清单

| 组件 | 版本 |
|------|------|
| 本项目 | `bjca-footstone-bpring-data-redis:2.7.18-nes.patch.1-SNAPSHOT` |
| Parent | `org.springframework.data.build:spring-data-parent:2.7.18` |
| spring-data-keyvalue (fork) | `2.7.18-nes.patch.1-SNAPSHOT` |
| spring-data-commons (fork，传递) | `2.7.18-nes.patch.1-SNAPSHOT` |
| Spring Framework (fork) | `5.3.39-nes.patch.1-SNAPSHOT` |
| Java | 8（`8.0.482-kona`；产物兼容 Java 8） |
| Maven | 3.6.3（项目自带 `mvnw`） |
| jedis | 3.8.0（第三方，optional，保持上游） |
| lettuce-core | 6.1.10.RELEASE（第三方，optional，保持上游） |
| commons-beanutils | **1.11.0**（第三方，optional，安全升级） |
| commons-pool2 | 2.11.1（第三方，optional，保持上游） |
| netty | 4.1.79.Final（第三方，test，保持上游） |
| xstream | 1.4.20（第三方，test，保持上游） |

## 四、约束与非目标

**约束**：
- 必须 Java 8 兼容（不引入 JDK 9+ API：禁 `var` / `List.of` / `Map.of` 等）。
- 构建离线优先，走内网私服；缺 fork 制品时明确失败，不回退官方坐标。
- 遵循 TDD（测试先行）与变更前确认。

**非目标**：
- 不 fork `spring-data-build`（parent 用上游正式版 2.7.18）。
- 不对第三方库（jedis / lettuce / netty / jackson / commons-* / reactor / kotlin / xstream）做 fork 去特征化，仅评估版本。
- 不改动 Java 包名 `org.springframework.data.redis.*` 与模块名 `spring.data.redis`。

## 五、验收标准

| 项 | 标准 | 结果 |
|----|------|:---:|
| 依赖攻击面 | dependency-check 全量扫描 + 人工核实，每条 CVE 归一化为 6 态 | ✅ |
| 本体应对 | CVE-2026-41719 继承回归 2/2 绿；commons-beanutils 升级后 `BeanUtilsHashMapper` 回归 3/3 绿 | ✅ |
| 去特征化 | 发布制品运行时无官方 Spring 坐标；包名 / 模块名不变 | ✅ |
| 依赖收敛 | classpath 无官方 / fork 双份 Spring 制品（`dependency:tree` 核验清零） | ✅ |
| 集成基线 | podman 完整拓扑全量 test 18423 项，零 fork 回归（失败项全部环境性） | ✅ |
| 文档 | 用户手册 + 快速入门 + GAV 映射 + CVE 报告齐备 | ✅ |
| 构建 | `clean install` BUILD SUCCESS | ✅ |
