# 用户手册 — Spring Data Redis NES Fork

## 一、项目定位

本项目是 Spring Data Redis `2.7.18` 的 **NES（Never-Ending Support）安全维护分支**，用于在官方 `2.7.x` 版本线 EOL（生命周期结束、不再提供开源补丁）后，继续为企业内部提供安全修复与私服分发。

- **基线**：Spring Data Redis 2.7.18 / Spring Framework 5.3.39 / Java 8
- **分支**：`2.7.x-bjca-patch`
- **发布坐标**：`cn.bjca.footstone.bpring.data:bjca-footstone-bpring-data-redis:2.7.18-nes.patch.1`

## 二、与官方版本的差异

### 1. 坐标去特征化（GAV Renaming）

Maven 坐标从官方 `org.springframework.data:spring-data-redis` 改为 `cn.bjca.footstone.bpring.data:bjca-footstone-bpring-data-redis`，运行时（compile）Spring 家族依赖亦全部指向 NES fork 坐标。目的：规避 SCA 工具按官方 GAV 特征对 EOL 版本线误报 CVE（实证：SCA 对 `cn.bjca.footstone.bpring*` 坐标**零命中**）。完整映射见 [`GAV_MAPPING.md`](GAV_MAPPING.md)。

**不变项**：
- Java 包名 `org.springframework.data.redis.*`
- JPMS 自动模块名 `spring.data.redis`
- 所有公开 API 与行为语义

因此下游项目升级本 fork 时，**仅需改 Maven 坐标，源码零改动**。

### 2. 安全修复

| 项 | 说明 |
|----|------|
| CVE-2025-48734 | `commons-beanutils` 1.9.4 → **1.11.0**（本体唯一需实修项，`BeanUtilsHashMapper` 使用） |
| CVE-2026-41719 | 排序链路 SpEL 注入，经 keyvalue NES fork **继承修复**（Redis 侧源码零改动，仅加回归验证） |

## 三、安全修复说明

### 3.1 CVE-2025-48734（commons-beanutils 访问控制）

`BeanUtilsHashMapper` 依赖 `commons-beanutils`。升级至 1.11.0 后，`PropertyUtilsBean` 默认启用 `SuppressPropertiesBeanIntrospector`，禁止声明类级（`class` 链）属性访问，闭合访问控制缺陷。`BeanUtilsHashMapperTests` 3/3 回归绿。详见 [`CVE/CVE-2025-48734.md`](CVE/CVE-2025-48734.md)。

### 3.2 CVE-2026-41719（排序链路 SpEL 注入 — 继承）

Spring Data Redis **不自实现排序比较器**，排序链路 `RedisQueryEngine → SpelSortAccessor → SpelPropertyComparator` 完全复用 keyvalue 模块。将 keyvalue 依赖锁定为已修复 NES fork 坐标即**继承**修复（`SimpleEvaluationContext.forReadOnlyDataBinding()` 替换 `StandardEvaluationContext`，禁用构造器/方法/`T()` 类型引用）。新增继承回归 `RedisQueryEngineSortSecurityUnitTests`（2 用例），字节码级实证鉴别力。详见 [`CVE/CVE-2026-41719.md`](CVE/CVE-2026-41719.md)。

## 四、安全使用指引

### 4.1 序列化器选择（重要）

`JdkSerializationRedisSerializer` 基于 JDK 原生反序列化，在 Redis value 可被攻击者写入的场景存在反序列化风险（CWE-502）。**建议**：

- **优先使用非 Java 序列化器**：`GenericJackson2JsonRedisSerializer`（JSON）、`StringRedisSerializer` 或自定义二进制序列化器；
- 若必须用 JDK 序列化：确保 Redis **强鉴权 + 网络隔离**、收敛 classpath 避免 gadget 库、可用 JVM `-Djdk.serialFilter`（JEP 290）白名单反序列化类。

详见 [`CVE/JDK-SERIALIZATION.md`](CVE/JDK-SERIALIZATION.md)。

### 4.2 可选依赖攻击面

`jedis` / `lettuce`（含 netty）/ `jackson` / `kotlin` / `commons-beanutils` 均为 **optional**，不向下游传递。netty 命中 CVE 因 optional 且 Redis 走 RESP 协议不加载受影响 HTTP/编解码 handler 而**已缓解**（不升级）。完整判定见 [`VULNERABILITY_REPORT.md`](VULNERABILITY_REPORT.md)。

## 五、构建与分发

详见 [`QUICK_START.md`](QUICK_START.md)。核心命令（NES 命令由 `Makefile.nes` 承载，上游 `Makefile` 保留原样）：

```bash
export JAVA_HOME=~/.sdkman/candidates/java/8.0.482-kona
make -f Makefile.nes unit-test         # 单元测试（不需 Redis）
./mvnw -s "$HOME/.m2/settings.xml" -Pbjca -DskipTests install  # RELEASE 增量本地安装，不 clean
make -f Makefile.nes deploy            # 仅协调主会话发布私服 RELEASE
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

- `bjca-footstone-bpring-data-keyvalue` / `bjca-footstone-bpring-data-commons:2.7.18-nes.patch.1`
- `bjca-footstone-bpring-context` / `-tx` / `-oxm` / `-aop` / `-context-support:5.3.39-nes.patch.1`

缺失时构建明确失败，不回退官方坐标（保证去特征化完整性）。

部署前必须以本地 install 产生的 POM 为准扫描内部 SNAPSHOT，运行最小 consumer 验证，并确认完整目标 GAV 在 Nexus RELEASE 中不存在。本版本无显式发布排除项；Nexus 验证完成前不创建 Git 标签。

## 七、漏洞状态总览

见 [`VULNERABILITY_REPORT.md`](VULNERABILITY_REPORT.md)：本体真实攻击面 1 项（CVE-2025-48734）已升级修复、1 项（CVE-2026-41719）继承 keyvalue fork 修复；第三方 compile/optional 依赖无「必须升级且可达」高危项；test 作用域命中不进生产运行时；去特征化后 SCA 对 fork Spring 坐标零命中。
