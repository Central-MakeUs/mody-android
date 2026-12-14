---
name: release-build
description: >
  모디 Android Play 제출용 release AAB 를 업로드 키로 서명해 만들고, 지난 릴리스 태그 이후 변경점으로
  ko-KR 출시노트 초안을 쓴다. "릴리즈 말아줘", "1.3.0 으로 AAB 만들어줘", "출시노트 써줘",
  "배포용 빌드", "플레이스토어 올릴 aab" 처럼 제출 빌드·출시노트를 요청할 때 사용.
---

# 릴리스 AAB + 출시노트

Play Console 업로드 권한이 CMC 계정에 있어 **업로드는 사람이 한다.** 이 스킬은 그 직전까지 —
서명된 AAB 와 출시노트 초안 — 를 만든다. 순서를 바꾸지 않는다.

## 0. 수동 빌드가 맞는 경로인지

```bash
gh variable get PLAY_UPLOAD_ENABLED 2>/dev/null || echo "(unset)"
```
`true` 면 **이 스킬로 빌드하지 않는다.** 그땐 `v*` 태그 push 가 곧 출시다(CD 가 빌드해 20% 단계적 출시).
수동 업로드까지 하면 같은 버전이 두 번 나가거나 CD 업로드가 versionCode 중복으로 실패한다 — 4 단계 태그(노트 +
트레일러)만 만들어 push 하고 끝낸다. `true` 가 아닐 때만 아래로.

## 1. 버전 정하기 (사용자에게 확인)

- **versionCode** = 지난 릴리스 + 1. 로컬 태그는 다른 사람 클론에 없을 수 있어 **기록으로 믿지 않는다.**
  원격 태그의 `versionCode: N` 트레일러를 참고값으로 보고, **Play Console 최고 versionCode 를 사용자에게 확인받아** 정한다.
  ```bash
  git fetch -q --tags origin
  git ls-remote --tags origin 'v*' | grep -v -- '-dev' | grep -v '\^{}' | sort -t/ -k3 -V | tail -1   # 원격 최신 릴리스 태그
  git tag -l --format='%(contents)' <그 태그> | grep '^versionCode:'
  ```
  로컬에만 있고 원격에 없는 릴리스 태그가 보이면(`git tag -l 'v*'` 와 비교) 사용자에게 알린다 — 그 릴리스가 실제로
  나갔는지 확인하고, 나갔으면 4 단계 형식으로 다시 만들어 push 할지 묻는다.
  versionCode 는 되돌릴 수 없다(낮은 값은 업로드 거부).
- **출시노트 기준**도 같이 확인받는다: "지난 출시 = <태그/커밋>" 을 사용자에게 보여 주고 맞는지 묻는다.
- **versionName**: 사용자가 말한 값. 안 말했으면 변경 규모로 제안(기능 추가 = minor, 수정만 = patch)하고 확인받는다.

## 1.5. Baseline profile 다시 뽑기 (출시마다)

공식 권고가 "출시마다 새로 생성"이라 낡았는지 판단하지 않고 매번 한다. 프로필은 커밋된 파일이라
**빌드 전에 main 에 머지돼 있어야** 2 단계 스크립트(HEAD == origin/main)를 통과한다.

1. 사용자에게 실기기 연결을 요청한다. 측정용 빌드(release 서명)에서 **로그인된 상태**여야 피드 흐름이 녹화된다.
   에뮬레이터는 녹화엔 써도 되지만 로그인이 안 돼 있으면 피드 흐름이 실패한다.
2. `git switch -c perf/baseline-profile-<versionName> origin/main` 후 생성. `VERSION_CODE` 는 기기 설치본과 같게:
   ```bash
   VERSION_CODE=<기기 설치본> ./gradlew --no-daemon :app:generateReleaseBaselineProfile
   ```
   녹화 테스트가 실패하면(화면 구조가 바뀌어 셀렉터가 안 맞음) `baselineprofile/.../BaselineProfileGenerator.kt` 를
   고친다. 로그인 화면 흐름이 앱 데이터를 지우므로 끝나면 기기는 로그아웃 상태다.
3. `app/src/release/generated/baselineProfiles/` 변경을 커밋 → PR → 사용자 머지 후 2 단계로.
   규칙 수(`wc -l`)가 이전보다 크게 줄었으면 녹화가 중간에 끊긴 것이니 커밋하지 말고 원인을 본다.

기기가 없으면 **사용자에게 건너뛸지 묻는다.** 건너뛰어도 기존 프로필이 그대로 들어가 안 바뀐 코드는 효과가 유지된다.

## 2. 빌드 — 스크립트만 쓴다

```bash
git switch main && git pull --ff-only
tools/release/build-aab.sh <versionName> <versionCode>
```

스크립트가 알아서 막는 것(실패하면 메시지대로 고치고 다시 — 우회하지 않는다):
origin/main 과 다른 커밋, 커밋 안 된 변경(로컬 실험 toml 등 → `git stash` 후 빌드, 끝나면 `git stash pop`),
`--no-daemon` 누락, Compose 버전 섞임, AAB 의 versionName/versionCode 불일치, 광고 권한 포함, debug 서명.

결과물: `~/Downloads/mody-<versionName>-<versionCode>.aab`. 경로·크기·커밋을 사용자에게 알린다.

## 3. 출시노트 초안

```bash
tools/release/changes.sh            # 최근 vX.Y.Z 태그 이후. 태그가 없으면 인자로 기준 커밋을 넘긴다
```

이 목록은 **재료**다. 그대로 붙이지 말고 사용자가 느끼는 변화만 골라 다시 쓴다.

- 형식(이전 노트와 같은 톤): 첫 줄 한 문장 요약 → 기능 `•` 목록 → 빈 줄 → `[개선 및 수정]` `•` 목록. `<ko-KR>` 태그로 감싼다.
- **500자 이내**(Play 제한). 넘으면 덜 중요한 것부터 뺀다.
- 뺀다: 리뷰 반영·리팩터·내부 구조·디자인 컴포넌트·아직 노출 안 된 것(예: TODO 로 숨긴 배너)·개발 도구.
- 실패 메시지·안정성 개선은 묶어서 한 줄("오류 안내를 더 알기 쉽게 바꿨어요" 등).
- 서버 운영 배포가 필요한 기능이 있으면 **노트와 별개로** 사용자에게 경고한다(운영 미배포면 그 기능이 실패한다).

## 4. 업로드 후 (사용자가 올렸다고 하면)

빌드한 커밋에 태그를 남기고 **원격에 push 해 공유 기록으로 만든다** — 다음 versionCode·출시노트 기준이 된다.
태그 메시지 = **3 단계 출시노트 + 마지막 줄 `versionCode: N` 트레일러.** CD 가 트레일러는 빼고 노트만 Play 에
쓰고, versionCode 도 트레일러 값을 쓴다(태그 개수가 아니라).
```bash
printf '%s\n\nversionCode: %s\n' "<출시노트>" <versionCode> > /tmp/notes.txt
git tag -a v<versionName> <빌드 커밋> -F /tmp/notes.txt
git push origin v<versionName>
```
**push 전에 사용자에게 묻는다.** push 하면 CD playstore 잡이 돈다. 0 단계에서 `PLAY_UPLOAD_ENABLED` 가 꺼진 걸
확인했으므로 업로드는 하지 않고, 같은 versionCode 로 서명·검증한 암호화 artifact 와 Slack 알림만 남는다.
push 직전에 변수를 한 번 더 확인한다 — 그 사이 켜졌으면 CD 가 같은 versionCode 로 업로드를 시도해 실패한다.
