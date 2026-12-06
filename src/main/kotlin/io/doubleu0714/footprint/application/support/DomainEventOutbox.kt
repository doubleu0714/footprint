package io.doubleu0714.footprint.application.support

/**
 * 도메인 이벤트를 기록하는 Port. 애그리거트를 저장한 트랜잭션 안에서 아웃박스에 남기고,
 * 실제 발행은 커밋 이후 별도 릴레이가 한다(ddd-tactical 스킬 §3). 구현은 인프라 계층에 둔다.
 */
interface DomainEventOutbox {
    suspend fun append(events: List<Any>)
}
