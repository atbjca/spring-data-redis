## Why

`spring-data-redis-3.5` currently targets `3.5.13-nes.patch.1` but does not yet have a complete, immutable, and independently auditable RELEASE lifecycle. The release must survive session loss, preserve unrelated work, and publish metadata that references only approved internal RELEASE dependencies.

## What Changes

- Freeze and inventory the `spring-data-redis-3.5` worktree before release edits.
- Create RELEASE metadata for `3.5.13-nes.patch.1` and replace all internal SNAPSHOT references with approved RELEASE versions.
- Audit and reuse qualifying development build/test evidence under the approved release-only-diff exception, then run incremental local publication, generated-POM scan, and consumer verification.
- Form a dedicated release commit containing component release documentation and no unrelated changes.
- Verify every discovered target GAV is absent from Nexus RELEASE before the coordinator-authorized deploy.
- Download and verify published POM/binary assets and checksums from Nexus, then run RELEASE-only consumption.
- Create annotated tag `v3.5.13-nes.patch.1` on the exact release commit only after Nexus verification.
- Record Git, Nexus, documentation, and manifest evidence before archiving this change.

## Capabilities

### New Capabilities

- `component-release-spring-data-redis-3.5`: Release `spring-data-redis-3.5` `3.5.13-nes.patch.1` with reproducible local gates, immutable Nexus publication, exact Git tagging, documentation, and archive evidence.

### Modified Capabilities

- `gav-renaming`: Promote the component and all internal Data/Framework dependencies from development SNAPSHOTs to approved RELEASEs.
- `nexus-config`: Route the target version to immutable Nexus RELEASE publication and use serialized no-clean Maven commands.
- `cve-documentation`: Present the released component and internal dependency versions in the active vulnerability report.

## Impact

- **Repository:** `spring-data-redis-3.5`
- **Release version:** `3.5.13-nes.patch.1`
- **Representative GAVs:** `cn.bjca.footstone.bpring.data:bjca-footstone-bpring-data-redis:3.5.13-nes.patch.1`
- **Internal RELEASE dependencies:** `spring-framework-6.2`, `spring-data-commons-3.5`, `spring-data-keyvalue-3.5`
- **Explicit exclusions:** none
- **Release documentation:** `README.adoc`, `doc/QUICK_START.md`, `doc/USER_MANUAL.md`, `doc/GAV_MAPPING.md`, `doc/REQUIREMENTS.md`, `doc/VULNERABILITY_REPORT.md`, `doc/CVE/CVE-2026-41719.md`
- **External systems:** Nexus RELEASE and the repository's configured `origin`
- **Credentials:** Remain exclusively in user-level Gradle/Maven configuration and are never copied into this change or Git
- **Approved verification exception:** Reuse committed targeted and integration verification when the release-only diff contains no production/test source changes; the coordinating main session must still run the recorded incremental local install serially
