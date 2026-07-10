# 快速入门 — Spring Data Redis NES Fork

## 1. 前置条件

| 项 | 要求 |
|----|------|
| JDK | **Java 17**（Spring 6.2 基线；当前环境 Corretto `17.0.17-amzn`，`./mvnw -v` 已核验，无需切换） |
| Maven | 项目自带 `./mvnw`（Maven 3.9.x） |
| 私服 | 可访问内网 Nexus（`~/.m2/settings.xml` 已配置镜像 `192.168.131.36:8088/repository/maven-public`） |
| **依赖前置** | 私服 / `~/.m2` 须已存在以下 NES fork 制品：<br>· `cn.bjca.footstone.bpring.data:bjca-footstone-bpring-data-keyvalue:3.5.13-nes.patch.1-SNAPSHOT`<br>· `cn.bjca.footstone.bpring.data:bjca-footstone-bpring-data-commons:3.5.13-nes.patch.1-SNAPSHOT`<br>· `cn.bjca.footstone.bpring:bjca-footstone-bpring-{context,tx,oxm,aop,context-support}:6.2.19-nes.patch.1-SNAPSHOT`（及传递的 core/beans/expression/jcl）<br>· parent `org.springframework.data.build:spring-data-parent:3.5.13`（官方正式版） |

> 若任一 fork 制品缺失，构建将**明确失败**（不回退官方坐标）。请先构建并部署 keyvalue / commons / framework fork。

## 2. 引入依赖

```xml
<dependency>
    <groupId>cn.bjca.footstone.bpring.data</groupId>
    <artifactId>bjca-footstone-bpring-data-redis</artifactId>
    <version>3.5.13-nes.patch.1-SNAPSHOT</version>
</dependency>
```

> Java 代码 `import org.springframework.data.redis.*` **无需改动**，仅 Maven 坐标变化。

## 3. 构建 / 测试

```bash
# 本项目基线 Java 17，当前环境已就绪，无需 sdk 切换
./mvnw -v   # 确认 Java 17

# 构建 + 单元测试（走内网私服，离线）
./mvnw -s ~/.m2/settings.xml -o clean test

# 安装到本地仓库
./mvnw -s ~/.m2/settings.xml -o -DskipTests install
```

或使用 `Makefile.nes` 快捷命令（上游 `Makefile` 保留原样，NES 命令独立承载于 `Makefile.nes`）：

```bash
make -f Makefile.nes unit-test         # 构建并跑单元测试（不需 Redis）
make -f Makefile.nes install           # 安装到本地仓库
make -f Makefile.nes deploy            # 发布到私服 snapshot（需联网推 Nexus，不走 -o 离线）
make -f Makefile.nes security          # CVE-2026-41719 排序注入安全回归
make -f Makefile.nes redis-up          # 启动 podman 完整 Redis 拓扑（离线 redis:7）
make -f Makefile.nes integration-test  # 起拓扑 → 全量 test → 落拓扑
make -f Makefile.nes redis-down        # 停止并删除拓扑容器
make -f Makefile.nes sca               # 收集依赖供 dependency-check 本地扫描
```

> 集成测试需要真实 Redis 拓扑。本项目提供 podman 单容器完整拓扑脚本 `ci/redis-topo.sh`（standalone 6379 + replica 6380/6381 + auth 6382 + sentinel 26379-26382 + cluster 7379-7382，12 端口 1:1 发布，仅用本地 `redis:7` 镜像，离线），经 `make -f Makefile.nes redis-up` / `redis-down` 调用。

> ⚠️ 发布说明：`deploy` 目标**不带 `-o`**——离线模式下 Maven 会拒绝向远程 Nexus 推送（`Cannot deploy artifacts when Maven is in offline mode`）。依赖解析仍由 `~/.m2/settings.xml` 的内网 Nexus 镜像承载（快、不触公网），仅推送一步联网。发布前须确认：① `~/.m2/settings.xml` 含 `id=snapshots`（及正式发版时的 `releases`）的 `<server>` 凭证（与 pom `distributionManagement` 对齐）；② 可连通 `192.168.131.36:8088`。`-SNAPSHOT` 版本走 `snapshotRepository`。

## 4. 验证安全应对

| CVE | 状态 | 验证方式 |
|-----|------|---------|
| CVE-2026-41719（SpEL 排序注入） | ✅已修复（官方基线 3.5.13 携带） | `make -f Makefile.nes security`（或 `./mvnw -o -Dtest=RedisQueryEngineSortSecurityUnitTests test`） |
| CVE-2025-48734（commons-beanutils 访问控制） | ✅已修复（1.9.4→1.11.0） | `./mvnw -o dependency:tree \| grep commons-beanutils` 应显示 `1.11.0` |
| netty 系列 CVE | ✅已修复（4.1.121→4.1.135） | `./mvnw -o dependency:tree \| grep netty` 应显示 `4.1.135.Final` |

安全用例断言：恶意排序属性名不会被当作可执行 SpEL 求值。详见 [`doc/CVE/`](CVE/) 各文档与 [`doc/VULNERABILITY_REPORT.md`](VULNERABILITY_REPORT.md)。
