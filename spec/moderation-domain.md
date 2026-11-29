# 도메인 스펙: Moderation

> 관련 요구사항: FR-MOD-*, FR-SPAM-*, NFR-OPS-*

## 1. 모듈

| 항목 | 값 |
|------|-----|
| Gradle 모듈 | `domain:moderation-domain` (신규) |
| 패키지 | `io.doubleu0714.footprint.domain.moderation` |

## 2. 도메인 모델

| Name | Type | Aggregate Root | Description |
|------|------|:--------------:|-------------|
| Report | Entity | Y | 회원 한 명의 신고 1건 |
| ReportCase | Entity | Y | 같은 대상에 들어온 신고를 묶은 검토 단위 |
| ModerationAction | Entity | Y | 관리자 또는 시스템이 내린 조치. 감사 로그 역할도 한다 |
| RateLimitPolicy | VO | N | 도배 방지 규칙 |

> 신고 1건마다 따로 검토하면 같은 Doodle을 관리자 여러 명이 중복으로 처리하게 된다. 그래서 대상별로 묶은 **ReportCase**를 검토 단위로 둔다.

## 3. Report

| Property | Type | 제약 | Description |
|----------|------|------|-------------|
| guid | String | UUID | — |
| reporterGuid | String | UUID | 신고한 회원 |
| target | TargetRef | — | `(type: DOODLE/COMMENT/MEMBER, guid)` |
| reason | Enum | SPAM, HARASSMENT, SEXUAL, VIOLENCE, ILLEGAL, PRIVACY_EXPOSURE, IMPERSONATION, OTHER | 사유 |
| detail | String? | ≤ 500. reason이 OTHER면 필수 | 설명 |
| caseGuid | String | UUID | 소속 ReportCase |
| createdAt | Instant | — | — |

- 유일성: `(reporterGuid, target)`. 이미 신고했으면 `409 ALREADY_REPORTED`
- 자기 콘텐츠는 신고할 수 없다.
- `PRIVACY_EXPOSURE`(다른 사람의 얼굴이나 차량 번호판이 찍힌 경우 등)는 위치 기반 사진 서비스에서 특히 중요한 사유라서 따로 둔다.

## 4. ReportCase

| Property | Type | 제약 | Description |
|----------|------|------|-------------|
| guid | String | UUID | — |
| target | TargetRef | 열린 케이스는 대상마다 1개 | — |
| status | Enum | OPEN, IN_REVIEW, RESOLVED, DISMISSED | — |
| reportCount | Int | — | 서로 다른 신고자 수 |
| autoHidden | Boolean | — | 자동 임시 숨김 여부 |
| assigneeGuid | String? | ADMIN | 담당 관리자 |
| resolution | ModerationActionRef? | RESOLVED면 필수 | 처리 결과 |
| openedAt / closedAt | Instant | — | — |

### 4.1 상태 전이와 규칙

```
OPEN ──assign──▶ IN_REVIEW ──resolve(action)──▶ RESOLVED
  │                  │
  └────dismiss───────┴──────────────────────────▶ DISMISSED
```

- 신고가 추가되어 `reportCount`가 `POL-MOD-01`에 이르면 `ModerationAction(type=AUTO_HIDE, actor=SYSTEM)`을 만든다(FR-MOD-02).
- DISMISSED로 닫으면 AUTO_HIDE를 되돌린다(RESTORE).
- 닫힌 케이스가 있는 대상에 다시 신고가 들어오면 새 케이스를 연다.

## 5. ModerationAction

| Property | Type | 제약 | Description |
|----------|------|------|-------------|
| guid | String | UUID | — |
| type | Enum | AUTO_HIDE, HIDE, RESTORE, DELETE, WARN, LOCK_MEMBER, UNLOCK_MEMBER | 조치 |
| target | TargetRef | — | 대상 |
| actorType | Enum | ADMIN, SYSTEM | — |
| actorGuid | String? | ADMIN이면 필수 | — |
| reason | String | 1..500, **필수**(FR-MOD-04) | 사유 |
| lockUntil | Instant? | LOCK_MEMBER일 때만. null이면 영구 | — |
| caseGuid | String? | — | 관련 케이스 |
| createdAt | Instant | — | — |

- **추가만 하고 수정·삭제하지 않는다(append-only).** 감사 로그이기 때문이다.
- 이벤트 `ModerationActionTaken`을 발행하고, 대상 컨텍스트(Doodle, Comment, Member)가 이를 받아 `hide`, `delete`, `lock` 같은 행위를 실행한다. 결과는 사가로 맞춘다. 대상이 이미 삭제됐으면 결과를 무시하되 기록은 남긴다.
- 대상 회원에게 알림을 보낸다(FR-MOD-05). 다만 AUTO_HIDE는 알리지 않는다. 신고자를 추측하는 데 쓰일 수 있고, 대부분 검토 후 결론이 나기 때문이다.

## 6. 도배 방지 (`RateLimitPolicy`, `SpamGuard` 도메인 서비스)

| 규칙 | 키 | 한도 | 정책 ID |
|------|----|------|---------|
| Doodle 작성 | memberGuid | 시간·일 단위 | POL-SPAM-01 |
| 같은 지점 작성 | memberGuid + 20m 셀 | 일 단위 | POL-SPAM-02 |
| 댓글 작성 | memberGuid | 분·시간 단위 | POL-SPAM-03 |
| 같은 댓글 반복 | memberGuid + 정규화한 message 해시 | 10분 안에 같은 내용 3회 | — |
| 신규 회원 | 가입 후 POL-SPAM-04 이내 | 위 한도의 절반 | POL-SPAM-04 |

- 판정은 순수 함수로 만들고(`check(policy, counters, now) → Allow | Deny(retryAt)`), 카운터는 인프라(Redis의 슬라이딩 윈도)가 관리한다.
- "같은 지점" 셀은 정확한 반경 대신 고정 격자를 근사값으로 쓴다(성능 때문). 경계에 걸린 경우는 놓칠 수 있다는 점을 받아들인다.
- API 전역 요청 한도(`POL-RATE-*`)는 도메인 규칙이 아니므로 게이트웨이나 필터에서 처리한다.
