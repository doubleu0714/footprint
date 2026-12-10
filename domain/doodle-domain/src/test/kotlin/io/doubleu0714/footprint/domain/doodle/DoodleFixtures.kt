package io.doubleu0714.footprint.domain.doodle

import java.time.Instant

object DoodleFixtures {
    const val DOODLE = "doodle-1"
    const val WRITER = "writer-guid"
    const val OTHER = "other-guid"
    val NOW: Instant = Instant.parse("2026-11-29T10:30:00Z")
    val LATER: Instant = NOW.plusSeconds(60)

    val SEOUL: GeoPoint = GeoPoint.create(GeoPoint.CreateCommand(37.5665, 126.978, 12.0)).getOrThrow()
    val SEOUL_FUZZED: GeoPoint = GeoPoint.create(GeoPoint.CreateCommand(37.567, 126.979)).getOrThrow()

    fun image(guid: String = "media-1") =
        Media.CreateCommand(
            mediaGuid = guid,
            type = Media.Type.IMAGE,
            mimeType = "image/jpeg",
            width = 1080,
            height = 1920,
            sizeBytes = 2_000_000L,
        )

    fun layer(text: String = "여기 노을 최고") = TextLayer.CreateCommand(text = text, x = 0.5, y = 0.5)

    fun page(vararg layers: TextLayer.CreateCommand = arrayOf(layer())) =
        DoodlePage.CreateCommand(background = image(), textLayers = layers.toList())

    fun mention(memberGuid: String) = Mention.CreateCommand(memberGuid = memberGuid, handleAtWrite = "h-$memberGuid")

    fun createCommand(
        pages: List<DoodlePage.CreateCommand> = listOf(page()),
        visibility: Doodle.Visibility = Doodle.Visibility.PUBLIC,
        recipientGuids: Set<String> = emptySet(),
        fuzzed: Boolean = false,
        fuzzedLocation: GeoPoint? = null,
        mentions: List<Mention.CreateCommand> = emptyList(),
        locationTrust: LocationTrust = LocationTrust.TRUSTED,
        zoneId: String = "Asia/Seoul",
        platform: Platform = Platform.IOS,
        guid: String = DOODLE,
    ) = Doodle.CreateCommand(
        guid = guid,
        writerGuid = WRITER,
        platform = platform,
        pages = pages,
        location = SEOUL,
        locationTrust = locationTrust,
        zoneId = zoneId,
        fuzzed = fuzzed,
        fuzzedLocation = fuzzedLocation,
        visibility = visibility,
        recipientGuids = recipientGuids,
        placeGuid = null,
        mentions = mentions,
        clientCapturedAt = null,
        now = NOW,
    )

    fun doodle(
        visibility: Doodle.Visibility = Doodle.Visibility.PUBLIC,
        recipientGuids: Set<String> = emptySet(),
    ): Doodle =
        Doodle
            .create(createCommand(visibility = visibility, recipientGuids = recipientGuids))
            .getOrThrow()
            .withoutEvents()
}
