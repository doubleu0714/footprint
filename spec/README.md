# Footprint 스펙 문서 안내

## 문서 맵

| 문서 | 역할 | 주 독자 |
|------|------|---------|
| [prd.md](prd.md) | 서비스 요구사항(무엇을/왜). 기능 ID(FR-*)와 정책 수치의 원천 | 기획, 전체 |
| [glossary.md](glossary.md) | 유비쿼터스 언어(용어집). 코드/API/문서 명칭의 기준 | 전체 |
| [doodle-domain.md](doodle-domain.md) | Doodle, Reaction 애그리거트 | 백엔드 |
| [comment-domain.md](comment-domain.md) | Comment(댓글/답글) 애그리거트 | 백엔드 |
| [member-domain.md](member-domain.md) | 회원, 인증 계정, 팔로우, 차단/뮤트 | 백엔드 |
| [location-domain.md](location-domain.md) | 위치 검증, 퍼징, 장소(Place), 방문(Visit), 히트맵 | 백엔드 |
| [moderation-domain.md](moderation-domain.md) | 신고, 제재, 도배 방지 | 백엔드, 운영 |
| [notification-domain.md](notification-domain.md) | 알림 | 백엔드 |
| [api-spec.md](api-spec.md) | REST API 계약 | 백엔드, 클라이언트 |
| [open-issues.md](open-issues.md) | 결정 기록, 미결 사항, 코드-스펙 차이 | 전체 |
| [archive/v0/](archive/v0/) | 고도화 이전 원본(2026-11-29 백업) | 참고 |

## 문서 간 우선순위 (충돌 시)

1. **prd.md** — 요구사항과 정책 수치의 기준
2. **glossary.md** — 명칭의 기준
3. **\*-domain.md** — 모델과 불변식의 기준. API는 도메인을 위반할 수 없다
4. **api-spec.md** — 외부 계약
5. 코드 — 스펙과 다르면 [open-issues.md](open-issues.md) §3에 기록하고 둘 중 하나를 고친다

## 저장소와 작업 이력

| 항목 | 내용 |
|------|------|
| 원격 저장소 | https://github.com/doubleu0714/footprint (public) |
| `main` | 2026-11-29부터 시작한 현재 프로젝트 |
| `legacy` | 2021년에 같은 이름으로 만든 이전 프로젝트(member·usecase 모듈, 커밋 7개). 2026-11-29에 main을 덮어쓰기 전에 보존했다 |
| 고도화 이전 스펙·코드 | [archive/v0/](archive/v0/) (문서 4종, `content-domain` 소스) |

| 날짜 | 커밋 | 내용 |
|------|------|------|
| 2026-11-29 | `00def26` | 스펙 고도화(v1), content-domain → doodle-domain·comment-domain 재작성, 결함 OI-B01~B11 수정 |
| 2026-12-06 | `ba4d217` | 플랫폼(앱·모바일 웹·PC 웹) 결정, HATEOAS API 명세(v1.1) |
| 2026-12-06 | `7fe8b2a` | 앱 전용 행위 규칙(INV-D08), `DoodleCapabilityPolicy` |

진행 중인 결정과 남은 작업은 [open-issues.md](open-issues.md)가 기준이다.

## 작성 규칙

- 모든 요구사항에는 ID를 붙인다 (`FR-DOODLE-01`, `NFR-PERF-01`, `POL-SPAM-01`). 도메인/API 문서는 이 ID를 참조한다.
- 수치는 정책 표(prd.md §8)에만 쓰고, 다른 문서는 정책 ID로 참조한다. 수치가 여러 문서에 흩어지면 반드시 어긋난다.
- 아직 결정되지 않은 것은 본문에 단정적으로 쓰지 않고 `[미결 OI-xx]`로 표시한다.
- API에 새 행위를 추가하면 링크 관계를 api-spec §0.4.4 카탈로그에 등록하고, 링크를 주는 조건을 도메인 정책(doodle-domain §6.2 등)에 적는다.
