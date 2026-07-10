# Netty 系列 CVE — 传递依赖攻击面（已升级修复）

## 基本信息

| 字段 | 值 |
|------|-----|
| **组件** | `io.netty:netty-*`（`buffer`/`codec`/`common`/`handler`/`resolver`/`transport`/`transport-native-unix-common`） |
| **原始版本** | 4.1.121.Final（compile，经 lettuce 6.6.0 传递） |
| **升级后版本** | **4.1.135.Final**（`pom.xml` 属性 `<netty>` + `netty-bom` import 统一托管） |
| **引入路径** | `io.lettuce:lettuce-core:6.6.0.RELEASE`（**optional**）→ netty 传递 |
| **本项目状态** | ✅已修复（用户裁决升级 4.1.121 → 4.1.135，重扫命中清零） |

## 处置概述：升级而非缓解

与兄弟 2.7 fork（EOL、维持上游 netty、判「已缓解」）不同，本项目经**用户裁决**直接升级 netty：

```
netty 4.1.121.Final ──升级──▶ netty 4.1.135.Final
        │                              │
   dependency-check                dependency-check
   命中 36 条 CVE                   命中 1 条（CVE-2026-42582）
        │                              │
        │                         宿主 netty-codec-http3 不在树
        ▼                              ▼
   （原始攻击面）                  ❌不适用（误报，见 CVE-2026-42582.md）
```

**升级后生产树 netty CVE 全部清零 / 不适用。**

## 升级前命中 CVE（dependency-check 12.1.3 本地扫描，36 条）

SCA 对 `netty-*:4.1.121.Final` 命中约 36 条 CVE，CVSS 从 LOW 至 CRITICAL 不等，代表性高危项：

| CVE | CVSS | 类型（简述） |
|-----|:----:|------|
| CVE-2026-45674 | **10.0** | 4.1.135 修复线安全项 |
| CVE-2026-47691 | **10.0** | 4.1.135 修复线安全项 |
| CVE-2026-42581 | **9.8** | 安全修复 |
| CVE-2026-42579 / 42584 | **9.1** | 安全修复 |
| CVE-2026-44249 | **8.1** | 安全修复 |
| CVE-2023-44487 | **7.5** | HTTP/2 Rapid Reset DoS |
| CVE-2022-41881 | **7.5** | HAProxyMessage 解析 OOM |
| CVE-2024-47535 | 5.5 | Windows 环境变量 DoS |
| …（其余 HIGH/MEDIUM/LOW 略） | — | HTTP/1.1、HTTP/2、SMTP、编解码相关 |

> 完整清单见 `dependency-check-report.html`。因整批经「升级至 4.1.135」统一处置，不逐条建独立文件。

## 兼容性验证（升级安全性）

| 验证项 | 结果 |
|--------|------|
| lettuce 6.6.0 基线 netty | `4.1.118.Final`（与 4.1.135 同属 4.1.x minor 线，二进制兼容） |
| lettuce 单元测试 | 升级后 **31/31 绿**，实证运行期兼容 |
| Java 工具链 | Java 17（Corretto 17.0.17），netty 4.1.135 完整支持 |
| 依赖树 | `dependency:tree` 确认 netty 全子模块解析为 `4.1.135.Final` |

## 生产树可达性说明（为何 36 条中多数本就不可达）

即便不升级，命中的高危 CVE 也**绝大多数落在本项目不加载的模块**：

- 命中集中在 **HTTP/1.1、HTTP/2（Rapid Reset）、SMTP、HAProxy、DNS** 等协议编解码器
  （`netty-codec-http` / `http2` / `haproxy` 等）。
- 本项目生产树只含 7 个基础子模块（`buffer`/`codec`/`common`/`handler`/`resolver`/`transport`/
  `transport-native-unix-common`），**不含**任何 HTTP/SMTP/HAProxy codec。
- Redis 客户端走 **RESP 协议**，仅用 netty 的 `transport` + `buffer` + 基础 `codec` 框架。

因此升级是**加固性**处置（消除坐标版本命中、清理 SCA 报告），而非修复某条实际可达的高危路径。

## 应对措施

- **版本升级**（用户裁决）：`pom.xml` 属性 `<netty>` = `4.1.135.Final`，经 `netty-bom` import 统一托管全子模块版本。
- 升级后重扫命中清零；唯一残留 CVE-2026-42582 宿主模块不在树 → ❌不适用（见 `CVE-2026-42582.md`）。
- lettuce 31 单测回归绿，实证兼容。

## 参考链接

- [Netty Security Advisories](https://github.com/netty/netty/security/advisories)
- [CVE-2023-44487 — HTTP/2 Rapid Reset](https://nvd.nist.gov/vuln/detail/CVE-2023-44487)
- 引入方：`io.lettuce:lettuce-core:6.6.0.RELEASE`（optional）
- 残留误报：`doc/CVE/CVE-2026-42582.md`
