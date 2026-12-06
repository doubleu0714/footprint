package io.doubleu0714.footprint.domain.comment

import io.doubleu0714.footprint.domain.comment.event.CommentEvent
import java.time.Instant
import kotlin.ConsistentCopyVisibility

/**
 * Comment Aggregate Root
 * Doodle에 단 댓글(parentGuid == null) 또는 댓글에 단 답글. 답글 깊이는 1단계다 (spec/comment-domain.md)
 *
 * Doodle의 존재와 열람 권한은 애플리케이션 서비스가 확인하고, 필요한 값만 Command에 담아 넘긴다.
 */
@ConsistentCopyVisibility
data class Comment private constructor(
    val guid: String,
    val doodleGuid: String,
    val parentGuid: String?,
    val writerGuid: String,
    val message: String,
    val mentions: List<Mention>,
    val status: Status,
    val deletedBy: DeletedBy?,
    val edited: Boolean,
    val createdAt: Instant,
    val updatedAt: Instant,
    val version: Long,
    val events: List<CommentEvent>,
) {
    enum class Status { ACTIVE, HIDDEN, DELETED }

    enum class DeletedBy { WRITER, DOODLE_OWNER, ADMIN }

    /** 답글을 달 대상 댓글. 답글에 답글을 달면 애플리케이션 서비스가 최상위 댓글로 바꿔서 넘긴다. */
    data class ParentRef(
        val guid: String,
        val doodleGuid: String,
        val writerGuid: String,
        val isTopLevel: Boolean,
    )

    /** [guid]는 애플리케이션 서비스가 만들어 넘긴다(도메인은 ID를 생성하지 않는다). */
    data class CreateCommand(
        val guid: String,
        val doodleGuid: String,
        val doodleWriterGuid: String,
        val commentsEnabled: Boolean,
        val parent: ParentRef?,
        val writerGuid: String,
        val message: String,
        val mentions: List<Mention.CreateCommand>,
        val now: Instant,
    )

    /** [mentions]는 수정한 뒤의 전체 멘션이다. */
    data class EditCommand(
        val actorGuid: String,
        val message: String,
        val mentions: List<Mention.CreateCommand>,
        val now: Instant,
    )

    /** [isAdmin]은 애플리케이션 계층이 권한을 확인한 뒤에만 true로 넘긴다. */
    data class DeleteCommand(
        val actorGuid: String,
        val doodleWriterGuid: String,
        val isAdmin: Boolean,
        val now: Instant,
    )

    data class ModerateCommand(
        val moderationActionGuid: String,
        val now: Instant,
    )

    data class ReconstituteCommand(
        val guid: String,
        val doodleGuid: String,
        val parentGuid: String?,
        val writerGuid: String,
        val message: String,
        val mentions: List<Mention>,
        val status: Status,
        val deletedBy: DeletedBy?,
        val edited: Boolean,
        val createdAt: Instant,
        val updatedAt: Instant,
        val version: Long,
    )

    fun edit(command: EditCommand): Result<Comment> =
        runCatching {
            require(command.actorGuid == writerGuid) { "작성자만 댓글을 수정할 수 있습니다." }
            check(status == Status.ACTIVE) { "활성 상태의 댓글만 수정할 수 있습니다." }
            validateMessage(command.message)
            val updatedMentions = createMentions(command.mentions)
            if (command.message == message && updatedMentions == mentions) return@runCatching this

            val addedMentions =
                updatedMentions.filterNot { mention ->
                    mentions.any { existing ->
                        existing.memberGuid ==
                            mention.memberGuid
                    }
                }
            val newEvents =
                listOf(CommentEvent.CommentEdited(guid, doodleGuid, command.now)) +
                    mentionedEvents(guid, doodleGuid, writerGuid, addedMentions, command.now)

            copy(
                message = command.message,
                mentions = updatedMentions,
                edited = true,
                updatedAt = command.now,
                events = events + newEvents,
            )
        }

    fun delete(command: DeleteCommand): Result<Comment> =
        runCatching {
            check(status != Status.DELETED) { "이미 삭제된 댓글입니다." }
            val deleter =
                when {
                    command.actorGuid == writerGuid -> DeletedBy.WRITER
                    command.actorGuid == command.doodleWriterGuid -> DeletedBy.DOODLE_OWNER
                    command.isAdmin -> DeletedBy.ADMIN
                    else -> throw IllegalArgumentException("댓글을 삭제할 권한이 없습니다.")
                }

            copy(
                status = Status.DELETED,
                deletedBy = deleter,
                updatedAt = command.now,
                events = events + CommentEvent.CommentDeleted(guid, doodleGuid, deleter, command.now),
            )
        }

    fun hide(command: ModerateCommand): Result<Comment> =
        runCatching {
            check(status == Status.ACTIVE) { "활성 상태의 댓글만 숨길 수 있습니다." }

            copy(
                status = Status.HIDDEN,
                updatedAt = command.now,
                events =
                    events + CommentEvent.CommentHidden(guid, doodleGuid, command.moderationActionGuid, command.now),
            )
        }

    fun restore(command: ModerateCommand): Result<Comment> =
        runCatching {
            check(status == Status.HIDDEN) { "숨겨진 댓글만 복구할 수 있습니다." }

            copy(
                status = Status.ACTIVE,
                updatedAt = command.now,
                events =
                    events + CommentEvent.CommentRestored(guid, doodleGuid, command.moderationActionGuid, command.now),
            )
        }

    /** 발행을 마친 이벤트를 비운 사본을 돌려준다. */
    fun withoutEvents(): Comment = copy(events = emptyList())

    fun toReconstituteCommand(): ReconstituteCommand =
        ReconstituteCommand(
            guid = guid,
            doodleGuid = doodleGuid,
            parentGuid = parentGuid,
            writerGuid = writerGuid,
            message = message,
            mentions = mentions,
            status = status,
            deletedBy = deletedBy,
            edited = edited,
            createdAt = createdAt,
            updatedAt = updatedAt,
            version = version,
        )

    companion object {
        fun create(command: CreateCommand): Result<Comment> =
            runCatching {
                require(command.guid.isNotBlank()) { "댓글 고유 아이디는 공백일 수 없습니다." }
                require(command.doodleGuid.isNotBlank()) { "Doodle 고유 아이디는 공백일 수 없습니다." }
                require(command.writerGuid.isNotBlank()) { "작성자 고유 아이디는 공백일 수 없습니다." }
                require(command.commentsEnabled) { "댓글이 막힌 Doodle입니다." }
                command.parent?.let { parent -> validateParent(parent, command.doodleGuid) }
                validateMessage(command.message)

                newComment(command, createMentions(command.mentions))
            }

        fun reconstitute(command: ReconstituteCommand): Result<Comment> =
            runCatching {
                require(command.status != Status.DELETED || command.deletedBy != null) { "삭제한 주체가 필요합니다." }
                require(
                    command.mentions.size <= CommentPolicy.MAX_MENTIONS,
                ) { "멘션은 최대 ${CommentPolicy.MAX_MENTIONS}명입니다." }

                with(command) {
                    Comment(
                        guid,
                        doodleGuid,
                        parentGuid,
                        writerGuid,
                        message,
                        mentions,
                        status,
                        deletedBy,
                        edited,
                        createdAt,
                        updatedAt,
                        version,
                        events = emptyList(),
                    )
                }
            }

        private fun newComment(
            command: CreateCommand,
            mentions: List<Mention>,
        ): Comment {
            val guid = command.guid
            val created =
                CommentEvent.CommentCreated(
                    commentGuid = guid,
                    doodleGuid = command.doodleGuid,
                    parentGuid = command.parent?.guid,
                    writerGuid = command.writerGuid,
                    parentWriterGuid = command.parent?.writerGuid,
                    doodleWriterGuid = command.doodleWriterGuid,
                    occurredAt = command.now,
                )

            return Comment(
                guid = guid,
                doodleGuid = command.doodleGuid,
                parentGuid = command.parent?.guid,
                writerGuid = command.writerGuid,
                message = command.message,
                mentions = mentions,
                status = Status.ACTIVE,
                deletedBy = null,
                edited = false,
                createdAt = command.now,
                updatedAt = command.now,
                version = 0,
                events =
                    listOf(created) +
                        mentionedEvents(guid, command.doodleGuid, command.writerGuid, mentions, command.now),
            )
        }

        private fun validateParent(
            parent: ParentRef,
            doodleGuid: String,
        ) {
            require(parent.isTopLevel) { "답글에는 답글을 달 수 없습니다." }
            require(parent.doodleGuid == doodleGuid) { "다른 Doodle의 댓글에는 답글을 달 수 없습니다." }
        }

        private fun validateMessage(message: String) {
            require(message.isNotBlank()) { "댓글 내용은 공백일 수 없습니다." }
            require(message.length <= CommentPolicy.MAX_MESSAGE_LENGTH) {
                "댓글은 ${CommentPolicy.MAX_MESSAGE_LENGTH}자를 초과할 수 없습니다."
            }
        }

        private fun createMentions(commands: List<Mention.CreateCommand>): List<Mention> {
            val mentions =
                commands
                    .map { mention -> Mention.create(mention).getOrThrow() }
                    .distinctBy { mention -> mention.memberGuid }
            require(mentions.size <= CommentPolicy.MAX_MENTIONS) { "멘션은 최대 ${CommentPolicy.MAX_MENTIONS}명입니다." }

            return mentions
        }

        private fun mentionedEvents(
            commentGuid: String,
            doodleGuid: String,
            writerGuid: String,
            mentions: List<Mention>,
            now: Instant,
        ): List<CommentEvent> =
            mentions
                .filterNot { mention -> mention.memberGuid == writerGuid }
                .map { mention -> CommentEvent.Mentioned(commentGuid, doodleGuid, writerGuid, mention.memberGuid, now) }
    }
}
