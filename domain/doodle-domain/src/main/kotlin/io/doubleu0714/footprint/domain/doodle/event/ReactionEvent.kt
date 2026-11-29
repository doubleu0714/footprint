package io.doubleu0714.footprint.domain.doodle.event

import io.doubleu0714.footprint.domain.doodle.Reaction
import java.time.Instant

/**
 * ReactionEvent
 * 반응 수 읽기 모델과 알림이 구독한다.
 */
sealed class ReactionEvent {
    abstract val reactionGuid: String
    abstract val doodleGuid: String
    abstract val occurredAt: Instant

    data class ReactionAdded(
        override val reactionGuid: String,
        override val doodleGuid: String,
        val memberGuid: String,
        val type: Reaction.Type,
        override val occurredAt: Instant,
    ) : ReactionEvent()

    data class ReactionRemoved(
        override val reactionGuid: String,
        override val doodleGuid: String,
        val memberGuid: String,
        val type: Reaction.Type,
        override val occurredAt: Instant,
    ) : ReactionEvent()
}
