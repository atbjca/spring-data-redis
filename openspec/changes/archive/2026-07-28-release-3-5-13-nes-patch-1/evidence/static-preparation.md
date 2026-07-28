# Static RELEASE preparation evidence

Recorded at: `2026-07-27T12:18:50Z`

## Ownership and repository baseline

- Component: `spring-data-redis-3.5`
- Change: `release-3-5-13-nes-patch-1` (`spec-driven`, apply-ready)
- Coordinator lease: `coordinator-wave6-redis-35`, acquired `2026-07-27T12:11:15Z`, expires `2026-07-27T18:11:15Z`
- Assigned writer: `wave4-commons-27`, acting under the coordinator lease
- Active-session check: no other session is assigned to or writing `spring-data-redis-3.5`
- Branch: `3.5.x-bjca-patch`, tracking `origin/3.5.x-bjca-patch`
- Baseline HEAD: `841e8bca2e4668f91ba5da8b488b23dc06e43515`
- `origin` fetch/push: `https://github.com/atbjca/spring-data-redis.git`
- `gitlab` fetch/push: `git@192.168.131.1:NES/spring-data-redis.git`
- Initial tracked modifications: none
- Initial untracked content: `openspec/changes/release-3-5-13-nes-patch-1/`
- Preserved ignored paths: `.claude/`, `.mvn/.develocity/`, `target/`

Credentials remain exclusively in user-level Maven configuration and were neither read nor recorded.

## Toolchain and target

- Verification JDK: Amazon Corretto `17.0.17`
- Project bytecode baseline: Java 17
- Maven wrapper distribution: `3.9.16`
- Original component version: `3.5.13-nes.patch.1-SNAPSHOT`
- RELEASE version: `3.5.13-nes.patch.1`
- Representative GAV: `cn.bjca.footstone.bpring.data:bjca-footstone-bpring-data-redis:jar:3.5.13-nes.patch.1`
- Explicit exclusions: none

## Upstream RELEASE gate

All catalog-declared upstreams are `tagged`, which is later than `nexus-verified`:

- Framework `6.2.19-nes.patch.1`: release commit `b2bb78eb3c6571aa17d1c1a52e6f258d4b768acb`, tag `v6.2.19-nes.patch.1`, Nexus POM/JAR and RELEASE-only consumer evidence recorded.
- Data Commons `3.5.13-nes.patch.1`: release commit `837175de73a34f0017b779ad3ae551b6906460ca`, tag `v3.5.13-nes.patch.1`, remote POM/JAR checksums and RELEASE-only consumer evidence recorded.
- Data KeyValue `3.5.13-nes.patch.1`: release commit `193d8eb654845495ff714138d63e67b0cc3f0025`, tag `v3.5.13-nes.patch.1`, remote POM/JAR checksums and RELEASE-only consumer evidence recorded.

The component POM now uses RELEASE properties for Data KeyValue, Data Commons, and Framework. All direct internal dependencies are versioned through those properties; no internal dependency, parent, BOM, or plugin version in `pom.xml` ends in `-SNAPSHOT`. The external parent remains `org.springframework.data.build:spring-data-parent:3.5.13` RELEASE.

## Reused development verification

The release reuses the archived `2026-07-10-nes-patch-2026` evidence:

- security regression: 2/2 passing;
- BeanUtils regression: 3/3 passing;
- Lettuce compatibility: 31/31 passing;
- Sentinel integration: 745/745 passing after the approved Redis 7 ACL test-topology correction;
- development `clean install -DskipTests`: successful.

The archived change explicitly records that the 10+ minute, cluster-timing-sensitive full comparison was skipped by operator decision. Existing `target/surefire-reports` include failures from topology-dependent attempts and are not represented as a clean full-suite result.

The evidence commit is the current baseline HEAD. This RELEASE preparation changes no production source, test source, Makefile, or executable build logic. Therefore build/test commands are not repeated under the operator-approved release-only-diff exception. Any later production or test source change invalidates this exception.

## Publication hypothesis and remaining gates

Static inspection shows a single Maven project with default `jar` packaging and no modules. The parent attaches sources, so the expected one-GAV publication contains:

- `bjca-footstone-bpring-data-redis-3.5.13-nes.patch.1.pom`
- `bjca-footstone-bpring-data-redis-3.5.13-nes.patch.1.jar`
- `bjca-footstone-bpring-data-redis-3.5.13-nes.patch.1-sources.jar`

This remains a hypothesis until local install. The coordinating main session should run the following command alone in the global build slot:

```bash
JAVA_HOME=/Users/anan/.sdkman/candidates/java/17.0.17-amzn \
JAVA_TOOL_OPTIONS=-Dfile.encoding=UTF-8 \
MAVEN_OPTS='-Xmx4g -Dfile.encoding=UTF-8' \
./mvnw -Pbjca -DskipTests -Dmaven.test.skip=true install
```

The command intentionally omits `clean`, build/test duplication, and test compilation. After success, inventory the complete local publication set, scan every generated POM for internal SNAPSHOT versions, and run an offline local RELEASE consumer. Do not create a release commit or deploy until those gates and the central `locally-verified` transition pass.
