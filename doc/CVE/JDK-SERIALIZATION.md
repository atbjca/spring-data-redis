# JdkSerializationRedisSerializer — 反序列化风险（已缓解，RedisTemplate 默认序列化器）

## 基本信息

| 字段 | 值 |
|------|-----|
| **组件** | `org.springframework.data.redis.serializer.JdkSerializationRedisSerializer`（本体类） |
| **风险类型** | 不可信数据 Java 反序列化（CWE-502 Deserialization of Untrusted Data） |
| **独立 CVE** | 无（属通用 Java 序列化风险模式，非本项目专属 CVE） |
| **本项目状态** | ⚠️已缓解（不改代码 + 强制安全使用指引） |

## 风险描述

`JdkSerializationRedisSerializer` 基于 JDK 原生序列化：序列化用 spring-core `SerializingConverter`
（`DefaultSerializer`），反序列化用 `DeserializingConverter`（`DefaultDeserializer` → `ObjectInputStream`），
**无类型白名单**。若 Redis 中的 value 可被攻击者写入（如共享/未鉴权 Redis 实例、或 value 源自不可信上游），
反序列化恶意字节流在存在 gadget chain 的 classpath 下可能触发任意代码执行——这是 Java 原生序列化的
**通用风险**，非 Spring Data Redis 独有缺陷。

## 重要修正：它是 RedisTemplate 的**默认**序列化器

> 兄弟 2.7 fork 早期文档曾表述为「非默认序列化器」。经**源码级复核**，此表述在 3.5 线（及 2.7 线）
> 均**不准确**，本项目予以修正：

`RedisTemplate.afterPropertiesSet()`（`src/main/java/.../core/RedisTemplate.java:137-139`）：

```java
if (defaultSerializer == null) {
    defaultSerializer = new JdkSerializationRedisSerializer(
            classLoader != null ? classLoader : this.getClass().getClassLoader());
}
```

即：**用户未显式配置序列化器时，`RedisTemplate` 默认就 `new JdkSerializationRedisSerializer()`**
并用于 key/value/hashKey/hashValue。因此这是「默认即启用」的路径，不是「需显式开启才有风险」。
（注：`StringRedisTemplate` 例外，其默认用 `StringRedisSerializer`。）

## 判定理由（⚠️已缓解）

1. **无独立 CVE**：不构成本项目可登记的 CVE 编号条目，属通用 Java 序列化风险模式。
2. **风险以「数据源不可信」为前提**：Redis 通常部署在应用内网信任域，value 由应用自身写入。
   风险仅在 **Redis 实例被攻破 / 多租户未隔离 / value 源自外部** 时成立。
3. **不改代码**：改默认序列化器属破坏性 API 行为变更（影响所有依赖默认行为的下游），
   官方 3.5 亦保持该默认。故不改码，靠**强制安全使用指引**缓解。
4. **spring-core 侧修复归属**：`DeserializingConverter` / `DefaultDeserializer` 自身的任何安全增强
   属 spring-core，归 `spring-framework-5.3`/`6.2` framework fork 承载，不在本项目重复登记。

## 缓解与使用建议（强制安全指引，不改代码）

- **优先改用非 Java 序列化器**（推荐）：`GenericJackson2JsonRedisSerializer`（JSON）、
  `StringRedisSerializer`、或 Protobuf/自定义二进制序列化器，从根本上消除反序列化 gadget 面。
  显式配置示例：

  ```java
  RedisTemplate<String, Object> template = new RedisTemplate<>();
  template.setConnectionFactory(connectionFactory);
  template.setDefaultSerializer(new GenericJackson2JsonRedisSerializer()); // 覆盖 JDK 默认
  template.afterPropertiesSet();
  ```

- 若**必须**用 JDK 序列化：
  - 确保 Redis 实例**强鉴权 + 网络隔离**，value 写入受控；
  - 收敛 classpath，避免引入已知 gadget 库；
  - 启用 JVM 层 `ObjectInputFilter`（JEP 290，`-Djdk.serialFilter=...`）对反序列化类做白名单。

## 参考链接

- [Spring Data Redis Reference — Serializers](https://docs.spring.io/spring-data/redis/reference/redis/template.html)
- [CWE-502: Deserialization of Untrusted Data](https://cwe.mitre.org/data/definitions/502.html)
- [JEP 290: Filter Incoming Serialization Data](https://openjdk.org/jeps/290)
