# 도메인 스펙: Doodle

> v0의 `content-domain.md`를 대체한다(원본: [archive/v0/content-domain.md](archive/v0/content-domain.md)).
> 관련 요구사항: FR-DOODLE-*, FR-EDIT-*, FR-VIEW-*, FR-REACT-*

## 1. 모듈

| 항목 | 값 |
|------|-----|
| Gradle 모듈 | `domain:doodle-domain` |
| 패키지 | `io.doubleu0714.footprint.domain.doodle` |
| Bounded Context | Doodle |
| 의존 | 없음(POKO). 다른 컨텍스트는 guid로만 참조한다 |

## 2. 도메인 모델

| Name | Type | Aggregate Root | Description |
|------|------|:--------------:|-------------|
| Doodle | Entity | Y | 회원이 특정 위치에서 미디어 위에 텍스트를 써서 남기는 낙서 |
| DoodlePage | Entity(로컬) | N | Doodle의 한 장. 배경 미디어 1개와 텍스트 레이어들 |
| Media | VO | N | 배경 사진 또는 영상(업로드된 미디어에 대한 참조) |
| TextLayer | VO | N | 배경 위에 놓인 텍스트 한 덩어리와 그 배치 정보 |
| Mention | VO | N | 텍스트에서 추출한 `@핸들`을 회원 guid로 확정한 값 |
| GeoPoint | VO | N | 위도, 경도, 정확도 |
| Reaction | Entity | Y | Doodle에 대한 회원의 반응(LIKE, VISITED). **Doodle과 별도 애그리거트** |

### 2.1 애그리거트 경계를 이렇게 정한 이유

- **Comment와 Reaction은 Doodle 밖에 둔다.** 둘 다 개수에 상한이 없고 여러 사람이 동시에 쓴다. Doodle 안에 두면 애그리거트를 불러올 때 비용이 무한정 커지고, 낙관적 락 충돌이 계속 생긴다.
- **DoodlePage, TextLayer, Media는 Doodle 안에 둔다.** 개수에 상한(페이지 5, 레이어 10)이 있고, 작성자 혼자 원자적으로 바꾸며, "텍스트 합계 1,000자" 같은 불변식이 Doodle 전체에 걸려 있다.

## 3. 속성 명세

### 3.1 Doodle

| Property | Type | 제약 | 변경 | Description |
|----------|------|------|:----:|-------------|
| guid | String | UUID, 36 | × | 고유 아이디 |
| writerGuid | String | UUID, 36 | × | 작성자 회원 guid |
| pages | List<DoodlePage> | 1..`POL-DOODLE-01` | 레이어만 | 페이지 목록(순서 있음) |
| location | GeoPoint | 필수 | × | 실제 작성 위치. 작성자 본인과 관리자에게만 노출한다 |
| fuzzed | Boolean | 기본 false | ○ | 위치 퍼징 여부 |
| displayLocation | GeoPoint | 파생 | 파생 | `fuzzed`면 격자 중심, 아니면 `location`. 저장해 두되 `fuzzed`가 바뀌면 다시 계산한다 |
| locationTrust | Enum | TRUSTED, SUSPICIOUS | × | 작성 시점의 위치 신뢰도(REJECTED면 생성되지 않는다) |
| zoneId | String | IANA, ≤ 40 | × | 작성 위치의 타임존 |
| visibility | Enum | PUBLIC, FOLLOWERS, RECIPIENTS, PRIVATE | ○ | 공개 범위 |
| recipientGuids | Set<String> | RECIPIENTS일 때 1..`POL-DOODLE-05`, 아니면 비어 있음 | ○ | 지정 수신자 |
| placeGuid | String? | UUID | ○ | 태깅된 장소 |
| commentsEnabled | Boolean | 기본 true | ○ | 댓글 허용 여부 |
| mentions | List<Mention> | ≤ `POL-DOODLE-06`, 파생 | 파생 | 모든 텍스트 레이어에서 추출 |
| status | Enum | ACTIVE, HIDDEN, DELETED | 행위 | 상태(§5) |
| createdAt | Instant | 서버 시각 | × | 작성 시각 |
| updatedAt | Instant | 서버 시각 | 자동 | 마지막 수정 시각 |
| clientCapturedAt | Instant? | — | × | 클라이언트가 보고한 촬영 시각(참고값) |
| version | Long | ≥ 0 | 자동 | 낙관적 락 |

### 3.2 DoodlePage

| Property | Type | 제약 | Description |
|----------|------|------|-------------|
| index | Int | 0..4, Doodle 안에서 유일 | 페이지 순서 |
| background | Media | 필수 | 배경 미디어 |
| textLayers | List<TextLayer> | 0..`POL-DOODLE-03` | 텍스트 레이어(그리는 순서는 `zIndex`) |

### 3.3 Media (VO)

| Property | Type | 제약 | Description |
|----------|------|------|-------------|
| mediaGuid | String | UUID | 업로드 완료된 미디어의 guid. 저장 위치는 인프라가 정한다 |
| type | Enum | IMAGE, VIDEO | 종류 |
| mimeType | String | image/jpeg, image/heic, image/webp, video/mp4 | MIME 타입 |
| width / height | Int | > 0 | 픽셀 크기. 텍스트 레이어 좌표를 다시 계산할 때 쓴다 |
| sizeBytes | Long | > 0, `POL-MEDIA-*` 이하 | 파일 크기(바이트) |
| durationMs | Long? | VIDEO면 필수이고 1..30000, IMAGE면 null | 재생 시간(밀리초) |

> v0과의 차이: `link`(임의 URL) → `mediaGuid`(NFR-SEC-03). `size: Double`(단위 불명) → `sizeBytes: Long`. `length: Int`(단위 불명) → `durationMs: Long`.

### 3.4 TextLayer (VO)

| Property | Type | 제약 | Description |
|----------|------|------|-------------|
| text | String | 1..`POL-DOODLE-02`, 공백만으로는 불가 | 내용. 줄바꿈 허용 |
| x, y | Double | 0.0..1.0 | 배경 미디어 기준 정규화 좌표(레이어 중심). 해상도에 의존하지 않는다 |
| rotation | Double | -180.0..180.0 | 회전(도) |
| scale | Double | 0.5..4.0 | 크기 배율 |
| color | String | `#RRGGBB` 또는 `#RRGGBBAA` | 글자 색 |
| font | Enum | HANDWRITING_1, HANDWRITING_2, MARKER, SPRAY, TYPEWRITER | 폰트. 기본값 HANDWRITING_1 |
| style | Enum | PLAIN, OUTLINE, HIGHLIGHT | 외곽선·배경 강조 |
| zIndex | Int | 0..99 | 그리는 순서 |

> 렌더링 원칙: 클라이언트가 레이어를 겹쳐 그린다. 그래서 같은 데이터로 기기마다 같은 결과가 나오도록 **폰트 목록을 서버와 클라이언트가 함께 관리**한다. 서버는 썸네일 합성에만 같은 폰트를 쓴다.
> 텍스트를 평면 이미지로 굽지 않고 구조화해서 저장하는 이유: 수정(FR-EDIT-01), 멘션 추출, 검색, 신고 검토(텍스트 필터링), 접근성(NFR-UX-03).

### 3.5 Mention (VO)

| Property | Type | 제약 | Description |
|----------|------|------|-------------|
| memberGuid | String | UUID | 멘션된 회원 |
| handleAtWrite | String | ≤ 20 | 작성 당시 핸들(표시용) |

> v0의 `mentionedAt`(Max Length 40의 Timestamp)은 Doodle의 `updatedAt`과 겹치므로 없앴다.
> 핸들을 회원 guid로 확정하는 일은 애플리케이션 서비스가 member 컨텍스트에 물어서 하고, 확정된 Mention을 Command에 담아 넘긴다. 도메인은 외부를 조회하지 않는다.

### 3.6 GeoPoint (VO)

| Property | Type | 제약 |
|----------|------|------|
| latitude | Double | -90.0..90.0 |
| longitude | Double | -180.0..180.0 |
| accuracyMeters | Double? | 0 이상. 표시 위치에서는 null |

### 3.7 Reaction (별도 Aggregate)

| Property | Type | 제약 | Description |
|----------|------|------|-------------|
| guid | String | UUID | 고유 아이디 |
| doodleGuid | String | UUID | 대상 Doodle |
| memberGuid | String | UUID | 반응한 회원 |
| type | Enum | LIKE, VISITED | 종류 |
| createdAt | Instant | 서버 시각 | — |

- 유일성: `(doodleGuid, memberGuid, type)`. DB 유니크 제약으로 강제한다.
- VISITED는 생성할 때 Command에 앱 플랫폼(INV-D08), `LocationTrust.TRUSTED`, "열람 반경 안" 판정 결과가 들어 있어야 한다. 판정은 location 컨텍스트의 도메인 서비스가 한다.
- 취소하면 행을 지운다(하드 삭제). `remove(RemoveCommand(actorGuid, now))`는 본인인지 검사한 뒤 지울 반응을 그대로 돌려준다(`Result<Reaction>`). 애플리케이션 서비스가 행을 지우고 `ReactionRemoved`를 만든다. 반응 수는 읽기 모델이 관리한다.
- `CreateCommand(guid, doodleGuid, memberGuid, type, onSite, locationTrust?, platform, now)`. `guid`는 애플리케이션 서비스가 만들어 넘긴다. `onSite`는 DoodleAccessPolicy가 ON_SITE로 허용했는지 여부다.
- Reaction은 이벤트를 만들거나 보관하지 않는다. `ReactionAdded`와 `ReactionRemoved`는 애플리케이션 서비스(`ReactionService`)가 만든다(OI-C12).

## 4. 불변식

| ID | 불변식 |
|----|--------|
| INV-D01 | 페이지는 1..`POL-DOODLE-01`개이고, `index`는 0부터 연속된다 |
| INV-D02 | 모든 페이지의 텍스트 레이어를 합쳐 1개 이상이다(FR-DOODLE-04) |
| INV-D03 | 모든 텍스트 레이어의 `text` 길이 합은 `POL-DOODLE-04` 이하다. **생성할 때와 수정할 때 모두 검사한다** |
| INV-D04 | `visibility == RECIPIENTS` ⇔ `recipientGuids`가 비어 있지 않다. 작성자 자신은 수신자가 될 수 없다 |
| INV-D05 | `location`, `createdAt`, `zoneId`, `writerGuid`, 배경 미디어는 생성 후 바뀌지 않는다 |
| INV-D06 | `DELETED` 상태에서는 어떤 변경도 할 수 없다. `HIDDEN` 상태에서는 작성자가 삭제만 할 수 있다 |
| INV-D07 | 멘션은 최대 `POL-DOODLE-06`개이고 같은 회원은 한 번만 들어간다. 자기 자신을 멘션해도 알림은 보내지 않는다 |
| INV-D08 | 생성(`create`)과 다녀감(`Reaction.VISITED`)은 앱 플랫폼(`IOS`, `ANDROID`)에서만 허용한다(FR-PLAT-02). 위치와 무관한 수정·삭제·좋아요에는 플랫폼 제약이 없다 |

## 5. 상태 전이

```
          create
            │
            ▼
        ┌────────┐   hide (관리자, 자동 숨김)   ┌────────┐
        │ ACTIVE │ ───────────────────────────▶ │ HIDDEN │
        │        │ ◀─────────────────────────── │        │
        └────────┘   restore (관리자)            └────────┘
            │  delete (작성자, 관리자)               │ delete
            ▼                                        ▼
        ┌─────────┐   POL-RET-01 경과 후 배치에서 영구 삭제
        │ DELETED │ ─────────────────────────────────▶ (purge)
        └─────────┘
```

## 6. 도메인 행위 (Command)

모든 행위는 `Result<Doodle>`을 반환한다(create-domain-model 스킬 규칙). 값이 바뀌지 않는 요청(같은 공개 범위로 변경 등)은 **자기 자신을 그대로** 반환한다. 상태가 바뀌지 않았으므로 뒤따르는 이벤트도 없다(OI-B10).

"뒤따르는 이벤트" 열은 행위가 상태를 바꿨을 때 기록해야 하는 이벤트다. 엔터티는 이벤트를 발행하지 않는다. 애플리케이션 서비스가 변경 전후 상태를 비교해 이벤트를 만들고, 애그리거트를 저장한 트랜잭션 안에서 아웃박스에 기록한다(§7). 괄호 안의 조건도 변경 전후 비교로 판단한다.

| 행위 | Command | 검증 | 뒤따르는 이벤트 |
|------|---------|------|-------------|
| `create` | `CreateCommand(guid, writerGuid, platform, pages, location, locationTrust, zoneId, fuzzed, visibility, recipientGuids, placeGuid, mentions, clientCapturedAt, now)` | INV-D01~04, D07, D08. `locationTrust != REJECTED` | DoodleCreated, RecipientsAssigned(수신자가 있을 때), Mentioned(작성자 본인 제외, 멘션마다) |
| `updateTextLayers` | `UpdateTextLayersCommand(actorGuid, layersByPage, mentions, now)` | actor == writer, INV-D02, D03, D06, D07 | DoodleTextUpdated, Mentioned(새로 추가된 멘션만) |
| `changeVisibility` | `ChangeVisibilityCommand(actorGuid, visibility, recipientGuids, now)` | actor == writer, INV-D04, D06 | DoodleVisibilityChanged, RecipientsAssigned(추가된 수신자만) |
| `changeFuzzing` | `ChangeFuzzingCommand(actorGuid, fuzzed, fuzzedLocation, now)` — `fuzzedLocation`은 LocationFuzzer가 계산한 값. 퍼징을 끌 때는 null이어야 한다 | actor == writer, INV-D06 | DoodleDisplayLocationChanged |
| `changePlace` | `ChangePlaceCommand(actorGuid, placeGuid?, now)` — null이면 태그 해제 | actor == writer, INV-D06. 거리 검증은 애플리케이션 서비스가 한다 | — |
| `setCommentsEnabled` | `SetCommentsEnabledCommand(actorGuid, enabled, now)` | actor == writer | — |
| `delete` | `DeleteCommand(actorGuid, byAdmin = false, reason?, now)` — `byAdmin`은 애플리케이션 계층이 권한을 확인한 뒤에만 true | 작성자 또는 ADMIN. ADMIN이면 reason 필수. HIDDEN도 삭제 가능, DELETED는 불가 | DoodleDeleted |
| `hide` / `restore` | `ModerateCommand(moderationActionGuid, now)` | moderation 컨텍스트만 호출. hide는 ACTIVE에서만, restore는 HIDDEN에서만 | DoodleHidden / DoodleRestored |
| `reconstitute` (팩토리) | `ReconstituteCommand(모든 필드)` | 저장소에서 읽은 값으로 복원한다. INV-D01~04를 다시 검사하고 이벤트는 만들지 않는다. `toReconstituteCommand()`가 반대 방향이다 | — |

- `DoodlePage`도 `reconstitute(DoodlePage.ReconstituteCommand)`로 복원한다. `Media`, `TextLayer`, `Mention`, `GeoPoint`는 `create`로 복원한다(검증이 같다).
- 정책 수치는 `DoodlePolicy` 상수다(D-11).

### 6.1 열람 판정 정책 (도메인 서비스 `DoodleAccessPolicy`)

상세를 열 수 있는지는 Doodle 하나만 보고 정할 수 없다(차단, 팔로우, 방문, 위치 정보가 필요하다). 그래서 순수 함수로 된 도메인 서비스로 만든다.

```
canViewDetail(doodle, viewer: Viewer(memberGuid?, blockedEitherWay, followsWriter, hasVisited), proximity?): AccessDecision
  1. doodle.status != ACTIVE                       → DENY(NOT_FOUND)          # 숨김·삭제는 작성자에게도 감춘다(OI-19)
  2. viewer == writer                              → ALLOW(OWNER)
  3. viewer.blockedEitherWay                       → DENY(NOT_FOUND)
  4. visibility 검사
       PRIVATE                                     → DENY(NOT_FOUND)
       FOLLOWERS  && !viewer.followsWriter         → DENY(FORBIDDEN)
       RECIPIENTS && viewer ∉ recipients           → DENY(NOT_FOUND)
  5. 회원 && viewer.hasVisited                     → ALLOW(REVISIT)           # OI-07. 비회원은 방문 기록이 없다
  6. proximity == null                             → DENY(LOCATION_REQUIRED)
  7. proximity.trust == REJECTED                   → DENY(LOCATION_UNTRUSTED)
  8. proximity.distanceMeters > POL-GEO-02         → DENY(OUT_OF_VIEW_RADIUS) # 정확도 보정을 마친 거리(location §3)
  9.                                               → ALLOW(ON_SITE)           # 회원이면 Visit 기록

공개 범위 검사(4)가 방문 기록(5)보다 앞선다. 방문한 뒤에 PRIVATE으로 바뀐 Doodle은 다시 열 수 없다.
```

> 존재를 감출 대상(PRIVATE, 남의 RECIPIENTS, 차단)은 403이 아니라 404로 응답한다. 403을 주면 "여기에 비공개 Doodle이 있다"는 정보가 새어 나간다.

### 6.2 행위 가능 여부 판정 (`DoodleCapabilityPolicy`, API 링크의 원천)

API는 HATEOAS로 "지금 할 수 있는 행위"를 링크로 준다(api-spec §0.4.2). 링크를 줄지 정하는 규칙은 표현 계층이 아니라 도메인 정책 한 곳에 둔다. 그래야 링크와 실제 허용 여부가 어긋나지 않는다.

```
capabilities(doodle, viewer: Viewer(memberGuid?, locked, platform, locationTrust?, myReactions), access: AccessDecision.Allow): Set<Capability>
  canWrite = 회원 && !locked                                     # 잠긴 회원은 읽기 전용(FR-MOD-06)

  EDIT                 ← canWrite && viewer == writer && status == ACTIVE
  DELETE               ← canWrite && viewer == writer && status != DELETED
  VIEW_REACTIONS       ← canWrite && viewer == writer
  COMMENT              ← canWrite && doodle.commentsEnabled
  LIKE | UNLIKE        ← canWrite, 이미 눌렀는지에 따라 하나
  UNMARK_VISITED       ← canWrite && viewer != writer && 이미 남김          # 플랫폼·위치 무관
  MARK_VISITED         ← canWrite && viewer != writer && 아직 안 남김 && access.mode == ON_SITE
                         && locationTrust == TRUSTED && platform.isApp
  OPEN_IN_APP          ← MARK_VISITED와 조건이 같고 platform == WEB인 경우    # FR-PLAT-02
  SHARE                ← visibility == PUBLIC                               # 비회원 포함
  REPORT               ← 회원 && viewer != writer                           # 잠긴 회원도 신고는 할 수 있다

Capability와 API 링크 관계는 1:1로 대응한다: EDIT→`edit`, DELETE→`fp:delete`, COMMENT→`fp:add-comment`, LIKE→`fp:like`,
UNLIKE→`fp:unlike`, MARK_VISITED→`fp:mark-visited`, UNMARK_VISITED→`fp:unmark-visited`, OPEN_IN_APP→`fp:open-in-app`,
SHARE→`fp:share`, REPORT→`fp:report`, VIEW_REACTIONS→`fp:reactions`.
```

## 7. 도메인 이벤트

| 이벤트 | 페이로드 | 주요 구독자 |
|--------|----------|-------------|
| DoodleCreated | doodleGuid, writerGuid, visibility, displayLocation, placeGuid, occurredAt | 히트맵, 장소 집계, 팔로잉 소식, 썸네일 생성 |
| DoodleTextUpdated | doodleGuid, writerGuid, occurredAt | 수정 이력, 콘텐츠 필터 |
| DoodleVisibilityChanged | doodleGuid, previous, new, occurredAt | 히트맵, 읽기 모델, 댓글 노출 |
| DoodleDisplayLocationChanged | doodleGuid, displayLocation, occurredAt | 읽기 모델, 히트맵 |
| RecipientsAssigned | doodleGuid, writerGuid, recipientGuids, displayLocation, occurredAt | 알림 |
| Mentioned | doodleGuid, sourceType(DOODLE/COMMENT), sourceGuid, mentionedByGuid, mentionedMemberGuid, occurredAt | 알림 |
| DoodleDeleted | doodleGuid, writerGuid, byAdmin, occurredAt | 댓글(연쇄 비노출), 반응, 방문, 읽기 모델 |
| DoodleHidden / DoodleRestored | doodleGuid, moderationActionGuid, occurredAt | 읽기 모델, 알림 |
| ReactionAdded / ReactionRemoved | reactionGuid, doodleGuid, memberGuid, type, occurredAt | 반응 수 읽기 모델, 알림 |

> 이벤트에는 **이전 텍스트 내용을 넣지 않는다**(v0의 `previousMessage` 삭제). 이벤트는 여러 구독자에게 퍼지고 오래 보관될 수 있어서, 작성자가 지운 내용이 남게 된다. 수정 이력은 이력 저장소 한 곳에서만 보관한다.
> ⚠️ **변경 예정(OI-C12)**: Reaction은 2026-12-06에 옮겼다(`ReactionService`). Doodle은 아직 애그리거트가 이벤트를 내부 목록(`events`)에 쌓는다. 프로젝트 규칙(`.claude/rules/domain-layer.md`)에 따라, 애플리케이션 서비스가 변경 전후 상태로 이벤트를 만들고 애그리거트를 저장한 트랜잭션 안에서 아웃박스에 기록하는 방식으로 바꾼다.

## 8. Repository Port

```kotlin
interface DoodleRepository {
    suspend fun save(doodle: Doodle): Doodle                    // version 불일치 시 OptimisticLockException
    suspend fun findByGuid(guid: String): Doodle?
    suspend fun findByWriter(writerGuid: String, visibility: Visibility?, cursor: String?, size: Int): Slice<Doodle>   // 삭제된 것 제외, 최신순
}
```

```kotlin
interface ReactionRepository {
    suspend fun save(reaction: Reaction): Reaction                 // (doodleGuid, memberGuid, type) 유니크 제약
    suspend fun find(doodleGuid: String, memberGuid: String, type: Reaction.Type): Reaction?
    suspend fun delete(guid: String)                               // 반응은 하드 삭제
}
```

- `Slice<T>(items, nextCursor)`는 커서를 해석하지 않는 불투명 문자열로 다룬다(api-spec §0.6).
- 근처 탐색, 받은 Doodle, 팔로잉 소식, 히트맵은 **읽기 모델(Query 쪽)** 이 맡는다. 애그리거트 Repository에 `findNearby`를 두지 않는다. 목록에는 애그리거트 전체가 필요 없고 거리와 집계 값이 필요하기 때문이다.
- 하드 삭제 `delete(guid)`는 Port에 두지 않는다. 삭제는 상태 전이로 처리하고, 영구 삭제는 별도 배치가 한다.

```kotlin
// Query 쪽(애플리케이션 계층)
interface DoodleQueryPort {
    suspend fun findNearby(center: GeoPoint, radiusMeters: Int, viewerGuid: String?, sort: Sort, cursor: Cursor?, size: Int): Slice<DoodlePreview>
    suspend fun findReceived(recipientGuid: String, cursor: Cursor?, size: Int): Slice<DoodlePreview>
}
```

## 9. 저장 모델 참고(비규범)

- `doodle` 테이블: `location POINT SRID 4326 NOT NULL` + `SPATIAL INDEX`, `display_location POINT`, 상태와 공개 범위 컬럼
- `doodle_page`, `doodle_text_layer`: 애그리거트와 함께 저장. 또는 `pages JSON` 하나로 저장(조회가 항상 애그리거트 단위이므로 JSON도 괜찮다)
- `doodle_recipient(doodle_guid, member_guid)`: 받은 Doodle 조회용 인덱스
- MySQL에서 `ST_Distance_Sphere`로 정렬하면 반경 안의 모든 행을 계산하므로, 먼저 `MBRContains`로 범위를 좁혀야 한다(NFR-PERF-01)
