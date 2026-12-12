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

## 1. 버전 정하기 (사용자에게 확인)

- **versionCode** = 지난 릴리스 + 1. 지난 값은 가장 최근 `vX.Y.Z` 태그 메시지(`versionCode: N`)에 있다.
  ```bash
  git fetch -q --tags && git tag -l 'v[0-9]*.[0-9]*.[0-9]*' --sort=-v:refname | grep -v -- - | head -1
  git tag -l --format='%(contents)' <그 태그>
  ```
  태그가 없거나 메시지에 값이 없으면 **추측하지 말고 사용자에게 Play Console 최고 versionCode 를 묻는다.**
  versionCode 는 되돌릴 수 없다(낮은 값은 업로드 거부).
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

빌드한 커밋에 태그를 남긴다 — 다음 versionCode 계산과 출시노트 기준이 된다.
```bash
git tag -a v<versionName> <빌드 커밋> -m "versionCode: <versionCode>"
```
**태그 push 는 사용자에게 묻는다.** `v*` 태그 push 는 CD(`.github/workflows/cd.yml` playstore 잡)를 실행한다.
