# 도메인 스펙: Comment

> 원본: [archive/v0/comment-domain.md](archive/v0/comment-domain.md). v0 속성 표는 Content 표를 복사한 것(위도, 경도, 미디어 포함)이라 전부 새로 작성했다.
> 관련 요구사항: FR-CMT-*, FR-NOTI-01~02, FR-SPAM-03

## 1. 모듈

| 항목 | 값 |
|------|-----|
| Gradle 모듈 | `domain:comment-domain` (신규) |
| 패키지 | `io.doubleu0714.footprint.domain.comment` |
| Bounded Context | Comment |
| 외부 참조 | `doodleGuid`(Doodle), `writerGuid`(Member) — guid로만 참조 |

## 2. 도메인 모델

| Name | Type | Aggregate Root | Description |
|------|------|:--------------:|-------------|
| Comment | Entity | Y | Doodle에 단 댓글 또는 댓글에 단 답글 |
| Mention | VO | N | doodle-domain의 Mention과 같은 구조. 컨텍스트마다 따로 둔다(open-issues D-10) |

### 2.1 설계 결정

- **댓글과 답글을 같은 애그리거트 타입으로 다룬다.** `parentGuid`가 null이면 댓글, 아니면 답글이다. 답글을 Comment 안의 컬렉션으로 두면 v0 코드처럼 애그리거트가 한없이 커진다.
- **답글은 깊이 1로 제한한다.** 답글에 답글을 달면 애플리케이션 서비스가 `parentGuid`를 최상위 댓글로 바꾸고, 원래 답글 작성자를 자동으로 멘션한다.
- **Doodle에 대한 검증(존재, 열람 권한, 댓글 허용)은 애플리케이션 서비스가 한다.** 결과는 Command에 담아 넘긴다. Comment 애그리거트는 Doodle을 조회하지 않는다.

## 3. 속성 명세

| Property | Type | 제약 | 변경 | Description |
|----------|------|------|:----:|-------------|
| guid | String | UUID, 36 | × | 고유 아이디 |
| doodleGuid | String | UUID | × | 대상 Doodle |
| parentGuid | String? | UUID. 부모는 같은 Doodle의 최상위 댓글이어야 한다 | × | null이면 댓글, 값이 있으면 답글 |
| writerGuid | String | UUID | × | 작성자. **v0 코드에는 이 값이 없어 본인 확인을 할 수 없었다** |
| message | String | 1..`POL-CMT-01`, 공백만으로는 불가 | ○ | 내용 |
| mentions | List<Mention> | ≤ `POL-DOODLE-06` | 파생 | 멘션 |
| status | Enum | ACTIVE, DELETED, HIDDEN | 행위 | 상태 |
| deletedBy | Enum? | WRITER, DOODLE_OWNER, ADMIN | — | 누가 지웠는지 |
| edited | Boolean | — | 자동 | 수정 여부 |
| createdAt / updatedAt | Instant | 서버 시각 | — | — |
| version | Long | — | 자동 | 낙관적 락 |

> v0에 있던 `timezone`과 클라이언트가 보낸 `wroteAt`은 없앴다. 댓글은 위치 개념이 없고, 시각은 서버가 정한다(glossary 시간 규칙).

## 4. 불변식

| ID | 불변식 |
|----|--------|
| INV-C01 | 수정과 삭제는 작성자만 할 수 있다. 단 삭제는 Doodle 작성자(`DOODLE_OWNER`)와 ADMIN도 할 수 있다 |
| INV-C02 | `DELETED`/`HIDDEN` 상태에서는 수정할 수 없다 |
| INV-C03 | 수정할 때도 길이 제약(`POL-CMT-01`)을 검사한다 |
| INV-C04 | 답글의 부모는 `parentGuid == null`이어야 한다(깊이 1) |

## 5. 도메인 행위

| 행위 | Command | 검증 | 이벤트 |
|------|---------|------|--------|
| `create` | `CreateCommand(guid, doodleGuid, doodleWriterGuid, commentsEnabled, parent: ParentRef?, writerGuid, message, mentions, now)` — `ParentRef(guid, doodleGuid, writerGuid, isTopLevel)` | `commentsEnabled == true`(FR-CMT-06), INV-C03, C04. 부모의 doodleGuid가 같아야 한다. 멘션은 중복 제거 후 최대 `POL-DOODLE-06` | CommentCreated, Mentioned(자기 자신 제외) |
| `edit` | `EditCommand(actorGuid, message, mentions, now)` | INV-C01~03 | CommentEdited, Mentioned(새 멘션만) |
| `delete` | `DeleteCommand(actorGuid, doodleWriterGuid, isAdmin, now)` | INV-C01. **누가 지웠는지(`deletedBy`)는 도메인이 판정한다**: actor == writer → WRITER, actor == doodleWriterGuid → DOODLE_OWNER, isAdmin → ADMIN, 그 밖에는 실패. 호출자가 보낸 역할을 그대로 믿지 않기 위해서다 | CommentDeleted |
| `hide` / `restore` | `ModerateCommand(moderationActionGuid, now)` | moderation 컨텍스트만 호출. hide는 ACTIVE에서만, restore는 HIDDEN에서만 | CommentHidden / CommentRestored |
| `reconstitute` (팩토리) | `ReconstituteCommand(모든 필드)` | 저장소에서 읽은 값으로 복원한다. DELETED면 `deletedBy`가 필요하다 | — |

- `edit`은 내용과 멘션이 그대로면 자기 자신을 반환한다(이벤트 없음).
- `guid`는 애플리케이션 서비스가 만들어 `CreateCommand`로 넘긴다(OI-C13).
- 정책 수치는 `CommentPolicy` 상수다(D-11).

### 5.1 삭제한 댓글의 표시

- 답글이 있는 댓글을 지우면 `message`를 응답에서 빼고 "삭제된 댓글입니다"로 표시하며, 답글은 그대로 보인다(FR-CMT-05).
- 답글이 없는 댓글을 지우면 목록에서 아예 뺀다.

### 5.2 Doodle 상태가 바뀔 때의 처리(이벤트 구독)

| 수신 이벤트 | 처리 |
|-------------|------|
| DoodleDeleted | 해당 Doodle의 댓글을 조회 대상에서 뺀다(읽기 모델에서 제외). 데이터는 Doodle을 영구 삭제할 때 함께 지운다 |
| DoodleHidden | 댓글 조회 API가 Doodle 열람 판정에서 막히므로 따로 처리하지 않는다 |
| DoodleVisibilityChanged → PRIVATE | 댓글은 남는다. 열람 판정이 막아 준다 |

## 6. 이벤트

| 이벤트 | 페이로드 | 구독자 |
|--------|----------|--------|
| CommentCreated | commentGuid, doodleGuid, parentGuid, writerGuid, parentWriterGuid, doodleWriterGuid, occurredAt | 알림(FR-NOTI-02), 댓글 수 읽기 모델 |
| CommentEdited | commentGuid, doodleGuid, occurredAt | 수정 이력 |
| CommentDeleted | commentGuid, doodleGuid, deletedBy, occurredAt | 댓글 수 읽기 모델 |
| CommentHidden / CommentRestored | commentGuid, doodleGuid, moderationActionGuid, occurredAt | 댓글 수 읽기 모델, 알림(MODERATION) |
| Mentioned | commentGuid, doodleGuid, mentionedByGuid, mentionedMemberGuid, occurredAt | 알림 |

> 알림 수신자를 정하려면 `parentWriterGuid`와 `doodleWriterGuid`가 필요하다. 이 값은 애플리케이션 서비스가 Command를 만들 때 넣어 준다.

## 7. Repository Port

```kotlin
interface CommentRepository {
    suspend fun save(comment: Comment): Comment
    suspend fun findByGuid(guid: String): Comment?
    suspend fun findTopLevel(doodleGuid: String, cursor: String?, size: Int): Slice<Comment>   // 오래된 순
    suspend fun findReplies(parentGuid: String, cursor: String?, size: Int): Slice<Comment>
    suspend fun countReplies(parentGuids: Collection<String>): Map<String, Int>
}
```
