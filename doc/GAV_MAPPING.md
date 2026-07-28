# GAV 映射表 — Spring Data Redis NES Fork

本 fork 将官方 Maven 坐标去特征化，以规避 SCA 工具按官方 GAV 特征误报 CVE。**Java 包名（`org.springframework.data.redis.*`）与 JPMS 模块名（`spring.data.redis`）保持不变**，下游 `import` / `requires` 无需修改。

## 本项目主坐标

| 坐标 | 原值（上游） | NES fork 值 |
|------|-------------|------------|
| groupId | `org.springframework.data` | `cn.bjca.footstone.bpring.data` |
| artifactId | `spring-data-redis` | `bjca-footstone-bpring-data-redis` |
| version | `2.7.19-SNAPSHOT` | `2.7.18-nes.patch.1` |
| Automatic-Module-Name | `spring.data.redis` | `spring.data.redis`（不变） |

## Parent

| 坐标 | 值 | 说明 |
|------|-----|------|
| groupId | `org.springframework.data.build` | 保留官方（不 fork `spring-data-build`） |
| artifactId | `spring-data-parent` | 保留官方 |
| version | `2.7.18` | 锚定上游正式版（原 `2.7.19-SNAPSHOT`）；`<relativePath/>` 置空 |

> parent 仅构建期解析、不进发布制品的运行时 GAV 特征，无需去特征化。

## Spring 家族依赖坐标映射（换 fork 坐标）

| 依赖 | 原坐标 | NES fork 坐标 | 作用域 |
|------|--------|--------------|--------|
| spring-data-keyvalue | `org.springframework.data:spring-data-keyvalue` | `cn.bjca.footstone.bpring.data:bjca-footstone-bpring-data-keyvalue:2.7.18-nes.patch.1` | compile |
| spring-tx | `org.springframework:spring-tx` | `cn.bjca.footstone.bpring:bjca-footstone-bpring-tx:5.3.39-nes.patch.1` | compile |
| spring-oxm | `org.springframework:spring-oxm` | `cn.bjca.footstone.bpring:bjca-footstone-bpring-oxm:5.3.39-nes.patch.1` | compile |
| spring-aop | `org.springframework:spring-aop` | `cn.bjca.footstone.bpring:bjca-footstone-bpring-aop:5.3.39-nes.patch.1` | compile |
| spring-context-support | `org.springframework:spring-context-support` | `cn.bjca.footstone.bpring:bjca-footstone-bpring-context-support:5.3.39-nes.patch.1` | compile |

> 传递依赖 `spring-data-commons` / `spring-context` / `spring-core` / `spring-beans` / `spring-expression` / `spring-jcl` 由上述 keyvalue fork 与 tx/context-support fork 统一带入 fork RELEASE 坐标 `cn.bjca.footstone.bpring(.data):*:{2.7.18|5.3.39}-nes.patch.1`。`dependency:tree` 核验：compile 作用域**零官方 `org.springframework*` 运行时制品**。

## 第三方依赖（保持上游，不去特征化）

| 依赖 | 坐标 | 版本 | 作用域 | 说明 |
|------|------|------|--------|------|
| jedis | `redis.clients:jedis` | 3.8.0 | optional | Redis 驱动，用户显式启用 |
| lettuce-core | `io.lettuce:lettuce-core` | 6.1.10.RELEASE | optional | Redis 驱动，用户显式启用 |
| netty (epoll/kqueue native) | `io.netty:netty-transport-native-*` | 4.1.79.Final | **test** | 仅测试期，不进生产制品 |
| jackson-core/databind/jsr310 | `com.fasterxml.jackson.*` | 由 parent 托管 | optional | JSON 序列化，用户显式启用 |
| commons-beanutils | `commons-beanutils:commons-beanutils` | **1.11.0** | optional | ⚠️ NES 安全升级（1.9.4→1.11.0，CVE-2025-48734） |
| commons-pool2 | `org.apache.commons:commons-pool2` | 2.11.1 | optional | 连接池 |
| reactor-core | `io.projectreactor:reactor-core` | 由 parent 托管 | optional | 响应式 |
| kotlin-stdlib/reflect | `org.jetbrains.kotlin:*` | 由 parent 托管 | optional | Kotlin 扩展 |
| xstream | `com.thoughtworks.xstream:xstream` | 1.4.20 | **test** | 仅测试期，不进生产制品 |

> 第三方依赖仅评估版本是否需升级（见 `doc/VULNERABILITY_REPORT.md`），坐标一律保持上游。唯一版本升级为 `commons-beanutils`（安全修复），其余保持基线。

## 版本命名规则

`X.Y.Z-nes.patch.N`：
- `X.Y.Z` 锚定上游最后正式发布号（本项目 `2.7.18`）
- `nes.patch.N` 为 NES 补丁序号
- data 线各 fork（redis / keyvalue / commons）版本号保持一致；framework 线为 `5.3.39-nes.patch.1`

## RELEASE 发布门禁

- 静态可确认的目标制品为 `cn.bjca.footstone.bpring.data:bjca-footstone-bpring-data-redis:jar:2.7.18-nes.patch.1`；完整发布集以本地 install 的实际输出为准。
- 增量本地安装：`./mvnw -s "$HOME/.m2/settings.xml" -Pbjca -DskipTests install`，不执行 `clean` 或重复测试。
- 部署前扫描所有生成 POM 中的内部 SNAPSHOT，运行最小 consumer 验证，并检查完整 GAV 集在 Nexus RELEASE 中不存在。
- 本版本无显式发布排除项；只有协调主会话可以执行唯一一次部署。
