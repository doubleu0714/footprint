package io.doubleu0714.footprint.domain.content

import java.time.ZonedDateTime
import java.util.UUID
import kotlin.ConsistentCopyVisibility

/**
 * Content Aggregate Root
 * 사용자가 특정 장소에서 올리는 글을 나타내는 애그리거트 루트
 */
@ConsistentCopyVisibility
data class Content private constructor(
    val guid: String,
    val writerGuid: String,
    val message: String,
    val medias: List<Media>,
    val latitude: Double,
    val longitude: Double,
    val timezone: String,
    val wroteAt: ZonedDateTime,
    val comments: List<Comment>,
    val visibility: Visibility,
) {
    enum class Visibility {
        PUBLIC,
        PRIVATE,
    }

    data class CreateCommand(
        val writerGuid: String,
        val message: String,
        val medias: List<Media.CreateCommand>,
        val latitude: Double,
        val longitude: Double,
        val timezone: String,
        val wroteAt: ZonedDateTime,
        val visibility: Visibility = Visibility.PUBLIC,
    )

    data class UpdateMessageCommand(
        val newMessage: String,
    )

    data class UpdateVisibilityCommand(
        val visibility: Visibility,
    )

    data class AddMediaCommand(
        val media: Media.CreateCommand,
    )

    data class AddCommentCommand(
        val message: String,
        val timezone: String,
        val wroteAt: ZonedDateTime,
    )

    fun updateMessage(command: UpdateMessageCommand): Result<Content> =
        runCatching {
            require(command.newMessage.isNotBlank()) { "콘텐츠 내용은 공백일 수 없습니다." }

            copy(message = command.newMessage)
        }

    fun updateVisibility(command: UpdateVisibilityCommand): Result<Content> =
        runCatching {
            copy(visibility = command.visibility)
        }

    fun addMedia(command: AddMediaCommand): Result<Content> =
        runCatching {
            val newMedia = Media.create(command.media).getOrThrow()

            copy(medias = medias + newMedia)
        }

    fun removeMedia(mediaLink: String): Result<Content> =
        runCatching {
            require(mediaLink.isNotBlank()) { "미디어 링크는 공백일 수 없습니다." }

            val updatedMedias = medias.filterNot { it.link == mediaLink }
            copy(medias = updatedMedias)
        }

    fun addComment(command: AddCommentCommand): Result<Content> =
        runCatching {
            val newComment =
                Comment
                    .create(
                        Comment.CreateCommand(
                            contentGuid = guid,
                            message = command.message,
                            timezone = command.timezone,
                            wroteAt = command.wroteAt,
                        ),
                    ).getOrThrow()

            copy(comments = comments + newComment)
        }

    fun removeComment(commentGuid: String): Result<Content> =
        runCatching {
            require(commentGuid.isNotBlank()) { "댓글 고유 아이디는 공백일 수 없습니다." }

            val updatedComments = comments.filterNot { it.guid == commentGuid }
            copy(comments = updatedComments)
        }

    fun updateComment(
        commentGuid: String,
        command: Comment.UpdateMessageCommand,
    ): Result<Content> =
        runCatching {
            require(commentGuid.isNotBlank()) { "댓글 고유 아이디는 공백일 수 없습니다." }

            val updatedComments =
                comments.map { comment ->
                    if (comment.guid == commentGuid) {
                        comment.updateMessage(command).getOrThrow()
                    } else {
                        comment
                    }
                }

            copy(comments = updatedComments)
        }

    fun addReplyToComment(
        commentGuid: String,
        command: Comment.AddReplyCommand,
    ): Result<Content> =
        runCatching {
            require(commentGuid.isNotBlank()) { "댓글 고유 아이디는 공백일 수 없습니다." }

            val updatedComments =
                comments.map { comment ->
                    if (comment.guid == commentGuid) {
                        comment.addReply(command).getOrThrow()
                    } else {
                        comment
                    }
                }

            copy(comments = updatedComments)
        }

    fun removeReplyFromComment(
        commentGuid: String,
        replyGuid: String,
    ): Result<Content> =
        runCatching {
            require(commentGuid.isNotBlank()) { "댓글 고유 아이디는 공백일 수 없습니다." }
            require(replyGuid.isNotBlank()) { "답글 고유 아이디는 공백일 수 없습니다." }

            val updatedComments =
                comments.map { comment ->
                    if (comment.guid == commentGuid) {
                        comment.removeReply(replyGuid).getOrThrow()
                    } else {
                        comment
                    }
                }

            copy(comments = updatedComments)
        }

    fun updateReplyInComment(
        commentGuid: String,
        replyGuid: String,
        command: Reply.UpdateMessageCommand,
    ): Result<Content> =
        runCatching {
            require(commentGuid.isNotBlank()) { "댓글 고유 아이디는 공백일 수 없습니다." }
            require(replyGuid.isNotBlank()) { "답글 고유 아이디는 공백일 수 없습니다." }

            val updatedComments =
                comments.map { comment ->
                    if (comment.guid == commentGuid) {
                        comment.updateReply(replyGuid, command).getOrThrow()
                    } else {
                        comment
                    }
                }

            copy(comments = updatedComments)
        }

    companion object {
        fun create(command: CreateCommand): Result<Content> =
            runCatching {
                require(command.writerGuid.isNotBlank()) { "작성자 고유 아이디는 공백일 수 없습니다." }
                require(command.message.isNotBlank()) { "콘텐츠 내용은 공백일 수 없습니다." }
                require(command.message.length <= 1000) { "콘텐츠 내용은 1000자를 초과할 수 없습니다." }
                require(command.latitude in -90.0..90.0) { "위도는 -90도에서 90도 사이여야 합니다." }
                require(command.longitude in -180.0..180.0) { "경도는 -180도에서 180도 사이여야 합니다." }
                require(command.timezone.isNotBlank()) { "타임존은 공백일 수 없습니다." }
                require(command.timezone.length <= 30) { "타임존은 30자를 초과할 수 없습니다." }
                require(command.medias.size <= 5) { "미디어는 최대 5개까지 첨부할 수 있습니다." }

                val medias =
                    command.medias.map { mediaCommand ->
                        Media.create(mediaCommand).getOrThrow()
                    }

                Content(
                    guid = UUID.randomUUID().toString(),
                    writerGuid = command.writerGuid,
                    message = command.message,
                    medias = medias,
                    latitude = command.latitude,
                    longitude = command.longitude,
                    timezone = command.timezone,
                    wroteAt = command.wroteAt,
                    comments = emptyList(),
                    visibility = command.visibility,
                )
            }
    }
}
