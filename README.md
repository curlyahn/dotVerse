# dotVerse (닷버스)

성경 구절을 정한 횟수만큼 반복해서 외우는 안드로이드 앱.

- 개역개정 + NIV 본문 내장 (오프라인)
- 기본 카드 세트: 제자훈련 64구절(국제제자훈련원), 네비게이토 주제별 60구절 → [docs/CARDS.md](docs/CARDS.md)
- 내 구절 추가: `요 3:16`, `롬 8:28-30`, `시편 23편` 처럼 입력
- 반복 모드: 읽기(+1), 듣기(TTS 자동 반복), 가리기(반복할수록 단어를 점점 가림)
- 복습 간격: 목표 횟수를 채울 때마다 1 → 3 → 7 → 14 → 30일
- 기록은 기기에만 저장

## 정식 버전 받기
[Releases](../../releases/latest) 에서 `dotVerse-x.y.z.apk` 를 받아 설치.

## 릴리즈 만들기
1. (처음 한 번) Settings → Secrets and variables → Actions 에 `RELEASE_KEY_PASSWORD` 등록
2. `VERSION` 파일의 버전을 올리고 `release` 브랜치에 푸시 (또는 Actions → Release → Run workflow 에서 버전 입력)
3. Releases 에 서명된 APK(설치용)와 AAB(Play 스토어용)가 올라감

서명 키 `app/release.p12` 는 비밀번호로 잠겨 있음. 키와 비밀번호를 잃어버리면 같은 앱으로 업데이트할 수 없으니 따로 백업할 것.

## 테스트 빌드 받기
[Releases → 최신 테스트 빌드](../../releases/tag/latest-debug) 에서 `dotVerse-debug.apk` 를 폰으로 받아 설치.
(처음 한 번은 "출처를 알 수 없는 앱 설치"를 허용해야 합니다.)

## 구조
- `app/src/main/assets/database/bible.db` — 성경 본문 (읽기 전용, `tools/build_db.py` 로 생성)
- `app/src/main/assets/builtin_decks.json` — 기본 카드 세트 (`tools/build_decks.py`)
- `data/bible` — 본문 DB, 구절 입력 파서
- `data/memory` — 사용자 기록 DB (카드 세트, 카드, 진도, 연습 기록)
- `ui` — Compose 화면 (홈, 세트, 구절 추가, 반복 연습)

## 알려진 데이터 이슈
- 원본 개역개정 파일에 겔 16:63 이 없음
- 일부 구절(롬 11:36상, 렘 31:3하, 벧전 4:11상)은 본문을 직접 잘라 넣음 → 공식 카드와 대조 필요
