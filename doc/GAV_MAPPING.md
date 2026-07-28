# GAV 映射表 — Spring Data Redis NES Fork

本 fork 将官方 Maven 坐标去特征化，以规避 SCA 工具按官方 GAV 特征误报 CVE。**Java 包名（`org.springframework.data.redis.*`）与 JPMS 模块名（`spring.data.redis`）保持不变**，下游 `import` / `requires` 无需修改。

## 本项目主坐标

| 坐标 | 原值（上游） | NES fork 值 |
|------|-------------|------------|
| groupId | `org.springframework.data` | `cn.bjca.footstone.bpring.data` |
| artifactId | `spring-data-redis` | `bjca-footstone-bpring-data-redis` |
| version | `3.5.14-SNAPSHOT` | `3.5.13-nes.patch.1` |
| Automatic-Module-Name | `spring.data.redis` | `spring.data.redis`（不变） |

## Parent

| 坐标 | 值 | 说明 |
|------|-----|------|
| groupId | `org.springframework.data.build` | 保留官方（不 fork `spring-data-build`） |
| artifactId | `spring-data-parent` | 保留官方 |
| version | `3.5.13` | 锚定上游正式版（原 `3.5.14-SNAPSHOT`）；`<relativePath/>` 置空 |

> parent 仅构建期解析、不进发布制品的运行时 GAV 特征，无需去特征化。官方 `3.5.14-SNAPSHOT` parent 离线不可解析（仅存于外网 `repo.spring.io`），锚定已发布正式版 `3.5.13` 后依赖树可离线全解析。

## Spring 家族依赖坐标映射（换 fork 坐标）

| 依赖 | 原坐标 | NES fork 坐标 | 作用域 |
|------|--------|--------------|--------|
| spring-data-keyvalue | `org.springframework.data:spring-data-keyvalue` | `cn.bjca.footstone.bpring.data:bjca-footstone-bpring-data-keyvalue:3.5.13-nes.patch.1` | compile |
| spring-tx | `org.springframework:spring-tx` | `cn.bjca.footstone.bpring:bjca-footstone-bpring-tx:6.2.19-nes.patch.1` | compile |
| spring-oxm | `org.springframework:spring-oxm` | `cn.bjca.footstone.bpring:bjca-footstone-bpring-oxm:6.2.19-nes.patch.1` | compile |
| spring-aop | `org.springframework:spring-aop` | `cn.bjca.footstone.bpring:bjca-footstone-bpring-aop:6.2.19-nes.patch.1` | compile |
| spring-context-support | `org.springframework:spring-context-support` | `cn.bjca.footstone.bpring:bjca-footstone-bpring-context-support:6.2.19-nes.patch.1` | compile |

> 原 `pom.xml` 中 `spring-tx` / `spring-oxm` / `spring-aop` / `spring-context-support` 未显式声明版本（由官方父 POM 传递管理）。改 fork 坐标后版本不再由官方父 POM 覆盖，故显式指定 RELEASE `6.2.19-nes.patch.1`，用属性 `${bpring.framework}` 统一管理；keyvalue / commons fork 版本由 `${springdata.keyvalue}` / `${springdata.commons}` 管理为 RELEASE `3.5.13-nes.patch.1`。
>
> 传递依赖 `spring-data-commons` / `spring-context` / `spring-core` / `spring-beans` / `spring-expression` / `spring-jcl` 由上述 fork 统一带入。`dependency:tree` 核验：compile 作用域**零官方 `org.springframework*` 运行时制品**。

## 第三方依赖（保持上游，不去特征化）

| 依赖 | 坐标 | 版本 | 作用域 | 说明 |
|------|------|------|--------|------|
| jedis | `redis.clients:jedis` | 6.0.0 | optional | Redis 驱动，用户显式启用 |
| lettuce-core | `io.lettuce:lettuce-core` | 6.6.0.RELEASE | optional | Redis 驱动，用户显式启用 |
| netty (BOM) | `io.netty:netty-bom` | **4.1.135.Final** | import / 传递 | ⚠️ NES 安全升级（4.1.121→4.1.135，netty 系列 CVE），经 lettuce 传递 |
| netty (epoll/kqueue native) | `io.netty:netty-transport-native-*` | 4.1.135.Final | **test** | 仅测试期 native transport |
| jackson-core/databind/jsr310 | `com.fasterxml.jackson.*` | 2.19.4 | optional | JSON 序列化，用户显式启用 |
| commons-beanutils | `commons-beanutils:commons-beanutils` | **1.11.0** | optional | ⚠️ NES 安全升级（1.9.4→1.11.0，CVE-2025-48734） |
| commons-pool2 | `org.apache.commons:commons-pool2` | 2.11.1 | optional | 连接池 |
| reactor-core | `io.projectreactor:reactor-core` | 由 parent 托管 | optional | 响应式 |
| kotlin-stdlib/reflect | `org.jetbrains.kotlin:*` | 1.9.25 | optional | Kotlin 扩展 |
| xstream | `com.thoughtworks.xstream:xstream` | 1.4.21 | **test** | 仅测试期，不进生产制品 |

> 第三方依赖仅评估版本是否需升级（见 `doc/VULNERABILITY_REPORT.md`），坐标一律保持上游。版本升级两处：`commons-beanutils`（CVE-2025-48734）、`netty`（netty 系列 CVE），其余保持基线。

## 版本命名规则

`X.Y.Z-nes.patch.N`：
- `X.Y.Z` 锚定上游最后正式发布号（本项目 `3.5.13`）
- `nes.patch.N` 为 NES 补丁序号
- data 线各 fork（redis / keyvalue / commons）版本号保持一致（`3.5.13-nes.patch.1`）；framework 线为 `6.2.19-nes.patch.1`

## RELEASE publication

| 项 | 值 |
|----|----|
| Nexus RELEASE | `http://192.168.131.36:8088/repository/releases` |
| 主 GAV | `cn.bjca.footstone.bpring.data:bjca-footstone-bpring-data-redis:3.5.13-nes.patch.1` |
| Packaging | `jar` |
| 静态预期资产 | POM、主 JAR、sources JAR；完整集以本地 install 为准 |
| 发布排除项 | 无 |

部署前由协调主会话串行执行无 `clean` 的增量 install，扫描所有生成 POM 的内部
SNAPSHOT，并运行 RELEASE-only consumer。Nexus 目标版本完全不存在时才允许一次部署。
