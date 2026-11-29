package io.doubleu0714.footprint.domain.doodle

import kotlin.ConsistentCopyVisibility

/**
 * GeoPoint Value Object
 * 위도, 경도와 선택적인 수평 정확도(m)
 */
@ConsistentCopyVisibility
data class GeoPoint private constructor(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Double?,
) {
    data class CreateCommand(
        val latitude: Double,
        val longitude: Double,
        val accuracyMeters: Double? = null,
    )

    companion object {
        fun create(command: CreateCommand): Result<GeoPoint> =
            runCatching {
                require(command.latitude in -90.0..90.0) { "위도는 -90도에서 90도 사이여야 합니다." }
                require(command.longitude in -180.0..180.0) { "경도는 -180도에서 180도 사이여야 합니다." }
                require(command.accuracyMeters == null || command.accuracyMeters >= 0.0) {
                    "위치 정확도는 0 이상이어야 합니다."
                }

                GeoPoint(
                    latitude = command.latitude,
                    longitude = command.longitude,
                    accuracyMeters = command.accuracyMeters,
                )
            }
    }
}
