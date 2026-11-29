package io.doubleu0714.footprint.domain.doodle

import kotlin.ConsistentCopyVisibility

/**
 * DoodlePage Entity (Doodle 애그리거트 내부)
 * 배경 미디어 1개와 그 위의 텍스트 레이어들. 배경은 생성 후 바뀌지 않는다.
 */
@ConsistentCopyVisibility
data class DoodlePage private constructor(
    val index: Int,
    val background: Media,
    val textLayers: List<TextLayer>,
) {
    data class CreateCommand(
        val background: Media.CreateCommand,
        val textLayers: List<TextLayer.CreateCommand>,
    )

    data class ReconstituteCommand(
        val index: Int,
        val background: Media,
        val textLayers: List<TextLayer>,
    )

    val textLength: Int
        get() = textLayers.sumOf { layer -> layer.text.length }

    internal fun replaceTextLayers(layers: List<TextLayer.CreateCommand>): Result<DoodlePage> =
        runCatching {
            copy(textLayers = createLayers(layers))
        }

    companion object {
        internal fun create(
            index: Int,
            command: CreateCommand,
        ): Result<DoodlePage> =
            runCatching {
                require(index in 0 until DoodlePolicy.MAX_PAGES) { "페이지 순서가 허용 범위를 벗어났습니다." }

                DoodlePage(
                    index = index,
                    background = Media.create(command.background).getOrThrow(),
                    textLayers = createLayers(command.textLayers),
                )
            }

        /** 저장소에서 읽은 값으로 복원한다. */
        fun reconstitute(command: ReconstituteCommand): Result<DoodlePage> =
            runCatching {
                require(command.index in 0 until DoodlePolicy.MAX_PAGES) { "페이지 순서가 허용 범위를 벗어났습니다." }
                requireLayerCount(command.textLayers.size)

                DoodlePage(index = command.index, background = command.background, textLayers = command.textLayers)
            }

        private fun createLayers(layers: List<TextLayer.CreateCommand>): List<TextLayer> {
            requireLayerCount(layers.size)

            return layers.map { layer -> TextLayer.create(layer).getOrThrow() }
        }

        private fun requireLayerCount(count: Int) {
            require(count <= DoodlePolicy.MAX_LAYERS_PER_PAGE) {
                "페이지당 텍스트 레이어는 최대 ${DoodlePolicy.MAX_LAYERS_PER_PAGE}개입니다."
            }
        }
    }
}
