#!/usr/bin/env bash
# Play 제출용 release AAB 를 업로드 키로 서명해 만들고, 제출 전에 막히는 것들을 직접 검사한다.
#
#   tools/release/build-aab.sh <versionName> <versionCode>
#   예) tools/release/build-aab.sh 1.3.0 10
#
# 결과: ~/Downloads/mody-<versionName>-<versionCode>.aab
# 검사: versionName/versionCode 가 AAB 매니페스트에 실제로 들어갔는지, 광고 권한이 없는지,
#       debug 키로 서명되지 않았는지. 하나라도 틀리면 실패로 끝난다(BUILD SUCCESSFUL 은 "맞다"가 아니다).
set -euo pipefail

NAME="${1:-}"
CODE="${2:-}"
if [[ ! "$NAME" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ || ! "$CODE" =~ ^[0-9]+$ ]]; then
  echo "사용법: $0 <versionName 예: 1.3.0> <versionCode 예: 10>" >&2
  exit 1
fi

ROOT="$(git rev-parse --show-toplevel)"
cd "$ROOT"

# 1) 브랜치·작업 트리 — 제출 빌드는 origin/main 과 같은 커밋에서만.
git fetch -q origin
BRANCH="$(git branch --show-current)"
HEAD_SHA="$(git rev-parse HEAD)"
MAIN_SHA="$(git rev-parse origin/main)"
if [[ "$HEAD_SHA" != "$MAIN_SHA" ]]; then
  echo "✗ HEAD($BRANCH ${HEAD_SHA:0:7})가 origin/main(${MAIN_SHA:0:7})과 다르다. git switch main && git pull 후 다시." >&2
  exit 1
fi
# gradle/libs.versions.toml 같은 로컬 실험 변경이 섞이면 main 과 다른 바이너리가 나온다.
if [[ -n "$(git status --porcelain --untracked-files=no)" ]]; then
  echo "✗ 커밋 안 된 변경이 있다(아래). stash 하거나 정리한 뒤 다시:" >&2
  git status --short --untracked-files=no >&2
  exit 1
fi

# 2) 서명 JDK — release keystore 는 JDK 17 에서 비번 오류가 난다(Studio JBR 21 필요).
if ! grep -q '^org.gradle.java.home=' "$HOME/.gradle/gradle.properties" 2>/dev/null; then
  echo "⚠ ~/.gradle/gradle.properties 에 org.gradle.java.home 이 없다. 서명이 실패하면 Studio JBR 21 로 지정." >&2
fi

# 3) 빌드 — --no-daemon 필수: 데몬을 재사용하면 VERSION_CODE env 가 무시되고 기본값으로 빌드된다.
VERSION_CODE="$CODE" VERSION_NAME="$NAME" ./gradlew --no-daemon :app:checkComposeVersions :app:bundleRelease

AAB="app/build/outputs/bundle/release/app-release.aab"
[[ -f "$AAB" ]] || { echo "✗ AAB 가 없다: $AAB" >&2; exit 1; }

# 4) 산출물 검사 — intermediates 말고 AAB 자체를 연다.
python3 -I - "$AAB" "$NAME" "$CODE" <<'PY'
import sys, zipfile
aab, name, code = sys.argv[1], sys.argv[2], sys.argv[3]
m = zipfile.ZipFile(aab).read("base/manifest/AndroidManifest.xml")

def attr_value(key: bytes) -> str:
    # proto 매니페스트: <key> 0x1a <len> <value>
    i = m.find(key)
    if i < 0 or m[i + len(key)] != 0x1A:
        return "?"
    n = m[i + len(key) + 1]
    return m[i + len(key) + 2 : i + len(key) + 2 + n].decode()

errors = []
got_name, got_code = attr_value(b"versionName"), attr_value(b"versionCode")
if got_name != name:
    errors.append(f"versionName {got_name} != {name}")
if got_code != code:
    errors.append(f"versionCode {got_code} != {code}")
for perm in (b"permission.AD_ID", b"permission.ACCESS_ADSERVICES"):
    if perm in m:
        errors.append(f"광고 권한 포함: {perm.decode()} — app/src/main/AndroidManifest.xml 의 tools:node=remove 확인")
print(f"  versionName={got_name} versionCode={got_code}")
if errors:
    print("✗ " + "\n✗ ".join(errors), file=sys.stderr)
    sys.exit(1)
PY

SIGNER="$(keytool -printcert -jarfile "$AAB" 2>/dev/null | grep -m1 -E '^(Owner|소유자):' || true)"
echo "  서명: ${SIGNER:-?}"
if [[ -z "$SIGNER" || "$SIGNER" == *"Android Debug"* ]]; then
  echo "✗ 서명이 없거나 debug 키다. local.properties 의 SIGNING_* 확인." >&2
  exit 1
fi

OUT="$HOME/Downloads/mody-$NAME-$CODE.aab"
cp "$AAB" "$OUT"
echo "✓ $OUT ($(du -h "$OUT" | cut -f1), sha256 $(shasum -a 256 "$OUT" | cut -c1-12)…)"
echo "  커밋 ${HEAD_SHA:0:7} — Play 업로드 후 태그: git tag -a v$NAME ${HEAD_SHA:0:7} -m \"versionCode: $CODE\""
