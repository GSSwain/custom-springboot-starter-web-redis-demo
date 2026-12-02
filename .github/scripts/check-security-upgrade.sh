#!/usr/bin/env bash
set -euo pipefail

# Deterministically evaluates whether a newer gsswain-springboot-starters release
# should trigger an automatic self-upgrade of this consumer app:
#   1. The new version fixes a vulnerability (CVE), AND
#   2. THIS consumer app is impacted by that vulnerability (present in this app's
#      resolved CycloneDX SBOM on the current version and absent on the candidate).

UPSTREAM_REPO="${UPSTREAM_REPO:-GSSwain/gsswain-springboot-starters}"
TARGET_VERSION=""
SEVERITIES="${TRIVY_SEVERITIES:-MEDIUM,HIGH,CRITICAL}"
REPORT_FILE="security-upgrade-report.md"
GITHUB_OUTPUT_PATH="${GITHUB_OUTPUT:-}"
DRY_RUN=false

usage() {
  cat <<'EOF'
Usage: check-security-upgrade.sh [options]

Options:
  --target-version <ver>   Specific starter release version to evaluate (default: latest GitHub Release)
  --upstream-repo <o/r>    Upstream starter repo (default: GSSwain/gsswain-springboot-starters)
  --severities <list>      Trivy severities to consider (default: MEDIUM,HIGH,CRITICAL)
  --report-file <path>     Markdown report output path (default: security-upgrade-report.md)
  --dry-run                Always restore build.gradle.kts after evaluation
  -h, --help               Show help
EOF
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --target-version) TARGET_VERSION="$2"; shift 2 ;;
    --upstream-repo)  UPSTREAM_REPO="$2"; shift 2 ;;
    --severities)     SEVERITIES="$2"; shift 2 ;;
    --report-file)    REPORT_FILE="$2"; shift 2 ;;
    --dry-run)        DRY_RUN=true; shift ;;
    -h|--help)        usage; exit 0 ;;
    *) echo "Unknown option: $1" >&2; usage >&2; exit 2 ;;
  esac
done

BUILD_FILE="build.gradle.kts"
if [[ ! -f "${BUILD_FILE}" ]]; then
  echo "ERROR: ${BUILD_FILE} not found in $(pwd)" >&2
  exit 1
fi

CURRENT_VERSION="$(
  python3 - "${BUILD_FILE}" <<'PY'
import re, sys, pathlib
text = pathlib.Path(sys.argv[1]).read_text(encoding="utf-8")
m = re.search(r'id\("io\.github\.gsswain\.starters\.spring-boot-app"\)\s+version\s+"([^"]+)"', text)
print(m.group(1) if m else "")
PY
)"

if [[ -z "${CURRENT_VERSION}" ]]; then
  echo "ERROR: Could not extract io.github.gsswain.starters.spring-boot-app version from ${BUILD_FILE}" >&2
  exit 1
fi

if [[ -z "${TARGET_VERSION}" ]]; then
  if command -v gh >/dev/null 2>&1; then
    RELEASE_JSON="$(gh api "repos/${UPSTREAM_REPO}/releases/latest" 2>/dev/null || echo '{}')"
  else
    RELEASE_JSON="$(curl -sfL "https://api.github.com/repos/${UPSTREAM_REPO}/releases/latest" 2>/dev/null || echo '{}')"
  fi
  TARGET_VERSION="$(
    python3 -c 'import json,sys; d=json.loads(sys.stdin.read() or "{}"); print(d.get("tag_name",""))' <<< "${RELEASE_JSON}"
  )"
fi

if [[ -z "${TARGET_VERSION}" ]]; then
  echo "ERROR: Could not resolve latest release version from ${UPSTREAM_REPO}" >&2
  exit 1
fi

emit_output() {
  local should_upgrade="$1"
  local fixed_count="$2"
  local reason="$3"
  if [[ -n "${GITHUB_OUTPUT_PATH}" ]]; then
    {
      echo "should_upgrade=${should_upgrade}"
      echo "current_version=${CURRENT_VERSION}"
      echo "target_version=${TARGET_VERSION}"
      echo "fixed_cves_count=${fixed_count}"
      echo "reason=${reason}"
    } >> "${GITHUB_OUTPUT_PATH}"
  fi
  echo "should_upgrade=${should_upgrade}"
  echo "current_version=${CURRENT_VERSION}"
  echo "target_version=${TARGET_VERSION}"
  echo "fixed_cves_count=${fixed_count}"
  echo "reason=${reason}"
}

if [[ "${CURRENT_VERSION}" == "${TARGET_VERSION}" ]]; then
  cat > "${REPORT_FILE}" <<EOF
### Starter Security Upgrade Check — Up to Date

- **Current version:** \`${CURRENT_VERSION}\`
- **Latest version:** \`${TARGET_VERSION}\`
- **Decision:** No upgrade needed (already on latest release).
EOF
  emit_output "false" "0" "Already on latest starter release ${TARGET_VERSION}"
  exit 0
fi

WORK_DIR="$(mktemp -d)"
BACKUP_BUILD="${WORK_DIR}/build.gradle.kts.bak"
cp "${BUILD_FILE}" "${BACKUP_BUILD}"

restore_build_file() {
  if [[ -f "${BACKUP_BUILD}" ]]; then
    cp "${BACKUP_BUILD}" "${BUILD_FILE}"
  fi
}

cleanup() {
  rm -rf "${WORK_DIR}"
}
trap cleanup EXIT

echo "==> Step 1: Generating CycloneDX SBOM & scanning CURRENT version (${CURRENT_VERSION})"
./gradlew --no-daemon cyclonedxBom --quiet
trivy sbom \
  --severity "${SEVERITIES}" \
  --format json \
  --output "${WORK_DIR}/trivy-current.json" \
  build/reports/sbom/bom.json

echo "==> Step 2: Bumping ${BUILD_FILE} to CANDIDATE version (${TARGET_VERSION}) & scanning SBOM"
python3 - "${BUILD_FILE}" "${CURRENT_VERSION}" "${TARGET_VERSION}" <<'PY'
import sys, pathlib
p = pathlib.Path(sys.argv[1])
old, new = sys.argv[2], sys.argv[3]
p.write_text(p.read_text(encoding="utf-8").replace(f'version "{old}"', f'version "{new}"', 1), encoding="utf-8")
PY

if ! ./gradlew --no-daemon cyclonedxBom --quiet; then
  restore_build_file
  echo "ERROR: Failed to resolve or generate SBOM for candidate version ${TARGET_VERSION}" >&2
  exit 1
fi

trivy sbom \
  --severity "${SEVERITIES}" \
  --format json \
  --output "${WORK_DIR}/trivy-candidate.json" \
  build/reports/sbom/bom.json

echo "==> Step 3: Diffing CycloneDX SBOM CVEs (CURRENT_CVES - CANDIDATE_CVES)"
DECISION_JSON="${WORK_DIR}/decision.json"
python3 - "${WORK_DIR}/trivy-current.json" "${WORK_DIR}/trivy-candidate.json" "${CURRENT_VERSION}" "${TARGET_VERSION}" "${REPORT_FILE}" "${DECISION_JSON}" <<'PY'
import json, pathlib, sys

cur_path, cand_path, cur_ver, tgt_ver, report_path, dec_path = sys.argv[1:]

def extract_vulns(path):
    data = json.loads(pathlib.Path(path).read_text(encoding="utf-8"))
    vulns = {}
    for res in data.get("Results") or []:
        for v in res.get("Vulnerabilities") or []:
            key = (v.get("VulnerabilityID", ""), v.get("PkgName", ""))
            vulns[key] = {
                "id": v.get("VulnerabilityID", ""),
                "pkg": v.get("PkgName", ""),
                "severity": v.get("Severity", "UNKNOWN"),
                "installed": v.get("InstalledVersion", ""),
                "fixed": v.get("FixedVersion", ""),
                "title": v.get("Title", ""),
            }
    return vulns

cur_vulns = extract_vulns(cur_path)
cand_vulns = extract_vulns(cand_path)

fixed_keys = sorted(set(cur_vulns.keys()) - set(cand_vulns.keys()))
introduced_keys = sorted(set(cand_vulns.keys()) - set(cur_vulns.keys()))
fixed_list = [cur_vulns[k] for k in fixed_keys]
introduced_list = [cand_vulns[k] for k in introduced_keys]

if fixed_list:
    introduced_high_crit = [v for v in introduced_list if v["severity"] in {"HIGH", "CRITICAL"}]
    if introduced_high_crit:
        should_upgrade = False
        reason = f"Candidate fixes {len(fixed_list)} CVE(s) but introduces {len(introduced_high_crit)} new HIGH/CRITICAL CVE(s)"
    else:
        should_upgrade = True
        cve_ids = ", ".join(v["id"] for v in fixed_list[:5])
        reason = f"Fixes {len(fixed_list)} CVE(s) impacting this app ({cve_ids})"
else:
    should_upgrade = False
    reason = f"No vulnerabilities impacting this app are fixed by {tgt_ver} (current SBOM CVEs: {len(cur_vulns)}, fixed: 0)"

lines = [
    f"### Starter Security Upgrade Evaluation: `{cur_ver}` → `{tgt_ver}`",
    "",
    f"- **Decision:** {'**UPGRADE**' if should_upgrade else '**SKIP**'}",
    f"- **Reason:** {reason}",
    f"- **Current app SBOM CVEs (`{cur_ver}`):** {len(cur_vulns)}",
    f"- **Candidate app SBOM CVEs (`{tgt_ver}`):** {len(cand_vulns)}",
    f"- **CVEs fixed in this app:** {len(fixed_list)}",
]

if fixed_list:
    lines += [
        "",
        "#### Vulnerabilities Remediated in This App",
        "",
        "| CVE | Severity | Package | Installed | Fixed In | Title |",
        "|---|---|---|---|---|---|",
    ]
    for v in fixed_list:
        lines.append(f"| `{v['id']}` | {v['severity']} | `{v['pkg']}` | `{v['installed']}` | `{v['fixed']}` | {v['title']} |")

if introduced_list:
    lines += [
        "",
        "#### Newly Observed CVEs in Candidate",
        "",
        "| CVE | Severity | Package | Installed |",
        "|---|---|---|---|",
    ]
    for v in introduced_list:
        lines.append(f"| `{v['id']}` | {v['severity']} | `{v['pkg']}` | `{v['installed']}` |")

pathlib.Path(report_path).write_text("\n".join(lines) + "\n", encoding="utf-8")
pathlib.Path(dec_path).write_text(json.dumps({
    "should_upgrade": should_upgrade,
    "fixed_count": len(fixed_list),
    "reason": reason,
}), encoding="utf-8")
PY

SHOULD_UPGRADE="$(python3 -c 'import json,sys; print("true" if json.load(open(sys.argv[1]))["should_upgrade"] else "false")' "${DECISION_JSON}")"
FIXED_COUNT="$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1]))["fixed_count"])' "${DECISION_JSON}")"
REASON="$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1]))["reason"])' "${DECISION_JSON}")"

if [[ "${SHOULD_UPGRADE}" != "true" || "${DRY_RUN}" == "true" ]]; then
  restore_build_file
fi

emit_output "${SHOULD_UPGRADE}" "${FIXED_COUNT}" "${REASON}"
