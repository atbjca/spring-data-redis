# Local RELEASE verification evidence

Recorded at: `2026-07-28T02:48:48Z`

## Ownership and repository baseline

- Component: `spring-data-redis-3.5`
- Change: `release-3-5-13-nes-patch-1` (`spec-driven`, apply-ready)
- Coordinator lease: `coordinator-wave6-redis-35`, acquired `2026-07-28T02:36:59Z`, expires `2026-07-28T08:36:59Z`
- Branch: `3.5.x-bjca-patch`, tracking `origin/3.5.x-bjca-patch`
- Baseline HEAD before release commit: `841e8bca2e4668f91ba5da8b488b23dc06e43515`
- Toolchain: Amazon Corretto `17.0.17-amzn`, Maven wrapper

Credentials remain exclusively in user-level Maven configuration and were neither read nor recorded.

## Upstream RELEASE gate

All catalog-declared upstreams are `tagged`:

- Framework `6.2.19-nes.patch.1`
- Data Commons `3.5.13-nes.patch.1`
- Data KeyValue `3.5.13-nes.patch.1`

Static preparation evidence: `evidence/static-preparation.md`.

## Serialized incremental install

```bash
JAVA_HOME=/Users/anan/.sdkman/candidates/java/17.0.17-amzn \
JAVA_TOOL_OPTIONS=-Dfile.encoding=UTF-8 \
MAVEN_OPTS='-Xmx4g -Dfile.encoding=UTF-8' \
./mvnw -Pbjca -DskipTests -Dmaven.test.skip=true install
```

- Exit status: success (`0`)
- Maven Total time: `10:58 min`
- Mode: incremental install without `clean`
- Tests: skipped (`-DskipTests -Dmaven.test.skip=true`)
- Concurrency: global build slot held exclusively
- Log: `/tmp/nes-redis35-install.log`

## Confirmed publication set

One GAV: `cn.bjca.footstone.bpring.data:bjca-footstone-bpring-data-redis:3.5.13-nes.patch.1`

- `bjca-footstone-bpring-data-redis-3.5.13-nes.patch.1.pom` (`13411` bytes)
- `bjca-footstone-bpring-data-redis-3.5.13-nes.patch.1.jar` (`2272970` bytes)
- `bjca-footstone-bpring-data-redis-3.5.13-nes.patch.1-sources.jar` (`1115325` bytes)

## Generated POM scan

- `filesScanned`: `1`
- `clean`: `true`
- `findings`: `0`

## Offline local consumer

Consumer: `/tmp/nes-data-redis35-local-consumer/pom.xml`

```bash
mvn -o -f /tmp/nes-data-redis35-local-consumer/pom.xml dependency:tree -Dverbose
```

- Exit status: success (`0`)
- Maven Total time: `01:49 min`
- Resolved Redis / KeyValue / Commons: `3.5.13-nes.patch.1`
- Resolved Framework modules: `6.2.19-nes.patch.1`
- Internal SNAPSHOT dependencies: `0`
