package io.doubleu0714.footprint.domain.content.event

import io.doubleu0714.footprint.domain.content.Content
import java.time.ZonedDateTime

/**
 * ContentEvent
 * Content 도메인에서 발생하는 모든 도메인 이벤트를 정의하는 sealed class
 * 외부 시스템(알림, CQRS Read Model 갱신 등)과의 통합에 활용된다.
 */
sealed class ContentEvent {
    /** 이벤트가 발생한 시각 */
    abstract val occurredAt: ZonedDateTime

    /**
     * Content가 새로 생성되었을 때 발생하는 이벤트
     * @param contentGuid 생성된 Content의 고유 아이디
     * @param writerGuid 작성자의 고유 아이디
     * @param visibility 초기 공개 여부
     * @param occurredAt 이벤트 발생 시각
     */
    data class ContentCreatedEvent(
        val contentGuid: String,
        val writerGuid: String,
        val visibility: Content.Visibility,
        override val occurredAt: ZonedDateTime,
    ) : ContentEvent()

    /**
     * Content의 메시지(글 내용)가 수정되었을 때 발생하는 이벤트
     * @param contentGuid 수정된 Content의 고유 아이디
     * @param writerGuid 작성자의 고유 아이디
     * @param previousMessage 변경 전 메시지
     * @param newMessage 변경 후 메시지
     * @param occurredAt 이벤트 발생 시각
     */
    data class ContentUpdatedEvent(
        val contentGuid: String,
        val writerGuid: String,
        val previousMessage: String,
        val newMessage: String,
        override val occurredAt: ZonedDateTime,
    ) : ContentEvent()

    /**
     * Content의 공개 여부(Visibility)가 변경되었을 때 발생하는 이벤트
     * @param contentGuid 변경된 Content의 고유 아이디
     * @param writerGuid 작성자의 고유 아이디
     * @param previousVisibility 변경 전 공개 여부
     * @param newVisibility 변경 후 공개 여부
     * @param occurredAt 이벤트 발생 시각
     */
    data class ContentVisibilityChangedEvent(
        val contentGuid: String,
        val writerGuid: String,
        val previousVisibility: Content.Visibility,
        val newVisibility: Content.Visibility,
        override val occurredAt: ZonedDateTime,
    ) : ContentEvent()

    /**
     * Content가 삭제되었을 때 발생하는 이벤트
     * @param contentGuid 삭제된 Content의 고유 아이디
     * @param writerGuid 작성자의 고유 아이디
     * @param occurredAt 이벤트 발생 시각
     */
    data class ContentDeletedEvent(
        val contentGuid: String,
        val writerGuid: String,
        override val occurredAt: ZonedDateTime,
    ) : ContentEvent()

    /**
     * Content에 댓글이 추가되었을 때 발생하는 이벤트
     * @param contentGuid 댓글이 추가된 Content의 고유 아이디
     * @param commentGuid 추가된 댓글의 고유 아이디
     * @param commenterGuid 댓글 작성자의 고유 아이디
     * @param occurredAt 이벤트 발생 시각
     */
    data class CommentAddedEvent(
        val contentGuid: String,
        val commentGuid: String,
        val commenterGuid: String,
        override val occurredAt: ZonedDateTime,
    ) : ContentEvent()

    /**
     * Content에서 댓글이 삭제되었을 때 발생하는 이벤트
     * @param contentGuid 댓글이 삭제된 Content의 고유 아이디
     * @param commentGuid 삭제된 댓글의 고유 아이디
     * @param occurredAt 이벤트 발생 시각
     */
    data class CommentRemovedEvent(
        val contentGuid: String,
        val commentGuid: String,
        override val occurredAt: ZonedDateTime,
    ) : ContentEvent()

    /**
     * 댓글에 답글이 추가되었을 때 발생하는 이벤트
     * @param contentGuid 대상 Content의 고유 아이디
     * @param commentGuid 답글이 추가된 댓글의 고유 아이디
     * @param replyGuid 추가된 답글의 고유 아이디
     * @param replierGuid 답글 작성자의 고유 아이디
     * @param occurredAt 이벤트 발생 시각
     */
    data class ReplyAddedEvent(
        val contentGuid: String,
        val commentGuid: String,
        val replyGuid: String,
        val replierGuid: String,
        override val occurredAt: ZonedDateTime,
    ) : ContentEvent()

    /**
     * 댓글에서 답글이 삭제되었을 때 발생하는 이벤트
     * @param contentGuid 대상 Content의 고유 아이디
     * @param commentGuid 답글이 삭제된 댓글의 고유 아이디
     * @param replyGuid 삭제된 답글의 고유 아이디
     * @param occurredAt 이벤트 발생 시각
     */
    data class ReplyRemovedEvent(
        val contentGuid: String,
        val commentGuid: String,
        val replyGuid: String,
        override val occurredAt: ZonedDateTime,
    ) : ContentEvent()

    /**
     * 글/댓글/답글에서 특정 회원이 멘션(@아이디)되었을 때 발생하는 이벤트
     * 멘션 알림 발송에 활용된다.
     * @param contentGuid 멘션이 발생한 Content의 고유 아이디
     * @param mentionedByGuid 멘션을 한 작성자의 고유 아이디
     * @param mentionedUserGuid 멘션된 회원의 고유 아이디
     * @param sourceType 멘션이 발생한 출처 (Content 글, Comment, Reply 구분)
     * @param sourceGuid 멘션이 발생한 출처의 고유 아이디 (댓글 guid 또는 답글 guid)
     * @param occurredAt 이벤트 발생 시각
     */
    data class MentionedEvent(
        val contentGuid: String,
        val mentionedByGuid: String,
        val mentionedUserGuid: String,
        val sourceType: SourceType,
        val sourceGuid: String,
        override val occurredAt: ZonedDateTime,
    ) : ContentEvent() {
        enum class SourceType {
            CONTENT,
            COMMENT,
            REPLY,
        }
    }
}
