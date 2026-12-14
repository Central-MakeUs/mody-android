#!/usr/bin/env bash
# 지난 릴리스 태그 이후 바뀐 것(출시노트 재료)을 뽑는다.
#
#   tools/release/changes.sh            # 가장 최근 vX.Y.Z 태그 → origin/main
#   tools/release/changes.sh v1.2.2     # 기준 태그 지정
#
# 머지된 PR 제목과, 그 안의 feat/fix/perf 커밋 제목을 보여준다. chore/docs/ci/test/refactor 는 뺀다
# (사용자가 느끼는 변화가 아니다). 출시노트 문장은 이걸 보고 사람 말로 다시 쓴다.
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"
git fetch -q origin --tags

BASE="${1:-$(git tag -l 'v[0-9]*.[0-9]*.[0-9]*' --sort=-v:refname | grep -v -- '-' | head -1 || true)}"
if [[ -z "$BASE" ]]; then
  echo "✗ 기준 릴리스 태그(vX.Y.Z)가 없다. 인자로 태그나 커밋을 넘긴다." >&2
  exit 1
fi
if ! git rev-parse --verify --quiet "$BASE^{commit}" >/dev/null; then
  echo "✗ 기준 '$BASE' 를 찾을 수 없다(태그·커밋 확인)." >&2
  exit 1
fi
RANGE="$BASE..origin/main"
COUNT="$(git rev-list --count "$RANGE")"
echo "# 변경 범위: $RANGE ($COUNT commits)"
[[ "$(git cat-file -t "$BASE")" == "tag" ]] && echo "# 기준 태그 메시지: $(git tag -l --format='%(contents:subject)' "$BASE")"

echo
echo "## 머지된 PR"
git log "$RANGE" --merges --first-parent --format='%s%n%b' \
  | awk '/^Merge pull request #/ { pr=$4; getline title; if (title != "") print "- " pr " " title; else print "- " pr }' \
  | grep -v "from Central-MakeUs/main" || true

echo
echo "## 사용자에게 보이는 커밋 (feat / fix / perf)"
git log "$RANGE" --no-merges --format='%s' \
  | grep -E '^(feat|fix|perf)(\(|:)' \
  | sed 's/^/- /' || true
