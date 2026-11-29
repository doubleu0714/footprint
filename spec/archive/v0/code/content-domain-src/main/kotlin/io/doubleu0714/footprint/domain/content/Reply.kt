package io.doubleu0714.footprint.domain.content

import java.time.ZonedDateTime
import java.util.UUID
import kotlin.ConsistentCopyVisibility

/**
 * Reply Entity
 * 댓글에 달린 답글을 나타내는 엔터티
 */
@ConsistentCopyVisibility
data class Reply private constructor(
    val guid: String,
    val commentGuid: String,
    val message: String,
    val timezone: String,
    val wroteAt: ZonedDateTime,
) {
    data class CreateCommand(
        val commentGuid: String,
        val message: String,
        val timezone: String,
        val wroteAt: ZonedDateTime,
    )

    data class UpdateMessageCommand(
        val newMessage: String,
    )

    fun updateMessage(command: UpdateMessageCommand): Result<Reply> =
        runCatching {
            require(command.newMessage.isNotBlank()) { "답글 내용은 공백일 수 없습니다." }

            copy(message = command.newMessage)
        }

    companion object {
        fun create(command: CreateCommand): Result<Reply> =
            runCatching {
                require(command.commentGuid.isNotBlank()) { "댓글 고유 아이디는 공백일 수 없습니다." }
                require(command.message.isNotBlank()) { "답글 내용은 공백일 수 없습니다." }
                require(command.timezone.isNotBlank()) { "타임존은 공백일 수 없습니다." }

                Reply(
                    guid = UUID.randomUUID().toString(),
                    commentGuid = command.commentGuid,
                    message = command.message,
                    timezone = command.timezone,
                    wroteAt = command.wroteAt,
                )
            }
    }
}
