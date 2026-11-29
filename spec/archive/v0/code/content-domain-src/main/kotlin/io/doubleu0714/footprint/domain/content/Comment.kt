package io.doubleu0714.footprint.domain.content

import java.time.ZonedDateTime
import java.util.UUID
import kotlin.ConsistentCopyVisibility

/**
 * Comment Entity
 * 콘텐츠에 달린 댓글을 나타내는 엔터티
 */
@ConsistentCopyVisibility
data class Comment private constructor(
    val guid: String,
    val contentGuid: String,
    val message: String,
    val replies: List<Reply>,
    val timezone: String,
    val wroteAt: ZonedDateTime,
) {
    data class CreateCommand(
        val contentGuid: String,
        val message: String,
        val timezone: String,
        val wroteAt: ZonedDateTime,
    )

    data class UpdateMessageCommand(
        val newMessage: String,
    )

    data class AddReplyCommand(
        val message: String,
        val timezone: String,
        val wroteAt: ZonedDateTime,
    )

    fun updateMessage(command: UpdateMessageCommand): Result<Comment> =
        runCatching {
            require(command.newMessage.isNotBlank()) { "댓글 내용은 공백일 수 없습니다." }

            copy(message = command.newMessage)
        }

    fun addReply(command: AddReplyCommand): Result<Comment> =
        runCatching {
            val newReply =
                Reply
                    .create(
                        Reply.CreateCommand(
                            commentGuid = guid,
                            message = command.message,
                            timezone = command.timezone,
                            wroteAt = command.wroteAt,
                        ),
                    ).getOrThrow()

            copy(replies = replies + newReply)
        }

    fun removeReply(replyGuid: String): Result<Comment> =
        runCatching {
            require(replyGuid.isNotBlank()) { "답글 고유 아이디는 공백일 수 없습니다." }

            val updatedReplies = replies.filterNot { it.guid == replyGuid }
            copy(replies = updatedReplies)
        }

    fun updateReply(
        replyGuid: String,
        command: Reply.UpdateMessageCommand,
    ): Result<Comment> =
        runCatching {
            require(replyGuid.isNotBlank()) { "답글 고유 아이디는 공백일 수 없습니다." }

            val updatedReplies =
                replies.map { reply ->
                    if (reply.guid == replyGuid) {
                        reply.updateMessage(command).getOrThrow()
                    } else {
                        reply
                    }
                }

            copy(replies = updatedReplies)
        }

    companion object {
        fun create(command: CreateCommand): Result<Comment> =
            runCatching {
                require(command.contentGuid.isNotBlank()) { "콘텐츠 고유 아이디는 공백일 수 없습니다." }
                require(command.message.isNotBlank()) { "댓글 내용은 공백일 수 없습니다." }
                require(command.timezone.isNotBlank()) { "타임존은 공백일 수 없습니다." }

                Comment(
                    guid = UUID.randomUUID().toString(),
                    contentGuid = command.contentGuid,
                    message = command.message,
                    replies = emptyList(),
                    timezone = command.timezone,
                    wroteAt = command.wroteAt,
                )
            }
    }
}
