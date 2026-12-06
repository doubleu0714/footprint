---
name: ddd-tactical
description: 애그리거트 경계를 정하거나, 애그리거트 간 참조·트랜잭션 범위·일관성을 설계할 때, 도메인 이벤트·리포지토리·애플리케이션 서비스·바운디드 컨텍스트 간 통합을 설계할 때 사용. 엔터티 vs 값 객체 판단, 여러 애그리거트를 한 번에 수정하려는 상황에서도 사용. 반 버논 『도메인 주도 설계 구현』 기반. 엔터티 코드 형식은 domain-entity-rule 스킬을 따른다.
---

# DDD Tactical Design (『도메인 주도 설계 구현』)

엔터티 **코드 형식**(private 생성자, `Result<T>`, `~Command`)은 domain-entity-rule이 정한다. 이 스킬은 **모델의 경계와 관계**를 정한다.

## 0. 기준 문서

- 용어: `spec/glossary.md`가 유비쿼터스 언어의 원천이다. 클래스·메서드·필드 이름은 용어집과 같아야 한다. 용어집에 없는 개념이 필요하면 코드보다 용어집을 먼저 고친다.
- 애그리거트와 불변식: `spec/*-domain.md`. 코드가 스펙과 다르면 `spec/open-issues.md` §3에 기록한다.
- 바운디드 컨텍스트 = 스펙의 도메인 문서 단위(doodle, comment, member, location, moderation, notification). `domain` 패키지 하위 모듈도 이 단위로 나눈다.

## 1. 애그리거트 설계 4원칙

| 원칙 | 규칙 | 위반 신호 |
|------|------|-----------|
| **진짜 불변식을 일관성 경계 안에서 모델링** | 애그리거트는 "같은 트랜잭션 안에서 항상 참이어야 하는 규칙"을 지키는 단위다. 화면에 같이 나온다는 이유로 묶지 않는다 | 불변식 없이 편의상 하위 컬렉션을 포함함 |
| **작은 애그리거트** | 루트 엔터티 + 꼭 필요한 값 객체만 둔다. 하위 컬렉션이 무한히 커질 수 있으면 별도 애그리거트로 분리한다 | Doodle 안에 `List<Comment>`, `List<Reaction>` |
| **다른 애그리거트는 ID로 참조** | 객체 참조 대신 `MemberId`, `DoodleId` 같은 식별자 value class로 참조한다 | 엔터티 프로퍼티 타입이 다른 애그리거트 루트 |
| **경계 밖은 결과적 일관성** | 한 트랜잭션에서는 애그리거트 인스턴스 하나만 수정한다. 다른 애그리거트에 반영할 내용은 도메인 이벤트로 전파한다 | 서비스 메서드 하나에서 두 애그리거트의 `save` 호출 |

**결과적 일관성 판단 질문**: "이 규칙을 지키는 책임이 요청한 사용자에게 있는가?" 그렇다면 트랜잭션 일관성을 쓰고, 다른 사용자·시스템의 책임이라면 결과적 일관성을 쓴다 (예: 댓글 작성 → 원글 작성자 알림은 결과적 일관성).

## 2. 엔터티 vs 값 객체

- **값 객체를 먼저 고려한다.** 식별성이 필요하고 생명주기 동안 상태가 바뀌는 개념만 엔터티로 만든다.
- 값 객체: 불변, 전체 값으로 동등성 판단, 생성 시 자기 검증, 부수 효과 없는 함수만 가짐. 예: 좌표, 퍼징된 위치, 반경, 기간.
- 값 객체는 `data class`(여러 필드) 또는 `@JvmInline value class`(단일 필드)로 만들고, 팩토리에서 검증한다.

## 3. 도메인 이벤트

- 이름은 과거형 + 유비쿼터스 언어로 짓는다: `DoodleCreated`, `CommentPosted`, `MemberBlocked`.
- 이벤트는 불변이며 `occurredAt`과 관련 애그리거트 ID를 가진다. 애그리거트 객체 자체를 담지 않는다.
- 이벤트는 해당 애그리거트를 저장한 **같은 트랜잭션 안에서** 기록하고(아웃박스), 발행은 커밋 이후에 한다. 저장 후 바로 발행하면, 커밋이 실패했는데 이벤트만 나가는 경우가 생긴다.
- 구독 측은 멱등하게 처리한다 (같은 이벤트가 두 번 와도 결과가 같아야 한다).
- **이벤트 생성 위치: 애플리케이션 서비스.** 엔터티는 새 상태만 반환하고 이벤트를 모른다. 서비스가 호출한 도메인 메서드와 변경 전후 상태를 보고 이벤트를 만든다 (domain-entity-rule).
    - 이벤트 타입은 도메인 모듈에 둔다. 서비스 패키지에 두지 않는다.
    - 같은 상태 변화를 일으키는 유스케이스가 여러 개면, 이벤트 생성 코드가 서비스마다 흩어지기 쉽다. 이벤트를 빠뜨리지 않도록, 변화→이벤트 매핑을 순수 함수 하나로 모으고(예: `DoodleEvents.of(before, after)`), 그 함수를 단위 테스트한다.
    - 조건부 이벤트(상태가 실제로 바뀐 경우에만 발행)는 `before != after` 같은 비교로 판단한다. 도메인 메서드를 호출했다는 사실만으로 발행하지 않는다.

## 4. 리포지토리

- 애그리거트 루트당 하나만 만든다. 하위 엔터티 전용 리포지토리는 만들지 않는다.
- 인터페이스는 도메인 모듈에, 구현(R2DBC)은 인프라 계층에 둔다. 도메인은 Spring Data 타입에 의존하지 않는다(POKO).
- 컬렉션 지향(`add`/`remove`) 대신 영속성 지향(`save`)을 쓴다. 불변 엔터티는 변경할 때마다 새 객체가 생기므로 `save`가 자연스럽다.
- 동시 수정 충돌은 낙관적 잠금(`version`)으로 막는다. 마지막 저장이 앞선 저장을 덮어쓰게 두지 않는다.

## 5. 애플리케이션 서비스

- 유스케이스 하나 = 메서드 하나. 흐름은 **로드 → 도메인 메서드 호출 → 저장 → 이벤트 기록**만 한다.
- 비즈니스 규칙(`if` 분기로 도메인 상태 판단)이 서비스에 생기면, 도메인으로 옮긴다(refactoring 스킬의 "기능 편애" 참조).
- 트랜잭션 경계는 애플리케이션 서비스 메서드에 둔다.
- 권한·인증 같은 보안 관심사는 애플리케이션 서비스에서 처리한다. 도메인 규칙인 권한(예: 작성자만 수정 가능)은 도메인에 둔다.

## 6. 컨텍스트 간 통합

- 다른 컨텍스트의 모델을 그대로 가져다 쓰지 않는다. 받는 쪽 언어로 번역하는 **부패 방지 계층(ACL)**을 둔다. 예: notification 컨텍스트는 member의 `Member`가 아니라 자신의 `Recipient`를 쓴다.
- 동기 호출보다 도메인 이벤트 기반 통합을 우선한다.

## 7. 예시

```kotlin
// 나쁨: 큰 애그리거트, 객체 참조, 한 트랜잭션에서 여러 애그리거트 수정
data class Doodle(val author: Member, val comments: List<Comment>, val reactionCount: Int)

suspend fun postComment(cmd: PostCommentCommand) {
    val doodle = doodleRepository.findById(cmd.doodleId)
    commentRepository.save(Comment.create(...))
    doodleRepository.save(doodle.increaseCommentCount())   // 두 번째 애그리거트 수정
}

// 좋음: ID 참조, 애그리거트 하나만 수정, 나머지는 이벤트로 결과적 일관성
data class Comment private constructor(val id: CommentId, val doodleId: DoodleId, val authorId: MemberId, ...)

suspend fun postComment(cmd: PostCommentCommand): CommentId {
    val comment = Comment.create(cmd.toDomainCommand()).getOrThrow()
    commentRepository.save(comment)
    outbox.record(CommentPosted(comment.id, comment.doodleId, occurredAt = clock.instant()))
    return comment.id
}
// Doodle의 댓글 수 갱신, 알림 발송은 CommentPosted 구독자가 각자 트랜잭션에서 처리
```

## 8. 흔한 실수

- 테이블 구조(JOIN)에 맞춰 애그리거트를 정함 → 애그리거트는 불변식을 기준으로 정하고, 조회 화면은 별도 조회 모델(read model)로 해결한다.
- 카운터(댓글 수, 반응 수)를 원 애그리거트의 불변식으로 착각함 → 대부분 결과적 일관성으로 충분하다. 정확한 값이 반드시 즉시 필요한지 PRD 정책을 확인한다.
- 리포지토리에 조회 화면용 메서드를 계속 추가함 → 조회 전용 쿼리 서비스로 분리한다.
