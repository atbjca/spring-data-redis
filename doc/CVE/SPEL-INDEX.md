# SpelIndexResolver — SpEL 二级索引求值（免疫）

## 基本信息

| 字段 | 值 |
|------|-----|
| **组件** | `org.springframework.data.redis.core.convert.SpelIndexResolver`（本体类） |
| **风险类型** | SpEL 表达式求值上下文（CWE-917 关联面） |
| **独立 CVE** | 无 |
| **本项目状态** | ⬜免疫（表达式来源为开发期可信配置，非外部输入） |

## 背景

`SpelIndexResolver.java:100` 使用 `StandardEvaluationContext`（允许方法/构造器/`T()` 引用）对
二级索引表达式求值。表面上与 CVE-2026-41719（排序链路）同为「SpEL + StandardEvaluationContext」，
需澄清为何此处判**免疫**而排序链路曾是漏洞。

## 关键区别：表达式的**来源**决定是否可注入

```
CVE-2026-41719（排序）        SpelIndexResolver（二级索引）
─────────────────────        ────────────────────────────
表达式 = 排序"属性名"          表达式 = @Indexed(expression=...)
      ▲                              ▲
  来自 Sort 参数                 来自开发期注解 / 编程式 IndexDefinition
  可被外部请求影响              编译期固定，非外部可控
      ▼                              ▼
   可注入 → 漏洞                不可注入 → 免疫
```

`SpelIndexResolver` 求值的表达式源自 `SpelIndexDefinition(keyspace, expression, indexName)`——
该 `expression` 来自 `@Indexed`/`@GeoIndexed` 注解或编程式索引配置，是**开发期编写、编译期固定**的
可信配置，**不接受外部请求输入**。求值时的 rootObject 仅为被索引的实体数据（只读取，不改变表达式本身）。

因此即使使用 `StandardEvaluationContext`，攻击者也**无法注入**自己的表达式——注入面不存在。

## 判定理由（⬜免疫）

1. **输入源可信**：索引表达式来自开发期注解/编程式配置，非外部可控输入。
2. **官方 3.5 未改该行为**：官方基线 `SpelIndexResolver` 求值上下文与本项目一致，未视其为漏洞点，
   未发布针对性修复 → 本项目对齐官方，判免疫。
3. **无独立 CVE 编号**。

## 前提条件（免疫成立的边界）

免疫结论**成立的前提**是：应用不将**外部不可信输入**用作 `@Indexed` 索引表达式来源
（正常用法中索引表达式恒为开发期固定配置）。若某应用异常地把用户输入拼成索引表达式，则该应用需自行
收敛输入——这已超出 Spring Data Redis 组件的责任边界。

## 应对措施

- **无需改代码**：对齐官方 3.5 行为；文档写明「输入源可信」前提备查。

## 参考链接

- [CWE-917: Expression Language Injection](https://cwe.mitre.org/data/definitions/917.html)
- 对比项：`doc/CVE/CVE-2026-41719.md`（排序链路，表达式来自外部 → 曾为漏洞，已修复）
