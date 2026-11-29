package io.doubleu0714.footprint.domain.doodle

/**
 * 보고된 위치의 신뢰도 (spec/location-domain.md §2)
 * 판정은 location 컨텍스트가 하고, 이 컨텍스트는 결과만 받는다.
 */
enum class LocationTrust {
    TRUSTED,
    SUSPICIOUS,
    REJECTED,
}
