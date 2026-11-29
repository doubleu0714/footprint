package io.doubleu0714.footprint.domain.doodle

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GeoPointTest {
    @Test
    fun `위도 경도 범위 안이면 생성된다`() {
        val point = GeoPoint.create(GeoPoint.CreateCommand(latitude = 37.5665, longitude = 126.978)).getOrThrow()

        assertEquals(37.5665, point.latitude)
        assertNull(point.accuracyMeters)
    }

    @Test
    fun `위도가 범위를 벗어나면 실패한다`() {
        assertTrue(GeoPoint.create(GeoPoint.CreateCommand(latitude = 90.1, longitude = 0.0)).isFailure)
    }

    @Test
    fun `경도가 범위를 벗어나면 실패한다`() {
        assertTrue(GeoPoint.create(GeoPoint.CreateCommand(latitude = 0.0, longitude = -180.1)).isFailure)
    }

    @Test
    fun `정확도가 음수면 실패한다`() {
        val command = GeoPoint.CreateCommand(latitude = 0.0, longitude = 0.0, accuracyMeters = -1.0)

        assertTrue(GeoPoint.create(command).isFailure)
    }
}

class MediaTest {
    private fun image(sizeBytes: Long = 1_000L) =
        Media.CreateCommand(
            mediaGuid = "media-1",
            type = Media.Type.IMAGE,
            mimeType = "image/jpeg",
            width = 1080,
            height = 1920,
            sizeBytes = sizeBytes,
            durationMs = null,
        )

    @Test
    fun `이미지는 재생시간 없이 생성된다`() {
        val media = Media.create(image()).getOrThrow()

        assertEquals(Media.Type.IMAGE, media.type)
        assertNull(media.durationMs)
    }

    @Test
    fun `이미지가 최대 크기를 넘으면 실패한다`() {
        assertTrue(Media.create(image(sizeBytes = DoodlePolicy.MAX_IMAGE_BYTES + 1)).isFailure)
    }

    @Test
    fun `이미지에 재생시간이 있으면 실패한다`() {
        assertTrue(Media.create(image().copy(durationMs = 1_000L)).isFailure)
    }

    @Test
    fun `영상은 재생시간이 필수다`() {
        val video = image().copy(type = Media.Type.VIDEO, mimeType = "video/mp4", durationMs = null)

        assertTrue(Media.create(video).isFailure)
    }

    @Test
    fun `영상이 최대 재생시간을 넘으면 실패한다`() {
        val video =
            image().copy(
                type = Media.Type.VIDEO,
                mimeType = "video/mp4",
                durationMs = DoodlePolicy.MAX_VIDEO_DURATION_MS + 1,
            )

        assertTrue(Media.create(video).isFailure)
    }

    @Test
    fun `지원하지 않는 MIME 타입이면 실패한다`() {
        assertTrue(Media.create(image().copy(mimeType = "image/gif")).isFailure)
    }

    @Test
    fun `이미지에 영상 MIME 타입을 쓰면 실패한다`() {
        assertTrue(Media.create(image().copy(mimeType = "video/mp4")).isFailure)
    }

    @Test
    fun `크기가 0 이하면 실패한다`() {
        assertTrue(Media.create(image(sizeBytes = 0L)).isFailure)
    }
}

class TextLayerTest {
    private val base =
        TextLayer.CreateCommand(
            text = "여기 노을 최고",
            x = 0.5,
            y = 0.5,
        )

    @Test
    fun `기본 스타일로 생성된다`() {
        val layer = TextLayer.create(base).getOrThrow()

        assertEquals(TextLayer.Font.HANDWRITING_1, layer.font)
        assertEquals("#FFFFFF", layer.color)
        assertEquals(1.0, layer.scale)
    }

    @Test
    fun `공백 텍스트는 실패한다`() {
        assertTrue(TextLayer.create(base.copy(text = "   ")).isFailure)
    }

    @Test
    fun `텍스트가 레이어 최대 길이를 넘으면 실패한다`() {
        val text = "가".repeat(DoodlePolicy.MAX_LAYER_TEXT_LENGTH + 1)

        assertTrue(TextLayer.create(base.copy(text = text)).isFailure)
    }

    @Test
    fun `좌표는 0과 1 사이여야 한다`() {
        assertTrue(TextLayer.create(base.copy(x = 1.01)).isFailure)
        assertTrue(TextLayer.create(base.copy(y = -0.01)).isFailure)
    }

    @Test
    fun `회전과 배율 범위를 벗어나면 실패한다`() {
        assertTrue(TextLayer.create(base.copy(rotation = 180.5)).isFailure)
        assertTrue(TextLayer.create(base.copy(scale = 0.4)).isFailure)
    }

    @Test
    fun `색상 형식이 틀리면 실패한다`() {
        assertTrue(TextLayer.create(base.copy(color = "red")).isFailure)
        assertTrue(TextLayer.create(base.copy(color = "#FFFFFF80")).isSuccess)
    }
}

class MentionTest {
    @Test
    fun `회원 guid와 작성 당시 핸들로 생성된다`() {
        val mention = Mention.create(Mention.CreateCommand(memberGuid = "m-1", handleAtWrite = "friend")).getOrThrow()

        assertEquals("m-1", mention.memberGuid)
    }

    @Test
    fun `회원 guid가 공백이면 실패한다`() {
        assertTrue(Mention.create(Mention.CreateCommand(memberGuid = " ", handleAtWrite = "friend")).isFailure)
    }
}
