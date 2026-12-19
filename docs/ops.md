# 띵고 운영 기록

운영 현황과 결정 사항의 진실의 원천. 역할과 절차는 docs/agent-protocol.md를 따른다.
비밀키는 값 없이 이름과 저장 위치만 적는다.

## 시스템 구성

| 구성 | 레포 | 스택 | 배포 |
| --- | --- | --- | --- |
| 웹·앱 | NOVA-MJU/THINGO-APP | Expo (React Native, Expo Router), pnpm | develop -> main 머지 시 웹, app-release 푸시 시 EAS 앱 빌드 |
| 백엔드 | NOVA-MJU/THINGO_BACKEND | Spring Boot (Java 17), Postgres (JPA ddl-auto=update), Elasticsearch, Redis | main 푸시 시 GitHub Actions(cicd.yml)가 EC2에 배포 |
| 보안 설정 | MJS-BACK-SECURITY (백엔드 서브모듈) | application.yml, 모니터링 설정 | 백엔드 배포 시 함께 사용 |
| AI 검색·요약 | NOVA-MJU/AI_SEARCH | FastAPI, Gemini, Redis | main 푸시 시 EC2 배포(systemd AI_SEARCH), nginx가 /api/v1/ai/* 라우팅 |

## 비밀키 위치 (값 제외)

- 백엔드 운영 설정: MJS-BACK-SECURITY/application.yml (비공개 서브모듈)
- 백엔드 배포: THINGO_BACKEND GitHub Actions secrets (EC2 접속, 서브모듈 접근, Docker, Redis)
- Gemini: AI_SEARCH 서버 환경 변수 GEMINI_API_KEY
- Claude Code Action: THINGO_BACKEND secrets의 ANTHROPIC_API_KEY (미등록, 4장 참고)

## 자동화 현황

| 작업 | 주기 | 위치 | 등급 |
| --- | --- | --- | --- |
| 공지 크롤링 | 매일 08:00, 09:30, 10:30, 12:00, 13:30, 15:00, 16:30, 18:00 | SchedulerService.crawlAllNotices | A |
| 공지 제목 번역 (en, ja, zh, vi) | 공지 크롤링 직후 | 백엔드 -> AI_SEARCH /internal/translate | A (PR 대기) |
| 학식, 학사일정, 명대신문, 명대뉴스, 날씨, 유튜브 | SchedulerService 참고 | 백엔드 | A |
| 코드 작업 트리거 | Issue 라벨 claude 또는 @claude | .github/workflows/claude.yml | 구현·PR까지 자동, 머지는 B |

## 승인 대기

- ANTHROPIC_API_KEY 등록: 레포 관리자가 Claude Code에서 `/install-github-app` 실행. 등록 전에는 claude.yml이 동작하지 않는다.

## 결정 기록

- 2026-12-20: 국제화 대상 언어를 ko, en, ja, zh(간체), vi로 정함. 학교 기자단 블로그의 띵고 소개 글이 이 다섯 언어로 작성됨.
- 2026-12-20: 공지는 제목만 번역해 저장한다. 앱이 공지 원문 링크를 외부로 여는 구조이기 때문. 새 비밀키를 만들지 않도록 AI_SEARCH의 기존 Gemini 키를 내부 엔드포인트로 재사용.
- 2026-12-20: 공지 내용 처리(번역·분류)는 서버 파이프라인이, 코드 수정은 GitHub Issue 기반 Claude Code Action이 맡는다. 머지가 배포 승인이다.
- 2026-12-20: 외국인 학생 자동 적용 방안 승인. 언어로만 판단하고 국적은 추정하지 않음. 후속 Issue: THINGO-APP#311(?lang 링크, 번역 키 CI), THINGO_BACKEND#255(유학생 대상 분류), #256(학식·장소명 번역, C), #257(다국어 푸시, C), AI_SEARCH#43(공지 요약 보기), THINGO-APP#312(스토어 설명 다국어, B).
