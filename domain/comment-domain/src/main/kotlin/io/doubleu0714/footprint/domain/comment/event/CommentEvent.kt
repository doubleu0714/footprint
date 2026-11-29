package io.doubleu0714.footprint.domain.comment.event

import io.doubleu0714.footprint.domain.comment.Comment
import java.time.Instant

/**
 * CommentEvent
 * Comment 애그리거트가 발행하는 도메인 이벤트 (spec/comment-domain.md §6)
 */
sealed class CommentEvent {
    abstract val commentGuid: String
    abstract val doodleGuid: String
    abstract val occurredAt: Instant

    /** 알림 수신자를 정할 수 있도록 부모 댓글 작성자와 Doodle 작성자를 함께 싣는다. */
    data class CommentCreated(
        override val commentGuid: String,
        override val doodleGuid: String,
        val parentGuid: String?,
        val writerGuid: String,
        val parentWriterGuid: String?,
        val doodleWriterGuid: String,
        override val occurredAt: Instant,
    ) : CommentEvent()

    data class CommentEdited(
        override val commentGuid: String,
        override val doodleGuid: String,
        override val occurredAt: Instant,
    ) : CommentEvent()

    data class CommentDeleted(
        override val commentGuid: String,
        override val doodleGuid: String,
        val deletedBy: Comment.DeletedBy,
        override val occurredAt: Instant,
    ) : CommentEvent()

    data class CommentHidden(
        override val commentGuid: String,
        override val doodleGuid: String,
        val moderationActionGuid: String,
        override val occurredAt: Instant,
    ) : CommentEvent()

    data class CommentRestored(
        override val commentGuid: String,
        override val doodleGuid: String,
        val moderationActionGuid: String,
        override val occurredAt: Instant,
    ) : CommentEvent()

    /** 새로 멘션된 회원 한 명마다 하나씩 발행한다. 자기 자신은 제외한다. */
    data class Mentioned(
        override val commentGuid: String,
        override val doodleGuid: String,
        val mentionedByGuid: String,
        val mentionedMemberGuid: String,
        override val occurredAt: Instant,
    ) : CommentEvent()
}
