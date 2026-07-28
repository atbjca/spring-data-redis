# 快速入门 — Spring Data Redis NES Fork

## 1. 前置条件

| 项 | 要求 |
|----|------|
| JDK | **Java 17**（Spring 6.2 基线；当前环境 Corretto `17.0.17-amzn`，`./mvnw -v` 已核验，无需切换） |
| Maven | 项目自带 `./mvnw`（Maven 3.9.x） |
| 私服 | 可访问内网 Nexus（`~/.m2/settings.xml` 已配置镜像 `192.168.131.36:8088/repository/maven-public`） |
| **依赖前置** | 私服 / `~/.m2` 须已存在以下 NES RELEASE：<br>· `cn.bjca.footstone.bpring.data:bjca-footstone-bpring-data-keyvalue:3.5.13-nes.patch.1`<br>· `cn.bjca.footstone.bpring.data:bjca-footstone-bpring-data-commons:3.5.13-nes.patch.1`<br>· `cn.bjca.footstone.bpring:bjca-footstone-bpring-{context,tx,oxm,aop,context-support}:6.2.19-nes.patch.1`（及传递的 core/beans/expression/jcl）<br>· parent `org.springframework.data.build:spring-data-parent:3.5.13`（官方正式版） |

> 若任一 fork 制品缺失，构建将**明确失败**（不回退官方坐标）。请先构建并部署 keyvalue / commons / framework fork。

## 2. 引入依赖

```xml
<dependency>
    <groupId>cn.bjca.footstone.bpring.data</groupId>
    <artifactId>bjca-footstone-bpring-data-redis</artifactId>
    <version>3.5.13-nes.patch.1</version>
</dependency>
```

> Java 代码 `import org.springframework.data.redis.*` **无需改动**，仅 Maven 坐标变化。

## 3. RELEASE 验证

开发阶段已完成安全用例 `2/2`、BeanUtils `3/3`、Lettuce `31/31` 和 Sentinel
集成 `745/745` 验证；全量集群测试因耗时和时序敏感经用户裁决跳过。本次
release-only diff 不含生产或测试源码变化，因此不重复执行 `make build` 或
`make test`。

正式部署前由协调主会话在全局构建槽中单独执行无 `clean` 的增量 install：

```bash
JAVA_HOME=/Users/anan/.sdkman/candidates/java/17.0.17-amzn \
JAVA_TOOL_OPTIONS=-Dfile.encoding=UTF-8 \
MAVEN_OPTS='-Xmx4g -Dfile.encoding=UTF-8' \
./mvnw -Pbjca -DskipTests -Dmaven.test.skip=true install
```

随后必须确认实际 publication 完整集、扫描全部生成 POM 的内部 SNAPSHOT，并执行
离线 RELEASE-only consumer。Nexus RELEASE 地址为
`http://192.168.131.36:8088/repository/releases`，本组件无发布排除项。

## 4. 日常开发 / 测试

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
make -f Makefile.nes deploy            # 开发期发布；正式 RELEASE 由协调主会话控制
make -f Makefile.nes security          # CVE-2026-41719 排序注入安全回归
make -f Makefile.nes redis-up          # 启动 podman 完整 Redis 拓扑（离线 redis:7）
make -f Makefile.nes integration-test  # 起拓扑 → 全量 test → 落拓扑
make -f Makefile.nes redis-down        # 停止并删除拓扑容器
make -f Makefile.nes sca               # 收集依赖供 dependency-check 本地扫描
```

> 集成测试需要真实 Redis 拓扑。本项目提供 podman 单容器完整拓扑脚本 `ci/redis-topo.sh`（standalone 6379 + replica 6380/6381 + auth 6382 + sentinel 26379-26382 + cluster 7379-7382，12 端口 1:1 发布，仅用本地 `redis:7` 镜像，离线），经 `make -f Makefile.nes redis-up` / `redis-down` 调用。

> 发布说明：正式 RELEASE 部署不使用离线模式，只能由协调主会话在确认 Nexus
> 目标版本完全不存在后执行一次。`~/.m2/settings.xml` 必须提供 `id=releases` 的
> server 凭证并与 `distributionManagement` 对齐；已存在或部分存在的 RELEASE
> 不得覆盖或重发。

## 5. 验证安全应对

| CVE | 状态 | 验证方式 |
|-----|------|---------|
| CVE-2026-41719（SpEL 排序注入） | ✅已修复（官方基线 3.5.13 携带） | `make -f Makefile.nes security`（或 `./mvnw -o -Dtest=RedisQueryEngineSortSecurityUnitTests test`） |
| CVE-2025-48734（commons-beanutils 访问控制） | ✅已修复（1.9.4→1.11.0） | `./mvnw -o dependency:tree \| grep commons-beanutils` 应显示 `1.11.0` |
| netty 系列 CVE | ✅已修复（4.1.121→4.1.135） | `./mvnw -o dependency:tree \| grep netty` 应显示 `4.1.135.Final` |

安全用例断言：恶意排序属性名不会被当作可执行 SpEL 求值。详见 [`doc/CVE/`](CVE/) 各文档与 [`doc/VULNERABILITY_REPORT.md`](VULNERABILITY_REPORT.md)。
