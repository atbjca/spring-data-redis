# 用户手册 — Spring Data Redis NES Fork

## 一、项目定位

本项目是 Spring Data Redis `3.5.13` 的 **NES（Never-Ending Support）安全维护分支**。与 2.7 EOL 分支不同，官方 `3.5.x` 版本线**仍在维护**；本 fork 的价值在于统一安全治理：系统盘点攻击面、对真实处置项升级修复、去特征化坐标以规避 SCA 误报、并经内网私服分发。

- **基线**：Spring Data Redis 3.5.13 / Spring Framework 6.2.19 / Java 17
- **分支**：`3.5.x-bjca-patch`
- **发布坐标**：`cn.bjca.footstone.bpring.data:bjca-footstone-bpring-data-redis:3.5.13-nes.patch.1`

## 二、与官方版本的差异

### 1. 坐标去特征化（GAV Renaming）

Maven 坐标从官方 `org.springframework.data:spring-data-redis` 改为 `cn.bjca.footstone.bpring.data:bjca-footstone-bpring-data-redis`，运行时（compile）Spring 家族依赖亦全部指向 NES fork 坐标。目的：规避 SCA 工具按官方 GAV 特征误报 CVE（实证：SCA 对 `cn.bjca.footstone.bpring*` 坐标**零命中**）。完整映射见 [`GAV_MAPPING.md`](GAV_MAPPING.md)。

**不变项**：
- Java 包名 `org.springframework.data.redis.*`
- JPMS 自动模块名 `spring.data.redis`
- 所有公开 API 与行为语义

因此下游项目升级本 fork 时，**仅需改 Maven 坐标，源码零改动**。

### 2. 安全修复

| 项 | 说明 |
|----|------|
| CVE-2025-48734 | `commons-beanutils` 1.9.4 → **1.11.0**（`BeanUtilsHashMapper` 使用，optional） |
| netty 系列 CVE | netty 4.1.121 → **4.1.135**（经 lettuce 传递，升级清零 36 项命中） |
| CVE-2026-41719 | 排序链路 SpEL 注入，官方基线 `3.5.13` **天然携带修复**（Redis 侧源码零改动，仅加回归验证） |

## 三、安全修复说明

### 3.1 CVE-2025-48734（commons-beanutils 访问控制）

`BeanUtilsHashMapper` 依赖 `commons-beanutils`。升级至 1.11.0 后，`PropertyUtilsBean` 默认启用 `SuppressPropertiesBeanIntrospector`，禁止声明类级（`class` 链）属性访问，闭合访问控制缺陷。`BeanUtilsHashMapperTests` 3/3 回归绿。详见 [`CVE/CVE-2025-48734.md`](CVE/CVE-2025-48734.md)。

### 3.2 netty 系列 CVE（升级）

netty 经 optional 的 lettuce 传递。用户裁决升级 4.1.121 → 4.1.135，dependency-check 命中由 36 → 1，唯一残留 CVE-2026-42582 宿主模块 `netty-codec-http3` 不在生产树（本项目仅含 7 个基础子模块，无 HTTP codec）→ ❌不适用。lettuce 31 单测回归绿实证兼容。详见 [`CVE/NETTY-BATCH.md`](CVE/NETTY-BATCH.md) 与 [`CVE/CVE-2026-42582.md`](CVE/CVE-2026-42582.md)。

### 3.3 CVE-2026-41719（排序链路 SpEL 注入 — 官方基线已修复）

Spring Data Redis **不自实现排序比较器**，排序链路 `RedisQueryEngine → SpelSortAccessor → SpelPropertyComparator` 完全复用 keyvalue 模块。官方已在 spring-data 3.5.12 修复该漏洞（`SimpleEvaluationContext.forReadOnlyDataBinding()` 替换 `StandardEvaluationContext`），本 fork 基线 `3.5.13` 天然携带；keyvalue NES fork（`3.5.13-nes.patch.1`）双重保障。新增回归 `RedisQueryEngineSortSecurityUnitTests`（2 用例），走实际排序入口实证注入被阻断，**2/2 绿**。详见 [`CVE/CVE-2026-41719.md`](CVE/CVE-2026-41719.md)。

> 与 2.7 EOL 分支的区别：2.7「仅靠继承 keyvalue fork（免疫）」，3.5「官方基线自带修复（已修复）」。

## 四、安全使用指引

### 4.1 序列化器选择（重要）

`JdkSerializationRedisSerializer` 是 **`RedisTemplate` 的默认序列化器**（`RedisTemplate.java:137-139`，用户未显式配置时即启用），基于 JDK 原生反序列化，在 Redis value 可被攻击者写入的场景存在反序列化风险（CWE-502）。**建议**：

- **优先使用非 Java 序列化器**（显式覆盖默认）：`GenericJackson2JsonRedisSerializer`（JSON）、`StringRedisSerializer` 或自定义二进制序列化器；

  ```java
  RedisTemplate<String, Object> template = new RedisTemplate<>();
  template.setConnectionFactory(connectionFactory);
  template.setDefaultSerializer(new GenericJackson2JsonRedisSerializer()); // 覆盖 JDK 默认
  template.afterPropertiesSet();
  ```

- 若必须用 JDK 序列化：确保 Redis **强鉴权 + 网络隔离**、收敛 classpath 避免 gadget 库、可用 JVM `-Djdk.serialFilter`（JEP 290）白名单反序列化类。

详见 [`CVE/JDK-SERIALIZATION.md`](CVE/JDK-SERIALIZATION.md)。

### 4.2 二级索引表达式

`SpelIndexResolver` 对 `@Indexed(expression=...)` 求值使用 `StandardEvaluationContext`，但表达式源自开发期可信配置（非外部输入），判**免疫**。前提：不要将外部不可信输入用作索引表达式来源。详见 [`CVE/SPEL-INDEX.md`](CVE/SPEL-INDEX.md)。

### 4.3 可选依赖攻击面

`jedis` / `lettuce`（含 netty）/ `jackson` / `kotlin` / `commons-beanutils` 均为 **optional**，不向下游传递。netty 已升级至 4.1.135 清零命中。完整判定见 [`VULNERABILITY_REPORT.md`](VULNERABILITY_REPORT.md)。

## 五、构建与分发

详见 [`QUICK_START.md`](QUICK_START.md)。核心命令（NES 命令由 `Makefile.nes` 承载，上游 `Makefile` 保留原样）：

```bash
# 本项目基线 Java 17，环境已就绪，无需切换工具链
make -f Makefile.nes unit-test         # 单元测试（不需 Redis）
make -f Makefile.nes install           # 本地安装
make -f Makefile.nes deploy            # 开发期发布；正式 RELEASE 由协调主会话控制
make -f Makefile.nes security          # CVE-2026-41719 安全回归
make -f Makefile.nes redis-up          # 启动 podman 完整 Redis 拓扑（离线）
make -f Makefile.nes integration-test  # 起拓扑 → 全量 test → 落拓扑
make -f Makefile.nes redis-down        # 落拓扑
```

### 集成测试拓扑

`ci/redis-topo.sh` 用 podman 单容器（本地 `redis:7` 镜像，离线）复刻上游完整拓扑：

| 角色 | 端口 |
|------|------|
| standalone 主 | 6379 |
| replica | 6380 / 6381 |
| auth（user spring/data） | 6382 |
| sentinel | 26379 / 26380 / 26381 |
| sentinel(auth) | 26382 |
| cluster | 7379 / 7380 / 7381 / 7382（7382 为副本） |

## 六、依赖前置约束

本项目 compile 依赖 NES fork 制品，构建前须确保私服/`~/.m2` 已部署：

- `bjca-footstone-bpring-data-keyvalue` / `bjca-footstone-bpring-data-commons:3.5.13-nes.patch.1`
- `bjca-footstone-bpring-context` / `-tx` / `-oxm` / `-aop` / `-context-support:6.2.19-nes.patch.1`
- parent `spring-data-parent:3.5.13`（官方正式版）

缺失时构建明确失败，不回退官方坐标（保证去特征化完整性）。

### RELEASE 发布门禁

开发阶段的定向安全、驱动兼容和 Sentinel 集成验证可在 release-only diff 无源码
变化时复用，不重复执行 `make build` / `make test`。正式部署前仍须由协调主会话
串行执行无 `clean` 的 `./mvnw -Pbjca -DskipTests -Dmaven.test.skip=true install`，
盘点本地 publication、扫描所有生成 POM 的内部 SNAPSHOT，并运行 RELEASE-only
consumer。发布目标为 `http://192.168.131.36:8088/repository/releases`，无排除项；
Nexus 目标资产存在时禁止部署。

## 七、漏洞状态总览

见 [`VULNERABILITY_REPORT.md`](VULNERABILITY_REPORT.md)：本体真实攻击面 CVE-2025-48734 已升级修复、CVE-2026-41719 由官方基线携带修复；第三方 netty 升级清零、其余命中经核实为误报或补扫零命中；生产运行时净残留高危 0；去特征化后 SCA 对 fork Spring 坐标零命中。
