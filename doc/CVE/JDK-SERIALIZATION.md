# JdkSerializationRedisSerializer — 反序列化风险（已缓解，非默认）

## 基本信息

| 字段 | 值 |
|------|-----|
| **组件** | `org.springframework.data.redis.serializer.JdkSerializationRedisSerializer`（本体类） |
| **风险类型** | 不可信数据 Java 反序列化（CWE-502 Deserialization of Untrusted Data） |
| **独立 CVE** | 无（属通用 Java 序列化风险模式，非本项目专属 CVE） |
| **本项目状态** | ⚠️已缓解（非默认序列化器 + 需显式配置 + 使用指引） |

## 风险描述

`JdkSerializationRedisSerializer` 基于 JDK 原生 `ObjectInputStream` 反序列化。若 Redis 中的 value 可被攻击者写入（如共享/未鉴权 Redis 实例、或 value 源自不可信上游），反序列化恶意字节流在存在 gadget chain 的 classpath 下可能触发任意代码执行——这是 Java 原生序列化的**通用风险**，非 Spring Data Redis 独有缺陷。

## 判定理由（⚠️已缓解）

1. **非默认序列化器**：`RedisTemplate` 默认对 key/value 的行为需用户显式配置序列化器；`StringRedisTemplate` 用 `StringRedisSerializer`。JDK 序列化**仅在用户显式设置** `setDefaultSerializer(new JdkSerializationRedisSerializer())` 或未配置而回退时生效。
2. **信任边界**：Redis 通常部署在应用内网信任域，value 由应用自身写入。风险仅在 **Redis 实例被攻破 / 多租户未隔离 / value 源自外部** 时成立。
3. **无独立 CVE**：不构成本项目可登记的 CVE 条目，作为**安全使用指引**登记缓解。

## 缓解与使用建议（不改代码）

- **优先改用非 Java 序列化器**：`GenericJackson2JsonRedisSerializer`（JSON）、`StringRedisSerializer`、或 Protobuf/自定义二进制序列化器，从根本上消除反序列化 gadget 面。
- 若必须用 JDK 序列化：
  - 确保 Redis 实例**强鉴权 + 网络隔离**，value 写入受控；
  - 收敛 classpath，避免引入已知 gadget 库；
  - 考虑 JVM 层 `ObjectInputFilter`（JEP 290，Java 8u121+ 支持 `-Djdk.serialFilter`）对反序列化类做白名单。

## 参考链接

- [Spring Data Redis Reference — Serializers](https://docs.spring.io/spring-data/redis/docs/2.7.x/reference/html/#redis:serializer)
- [CWE-502: Deserialization of Untrusted Data](https://cwe.mitre.org/data/definitions/502.html)
- [JEP 290: Filter Incoming Serialization Data](https://openjdk.org/jeps/290)
