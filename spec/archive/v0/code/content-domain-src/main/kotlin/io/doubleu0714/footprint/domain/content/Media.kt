package io.doubleu0714.footprint.domain.content

import kotlin.ConsistentCopyVisibility

/**
 * Media Value Object
 * 콘텐츠에 포함되는 미디어(이미지, 동영상)를 나타내는 값 객체
 */
@ConsistentCopyVisibility
data class Media private constructor(
    val type: Type,
    val link: String,
    val size: Double,
    val length: Int?,
) {
    enum class Type {
        IMAGE,
        VIDEO,
    }

    data class CreateCommand(
        val type: Type,
        val link: String,
        val size: Double,
        val length: Int? = null,
    )

    companion object {
        fun create(command: CreateCommand): Result<Media> =
            runCatching {
                require(command.link.isNotBlank()) { "미디어 링크는 공백일 수 없습니다." }
                require(command.link.length <= 500) { "미디어 링크는 500자를 초과할 수 없습니다." }
                require(command.size > 0) { "미디어 크기는 0보다 커야 합니다." }

                when (command.type) {
                    Type.VIDEO -> {
                        require(command.length != null) { "동영상 미디어의 재생시간은 필수입니다." }
                        require(command.length > 0) { "동영상 미디어의 재생시간은 0보다 커야 합니다." }
                    }
                    Type.IMAGE -> {
                        require(command.length == null) { "이미지 미디어는 재생시간을 가질 수 없습니다." }
                    }
                }

                Media(
                    type = command.type,
                    link = command.link,
                    size = command.size,
                    length = command.length,
                )
            }
    }
}
