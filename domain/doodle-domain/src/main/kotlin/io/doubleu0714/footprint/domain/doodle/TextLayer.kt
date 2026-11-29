package io.doubleu0714.footprint.domain.doodle

import kotlin.ConsistentCopyVisibility

/**
 * TextLayer Value Object
 * 배경 미디어 위에 놓이는 텍스트 한 덩어리. 좌표는 배경 기준 0.0..1.0으로 정규화한다.
 */
@ConsistentCopyVisibility
data class TextLayer private constructor(
    val text: String,
    val x: Double,
    val y: Double,
    val rotation: Double,
    val scale: Double,
    val color: String,
    val font: Font,
    val style: Style,
    val zIndex: Int,
) {
    enum class Font { HANDWRITING_1, HANDWRITING_2, MARKER, SPRAY, TYPEWRITER }

    enum class Style { PLAIN, OUTLINE, HIGHLIGHT }

    data class CreateCommand(
        val text: String,
        val x: Double,
        val y: Double,
        val rotation: Double = 0.0,
        val scale: Double = 1.0,
        val color: String = "#FFFFFF",
        val font: Font = Font.HANDWRITING_1,
        val style: Style = Style.PLAIN,
        val zIndex: Int = 0,
    )

    companion object {
        private val COLOR_PATTERN = Regex("^#[0-9A-Fa-f]{6}([0-9A-Fa-f]{2})?$")

        fun create(command: CreateCommand): Result<TextLayer> =
            runCatching {
                require(command.text.isNotBlank()) { "텍스트는 공백일 수 없습니다." }
                require(command.text.length <= DoodlePolicy.MAX_LAYER_TEXT_LENGTH) {
                    "텍스트 레이어는 ${DoodlePolicy.MAX_LAYER_TEXT_LENGTH}자를 초과할 수 없습니다."
                }
                require(command.x in 0.0..1.0 && command.y in 0.0..1.0) { "텍스트 좌표는 0과 1 사이여야 합니다." }
                require(command.rotation in -180.0..180.0) { "회전 각도는 -180도에서 180도 사이여야 합니다." }
                require(command.scale in 0.5..4.0) { "배율은 0.5에서 4.0 사이여야 합니다." }
                require(COLOR_PATTERN.matches(command.color)) { "색상은 #RRGGBB 또는 #RRGGBBAA 형식이어야 합니다." }
                require(command.zIndex in 0..99) { "zIndex는 0에서 99 사이여야 합니다." }

                TextLayer(
                    text = command.text,
                    x = command.x,
                    y = command.y,
                    rotation = command.rotation,
                    scale = command.scale,
                    color = command.color,
                    font = command.font,
                    style = command.style,
                    zIndex = command.zIndex,
                )
            }
    }
}
