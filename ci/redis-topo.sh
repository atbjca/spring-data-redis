#!/usr/bin/env bash
# =============================================================================
# Redis 完整测试拓扑 — podman 单容器复刻上游 Makefile 拓扑（离线，本地 redis:7 镜像）
# =============================================================================
# 复刻上游 `make start` 的全部实例，端口 1:1 发布到宿主，供集成测试连接：
#   standalone 主      6379
#   replica            6380 / 6381（slaveof 6379）
#   auth 节点          6382（requirepass foobared，user spring/data）
#   sentinel           26379 / 26380 / 26381（monitor mymaster 6379）
#   sentinel(auth)     26382（monitor 6382，auth-pass foobared）
#   cluster            7379 / 7380 / 7381 / 7382（7382 为副本）
# 容器内所有实例 bind 0.0.0.0；宿主经 -p 端口直连。镜像仅用本地 redis:7，不联网拉取。
#
# 用法：
#   ci/redis-topo.sh up     启动拓扑（幂等：先清理同名容器）
#   ci/redis-topo.sh down   停止并删除容器
# =============================================================================
set -euo pipefail

CONTAINER=nes-redis-topo
IMAGE=docker.io/library/redis:7

# 容器内初始化脚本：生成各实例配置并逐一后台启动，最后 tail 阻塞保活
read -r -d '' INIT <<'INNER' || true
set -e
WORK=/redis-topo
mkdir -p $WORK
cd $WORK

# --- standalone 主 6379 ---
cat > redis-6379.conf <<EOF
port 6379
daemonize yes
protected-mode no
bind 0.0.0.0
notify-keyspace-events Ex
pidfile $WORK/redis-6379.pid
logfile $WORK/redis-6379.log
save ""
EOF

# --- replica 6380 / 6381（slaveof 6379）---
for p in 6380 6381; do
cat > redis-$p.conf <<EOF
port $p
daemonize yes
protected-mode no
bind 0.0.0.0
notify-keyspace-events Ex
pidfile $WORK/redis-$p.pid
logfile $WORK/redis-$p.log
save ""
replicaof 127.0.0.1 6379
EOF
done

# --- auth 节点 6382（user: spring/data，默认口令 foobared）---
cat > redis-6382.conf <<EOF
port 6382
daemonize yes
protected-mode no
bind 0.0.0.0
notify-keyspace-events Ex
pidfile $WORK/redis-6382.pid
logfile $WORK/redis-6382.log
requirepass foobared
# Redis 7 起 acl-pubsub-default 默认 resetchannels（严格），须显式授频道权限 &*，
# 否则 JedisSentinelPool 订阅 __sentinel__:hello 报 NOPERM 并无限重试（构建挂死）。
user default on #1b58ee375b42e41f0e48ef2ff27d10a5b1f6924a9acdcdba7cae868e7adce6bf ~* &* +@all
user spring on #3a6eb0790f39ac87c94f3856b2dd2c5d110e6811602261a9a923d3bb23adc8b7 &* +@all
save ""
EOF

# --- sentinel 26379 / 26380 / 26381（monitor mymaster 6379）---
for p in 26379 26380 26381; do
cat > sentinel-$p.conf <<EOF
port $p
daemonize yes
protected-mode no
bind 0.0.0.0
pidfile $WORK/sentinel-$p.pid
logfile $WORK/sentinel-$p.log
save ""
sentinel monitor mymaster 127.0.0.1 6379 2
EOF
done

# --- sentinel(auth) 26382（monitor 6382）---
cat > sentinel-26382.conf <<EOF
port 26382
daemonize yes
protected-mode no
bind 0.0.0.0
pidfile $WORK/sentinel-26382.pid
logfile $WORK/sentinel-26382.log
save ""
requirepass foobared
# 同 6382：Redis 7 严格频道默认下，sentinel 客户端订阅 hello 频道须显式 &* 授权
user default on #1b58ee375b42e41f0e48ef2ff27d10a5b1f6924a9acdcdba7cae868e7adce6bf ~* &* +@all
user spring on #3a6eb0790f39ac87c94f3856b2dd2c5d110e6811602261a9a923d3bb23adc8b7 &* +@all
sentinel monitor mymaster 127.0.0.1 6382 2
sentinel auth-pass mymaster foobared
EOF

# --- cluster 7379 / 7380 / 7381 / 7382 ---
for p in 7379 7380 7381 7382; do
cat > cluster-$p.conf <<EOF
port $p
protected-mode no
bind 0.0.0.0
cluster-enabled yes
cluster-config-file $WORK/nodes-$p.conf
cluster-node-timeout 5000
pidfile $WORK/cluster-$p.pid
logfile $WORK/cluster-$p.log
save ""
EOF
done

# 启动 standalone + replica + auth
for p in 6379 6380 6381 6382; do redis-server $WORK/redis-$p.conf; done
sleep 1
# 启动 sentinel
for p in 26379 26380 26381 26382; do redis-server $WORK/sentinel-$p.conf --sentinel; done
# 启动 cluster 节点（前台 & 后台）
for p in 7379 7380 7381 7382; do redis-server $WORK/cluster-$p.conf & done
sleep 2

# cluster meet + 7382 作为 7379 副本
for p in 7380 7381 7382; do redis-cli -p $p cluster meet 127.0.0.1 7379; done
sleep 2
MYID=$(redis-cli -p 7379 cluster myid)
redis-cli -p 7382 cluster replicate $MYID || true
# 分配 slots（7379/7380/7381 三主）
redis-cli -p 7379 cluster addslots $(seq 0 5460) >/dev/null
redis-cli -p 7380 cluster addslots $(seq 5461 10922) >/dev/null
redis-cli -p 7381 cluster addslots $(seq 10923 16383) >/dev/null
sleep 2

echo "=== NES Redis 拓扑就绪：standalone/replica/auth/sentinel/cluster ==="
redis-cli -p 6379 ping
# 保活容器
tail -f $WORK/redis-6379.log
INNER

case "${1:-}" in
  up)
    podman rm -f "$CONTAINER" >/dev/null 2>&1 || true
    podman run -d --name "$CONTAINER" \
      -p 6379:6379 -p 6380:6380 -p 6381:6381 -p 6382:6382 \
      -p 26379:26379 -p 26380:26380 -p 26381:26381 -p 26382:26382 \
      -p 7379:7379 -p 7380:7380 -p 7381:7381 -p 7382:7382 \
      "$IMAGE" bash -c "$INIT"
    echo "拓扑容器 $CONTAINER 已启动，等待就绪 ..."
    sleep 12
    podman logs "$CONTAINER" 2>&1 | tail -8
    ;;
  down)
    podman rm -f "$CONTAINER" >/dev/null 2>&1 || true
    echo "拓扑容器 $CONTAINER 已停止并删除。"
    ;;
  *)
    echo "用法: $0 {up|down}" >&2
    exit 2
    ;;
esac
