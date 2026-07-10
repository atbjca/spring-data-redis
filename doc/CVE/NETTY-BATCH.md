# Netty 系列 CVE — 传递依赖攻击面（已缓解，不升级）

## 基本信息

| 字段 | 值 |
|------|-----|
| **组件** | `io.netty:netty-*`（`common`/`handler`/`resolver`/`codec`/`transport` 等） |
| **当前版本** | 4.1.82.Final（compile，经 lettuce 传递）；4.1.79.Final（test，epoll/kqueue native） |
| **引入路径** | `io.lettuce:lettuce-core:6.1.10.RELEASE`（**optional**）→ netty 传递；native transport 为 **test** 作用域 |
| **本项目状态** | ⚠️已缓解（用户裁决：不升级，见下方理由） |

## 命中 CVE 清单（dependency-check 12.1.3 本地扫描）

SCA 对 `netty-transport-4.1.82.Final` 与 `netty-transport-classes-epoll-4.1.79.Final` 命中同一批 CVE（约 46 条），CVSS 从 4.0 至 10.0 不等，代表性高危项：

| CVE | CVSS | 类型（简述） |
|-----|:----:|------|
| CVE-2026-45674 | **10.0** | 安全修复（4.1.135 修复线） |
| CVE-2026-47691 | **10.0** | 安全修复 |
| CVE-2026-42581 | **9.8** | 安全修复 |
| CVE-2026-42579 / 42584 | **9.1** | 安全修复 |
| CVE-2026-44249 | **8.1** | 安全修复 |
| CVE-2023-44487 | **7.5** | HTTP/2 Rapid Reset DoS |
| CVE-2022-41881 | **7.5** | HAProxyMessage 解析 OOM |
| CVE-2024-47535 | 5.5 | Windows 环境变量 DoS |
| …（其余 HIGH/MEDIUM/LOW 略） | — | HTTP/1.1、HTTP/2、SMTP、编解码相关 |

> 完整清单见 `dependency-check-report.html`；本文档不逐条建独立文件，因判定与缓解理由对整批一致。

## 判定理由（⚠️已缓解，用户裁决不升级）

1. **optional 不传递**：`lettuce-core` 在本 fork 为 `<optional>true</optional>`，netty 随其传递。下游工程若不显式启用 Lettuce 驱动，netty **根本不进入运行时 classpath**；启用者亦自行掌控 netty 版本收敛。
2. **受影响协议 codec 不在 Redis 链路触发**：命中的高危 CVE 绝大多数集中在 **HTTP/1.1、HTTP/2（Rapid Reset）、SMTP、HAProxy、DNS** 等**协议编解码器**。Redis 客户端（Lettuce）走的是 **RESP 协议**，仅使用 netty 的 `transport` + `buffer` + 基础 `codec` 框架，**不加载** `HttpServerCodec`/`Http2FrameCodec`/`SmtpRequestEncoder` 等受影响处理器 → 受影响代码路径不可达。
3. **native transport 仅测试期**：`netty-transport-native-epoll/kqueue`（4.1.79）为 **test** 作用域，不进生产制品。
4. **不升级的约束**：netty 4.1.135 属大跨度升级，且 netty 坐标非本 fork 去特征化范围（第三方保持上游）。贸然拉升可能与下游既有 netty 版本冲突。综合可达性极低 + optional 非传递，用户裁决**维持上游 4.1.82，标记已缓解**。

## 应对措施

- **不修改版本**（保持上游 4.1.82.Final / 4.1.79.Final）。
- 文档化风险与缓解：下游若在**公网暴露的 HTTP/代理**场景复用同一 netty，应自行升级；本项目 Redis 用途下受影响面不可达。
- 后续如上游 lettuce 收敛更高 netty 版本，随之自然升级。

## 参考链接

- [Netty Security Advisories](https://github.com/netty/netty/security/advisories)
- [CVE-2023-44487 — HTTP/2 Rapid Reset](https://nvd.nist.gov/vuln/detail/CVE-2023-44487)
- 引入方：`io.lettuce:lettuce-core:6.1.10.RELEASE`（optional）
