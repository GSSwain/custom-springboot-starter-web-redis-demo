# custom-springboot-starter-web-redis-demo

Standalone external consumer application demonstrating **single-version** usage of [`gsswain-springboot-starters`](https://github.com/GSSwain/gsswain-springboot-starters) with **`springboot-starter-web`** and **`springboot-starter-redis`**.

## Highlights

- **Single version in `build.gradle.kts`:** Only `id("io.github.gsswain.starters.spring-boot-app") version "4.2.0.9.20261202"` declares a version. Zero versions on `springboot-starter-web`, `springboot-starter-redis`, `springboot-starter-web-test`, `springboot-starter-redis-test`, or Protobuf (`springboot-starter-core`, `springboot-starters-bom`, and `com.google.protobuf` when `src/main/proto` is present are wired automatically).
- **Zero exposed version catalog:** Consumers never import or know about the monorepo's internal `libs.versions.toml`.
- **Out-of-the-box defaults:** HTTP/2 (`h2c`), dual JSON (Jackson 3) + binary Protocol Buffers (`application/x-protobuf`), RFC 7807 `ProblemDetail`, GCP Cloud Logging JSON, OpenTelemetry W3C tracing, Virtual Threads, Lettuce Redis with Jackson 3 serialization, and zero-boilerplate Testcontainers (`@WebIntegrationTest` + `@EnableRedisTest`).
- **Enforced quality gates:** Spotless, JUnit 6 unit tests, ArchUnit (`CoreArchRules`), Testcontainers `integrationTest`, JaCoCo (`>=80%` line / `>=70%` branch), PITest (`>=60%` mutation), CycloneDX SBOM, and Trivy vulnerability scanning.
- **Security-Driven Auto-Upgrade Workflow (`.github/workflows/security-starter-upgrade.yml`):** Subscribes to new starter releases via both scheduled polling (every 6 hours) and `repository_dispatch` (`starter-release`), and only upgrades when **both** conditions hold:
  1. The new starter release fixes a security vulnerability, **and**
  2. **This app** is impacted by that vulnerability — verified deterministically by diffing this app's CycloneDX SBOM Trivy CVE scan (`CURRENT_CVES - CANDIDATE_CVES`).

## GitHub Packages Authentication

GitHub Packages requires authentication even for public Maven packages (`read:packages` scope):

```bash
export GITHUB_ACTOR=GSSwain
export GITHUB_TOKEN=<token-with-read:packages>
```

(Or configure `gpr.user` / `gpr.key` in `~/.gradle/gradle.properties`; in GitHub Actions, set optional repo secret `PACKAGES_READ_TOKEN` if reading cross-repo packages.)

## Verify Locally

```bash
./gradlew qualityCheck -Pspringboot.trivy.required=true
```
