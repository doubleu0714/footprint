package io.doubleu0714.footprint.domain.doodle

import kotlin.ConsistentCopyVisibility

/**
 * Media Value Object
 * 페이지의 배경이 되는 사진 또는 영상. 업로드가 끝난 미디어를 mediaGuid로 참조한다.
 */
@ConsistentCopyVisibility
data class Media private constructor(
    val mediaGuid: String,
    val type: Type,
    val mimeType: String,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val durationMs: Long?,
) {
    enum class Type(
        val mimeTypes: Set<String>,
        val maxBytes: Long,
    ) {
        IMAGE(setOf("image/jpeg", "image/heic", "image/webp"), DoodlePolicy.MAX_IMAGE_BYTES),
        VIDEO(setOf("video/mp4"), DoodlePolicy.MAX_VIDEO_BYTES),
    }

    data class CreateCommand(
        val mediaGuid: String,
        val type: Type,
        val mimeType: String,
        val width: Int,
        val height: Int,
        val sizeBytes: Long,
        val durationMs: Long? = null,
    )

    companion object {
        fun create(command: CreateCommand): Result<Media> =
            runCatching {
                require(command.mediaGuid.isNotBlank()) { "미디어 고유 아이디는 공백일 수 없습니다." }
                require(command.mimeType in command.type.mimeTypes) { "지원하지 않는 MIME 타입입니다: ${command.mimeType}" }
                require(command.width > 0 && command.height > 0) { "미디어 크기(픽셀)는 0보다 커야 합니다." }
                require(command.sizeBytes > 0) { "미디어 파일 크기는 0보다 커야 합니다." }
                require(command.sizeBytes <= command.type.maxBytes) { "미디어 파일 크기가 최대 허용치를 초과했습니다." }
                validateDuration(command.type, command.durationMs)

                Media(
                    mediaGuid = command.mediaGuid,
                    type = command.type,
                    mimeType = command.mimeType,
                    width = command.width,
                    height = command.height,
                    sizeBytes = command.sizeBytes,
                    durationMs = command.durationMs,
                )
            }

        private fun validateDuration(
            type: Type,
            durationMs: Long?,
        ) {
            when (type) {
                Type.VIDEO -> {
                    require(durationMs != null) { "영상의 재생시간은 필수입니다." }
                    require(durationMs in 1..DoodlePolicy.MAX_VIDEO_DURATION_MS) { "영상 재생시간이 허용 범위를 벗어났습니다." }
                }

                Type.IMAGE -> {
                    require(durationMs == null) { "이미지는 재생시간을 가질 수 없습니다." }
                }
            }
        }
    }
}
