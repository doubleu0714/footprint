# 도메인 스펙: Member

> 관련 요구사항: FR-AUTH-*, FR-SOCIAL-*, FR-MOD-06

## 1. 모듈

| 항목 | 값 |
|------|-----|
| Gradle 모듈 | `domain:member-domain` (신규) |
| 패키지 | `io.doubleu0714.footprint.domain.member` |
| Bounded Context | Member(신원, 관계) |

## 2. 도메인 모델

| Name | Type | Aggregate Root | Description |
|------|------|:--------------:|-------------|
| Member | Entity | Y | 회원 |
| OAuthAccount | Entity(로컬) | N | 회원에 연결된 외부 인증 계정 |
| Consent | VO | N | 약관 동의 기록 |
| LockState | VO | N | 계정 잠금 상태 |
| Follow | Entity | Y | 팔로우 관계(follower → followee) |
| Block | Entity | Y | 차단 관계(blocker → blocked) |
| Mute | Entity | Y | 뮤트 관계(muter → muted) |

> Follow, Block, Mute를 Member 안에 두지 않는다. 팔로워가 수만 명일 수 있고, 두 회원이 동시에 상대를 팔로우하는 경우가 흔하다.

## 3. Member

| Property | Type | 제약 | 변경 | Description |
|----------|------|------|:----:|-------------|
| guid | String | UUID | × | 내부 식별자 |
| handle | String | 3..20, `^[a-z0-9._]+$`, 마침표로 시작·끝나지 않음, 대소문자 구분 없이 유일 | ○ (`POL-MEMBER-01` 주기) | 멘션과 프로필에 쓰는 공개 식별자 |
| nickname | String | 1..30 | ○ | 표시 이름 |
| bio | String? | ≤ 150 | ○ | 소개 |
| profileMediaGuid | String? | UUID | ○ | 프로필 이미지 |
| role | Enum | USER, ADMIN | 관리자 | 권한 |
| status | Enum | ACTIVE, LOCKED, WITHDRAWN | 행위 | 상태 |
| lock | LockState? | LOCKED일 때 필수 | 행위 | 잠금 정보 |
| oauthAccounts | List<OAuthAccount> | 1개 이상 | 행위 | 연결된 인증 계정 |
| consents | List<Consent> | 필수 약관 3종 포함 | 행위 | 동의 이력(버전별로 추가만 한다) |
| birthYear | Int? | 만 14세 이상 | × | 연령 확인 [OI-03] |
| handleChangedAt | Instant? | — | 자동 | 마지막 핸들 변경 시각 |
| createdAt / updatedAt | Instant | — | — | — |
| version | Long | — | 자동 | 낙관적 락 |

### 3.1 OAuthAccount

| Property | Type | 제약 | Description |
|----------|------|------|-------------|
| provider | Enum | GOOGLE, APPLE, KAKAO | 제공자. v0 API의 NAVER는 PRD에 없어서 뺐다 |
| subject | String | ≤ 255 | 제공자가 발급한 사용자 식별자(`sub`). `(provider, subject)`는 전역에서 유일 |
| email | String? | — | 참고용. 식별에는 쓰지 않는다(FR-AUTH-04). Apple은 릴레이 이메일일 수 있다 |
| linkedAt | Instant | — | — |

### 3.2 Consent

| Property | Type | Description |
|----------|------|-------------|
| type | Enum | TERMS, PRIVACY, LOCATION(필수), PUSH, MARKETING(선택) |
| version | String | 약관 버전 |
| agreed | Boolean | 동의 여부 |
| at | Instant | 기록 시각 |

### 3.3 LockState

| Property | Type | Description |
|----------|------|-------------|
| reason | String | 1..500 |
| until | Instant? | null이면 영구 잠금 |
| moderationActionGuid | String | 잠금을 일으킨 제재 |

> `until`이 지나면 자동으로 풀린다. 상태를 저장해 두고 배치로 바꾸는 대신, `isLockedAt(now)`로 판정한다. 그래야 배치가 늦어져도 잠금이 길어지지 않는다.

## 4. 행위

| 행위 | 검증 | 이벤트 |
|------|------|--------|
| `register(provider, subject, email, handle, nickname, consents, birthYear, now)` | 필수 약관 동의, 핸들 형식. 핸들 중복 여부는 애플리케이션 서비스가 확인하고 DB 유니크 제약으로 한 번 더 막는다 | MemberRegistered |
| `changeHandle(newHandle, now)` | 형식, 변경 주기 `POL-MEMBER-01` | MemberHandleChanged |
| `updateProfile(nickname, bio, profileMediaGuid)` | 길이 | — |
| `linkOAuth(provider, subject, email, now)` / `unlinkOAuth(provider)` | 마지막 계정은 해제할 수 없다 | — |
| `agree(consents, now)` | 필수 약관 철회 = 탈퇴 절차로 안내 | ConsentChanged |
| `lock(reason, until, moderationActionGuid, now)` / `unlock(moderationActionGuid, now)` | moderation 컨텍스트만 호출. ADMIN은 잠글 수 없다 | MemberLocked / MemberUnlocked |
| `withdraw(now)` | ACTIVE 또는 LOCKED | MemberWithdrawn |

> 멘션은 회원 guid로 저장되므로 핸들을 바꿔도 기존 멘션이 깨지지 않는다. 다만 예전 핸들을 다른 사람이 바로 가져가면 사칭에 쓰일 수 있으므로, 바뀐 핸들은 `POL-MEMBER-02` 동안 다른 사람이 가져갈 수 없게 한다.

## 5. 탈퇴 처리

| 데이터 | 처리 |
|--------|------|
| 회원 정보 | 즉시 `WITHDRAWN`으로 바꾸고 핸들, 닉네임, 프로필을 익명화한다. OAuth 연결을 끊는다. `POL-RET-01`이 지나면 영구 삭제 |
| Doodle | 모두 소프트 삭제한다(MemberWithdrawn 구독). "작성자를 익명으로 바꾸고 남기기"는 고르지 않았다. 사진에 개인 정보가 담겨 있을 가능성이 높기 때문이다 [OI-14] |
| 댓글 | "탈퇴한 회원"으로 표시하고 내용은 유지한다. 대화 흐름을 깨지 않기 위해서다 [OI-14] |
| 방문, 반응, 팔로우, 차단, 뮤트, 알림 | 즉시 삭제 |
| 신고, 제재 기록 | 법적 대응을 위해 별도 보관 정책을 따른다 |

## 6. 관계 애그리거트

### 6.1 Follow

| Property | Type | 제약 |
|----------|------|------|
| guid | String | UUID |
| followerGuid / followeeGuid | String | 서로 달라야 함. `(follower, followee)` 유일 |
| createdAt | Instant | — |

- 생성 조건: 두 회원 사이에 어느 방향으로든 차단이 없어야 한다(애플리케이션 서비스가 확인한다).
- 이벤트: `Followed`(알림), `Unfollowed`

### 6.2 Block

| Property | Type | 제약 |
|----------|------|------|
| guid | String | UUID |
| blockerGuid / blockedGuid | String | 서로 달라야 함. `(blocker, blocked)` 유일 |
| createdAt | Instant | — |

- 이벤트 `MemberBlocked`를 받으면 양방향 팔로우를 지우고, 서로의 RECIPIENTS 지정을 노출에서 뺀다.
- 상대에게 알리지 않는다. 상대가 내 프로필을 조회하면 404를 준다.

### 6.3 Mute

| Property | Type | 제약 |
|----------|------|------|
| guid | String | UUID |
| muterGuid / mutedGuid | String | 서로 달라야 함. 유일 |
| createdAt | Instant | — |

- 조회할 때 필터로만 쓴다. 상대의 행위는 막지 않는다.

### 6.4 관계 조회 Port (다른 컨텍스트가 사용)

```kotlin
interface MemberRelationQuery {
    suspend fun relationBetween(viewerGuid: String, targetGuid: String): Relation  // blockedEitherWay, viewerFollowsTarget, viewerMutesTarget
    suspend fun blockedOrMutedBy(viewerGuid: String): Set<String>                   // 목록 필터용. 캐시 대상
}
```

## 7. 정책 수치

`POL-MEMBER-01~03`, 값은 prd.md §8을 참고한다.
