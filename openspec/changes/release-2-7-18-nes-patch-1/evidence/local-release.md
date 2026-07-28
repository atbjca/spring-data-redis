# Local RELEASE verification evidence

Recorded at: `2026-07-28T02:34:40Z`

## Ownership and repository baseline

- Component: `spring-data-redis-2.7`
- Change: `release-2-7-18-nes-patch-1` (`spec-driven`, apply-ready)
- Coordinator lease: `coordinator-wave6-redis-27`, acquired `2026-07-28T02:13:13Z`, expires `2026-07-28T08:13:13Z`
- Branch: `2.7.x-bjca-patch`, tracking `origin/2.7.x-bjca-patch`
- Baseline HEAD before release commit: `c0ddcfc04` (NES fork delivery commit)
- `origin` fetch/push: GitHub `atbjca/spring-data-redis`
- Toolchain: JDK Amazon Corretto / Tencent Kona `8.0.482-kona`, Maven wrapper

Credentials remain exclusively in user-level Maven configuration and were neither read nor recorded.

## Upstream RELEASE gate

All catalog-declared upstreams are `tagged` (later than `nexus-verified`):

- Framework `5.3.39-nes.patch.1`
- Data Commons `2.7.18-nes.patch.1`
- Data KeyValue `2.7.18-nes.patch.1`

Component `pom.xml` uses RELEASE properties for KeyValue and Framework. No internal `cn.bjca.footstone` dependency, parent, BOM, or plugin version ends in `-SNAPSHOT`.

## Reused development verification

Release preparation changes production/test source, Makefile executable logic, and build scripts only in documentation/help text (`Makefile.nes` deploy help wording). Existing development validation under the archived `nes-patch-2026` baseline remains applicable under the operator-approved release-only-diff exception. `make build` / `make test` were not repeated.

## Serialized incremental install

The coordinating main session ran this command alone in the global build slot:

```bash
JAVA_HOME=/Users/anan/.sdkman/candidates/java/8.0.482-kona \
JAVA_TOOL_OPTIONS=-Dfile.encoding=UTF-8 \
MAVEN_OPTS='-Xmx4g -Dfile.encoding=UTF-8' \
./mvnw -Pbjca -DskipTests -Dmaven.test.skip=true install
```

- Exit status: success (`0`)
- Maven Total time: `01:27 min`
- Mode: incremental install without `clean`
- Tests: skipped (`-DskipTests -Dmaven.test.skip=true`)
- Concurrency: no other Maven, Gradle, Make, consumer, or deploy command ran concurrently
- Log: `/tmp/nes-redis27-install.log`

## Confirmed publication set

One GAV:

`cn.bjca.footstone.bpring.data:bjca-footstone-bpring-data-redis:2.7.18-nes.patch.1`

Local version directory assets:

- `bjca-footstone-bpring-data-redis-2.7.18-nes.patch.1.pom` (`10437` bytes)
- `bjca-footstone-bpring-data-redis-2.7.18-nes.patch.1.jar` (`2144362` bytes)
- `bjca-footstone-bpring-data-redis-2.7.18-nes.patch.1-sources.jar` (`1104009` bytes)

## Generated POM scan

```text
./scripts/nes-release scan-poms --path <local-pom> --json
```

- `filesScanned`: `1`
- `clean`: `true`
- `findings`: `0`

## Offline local consumer

Consumer project: `/tmp/nes-data-redis27-local-consumer/pom.xml`

```bash
mvn -o -f /tmp/nes-data-redis27-local-consumer/pom.xml dependency:tree -Dverbose
```

- Exit status: success (`0`)
- Maven Total time: `4.332 s`
- Resolved Redis / KeyValue / Commons: `2.7.18-nes.patch.1`
- Resolved Framework modules: `5.3.39-nes.patch.1`
- Internal SNAPSHOT dependencies: `0`
