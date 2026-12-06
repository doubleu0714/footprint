package io.doubleu0714.footprint.domain.doodle

/**
 * 요청을 보낸 클라이언트 플랫폼 (spec/glossary.md, prd.md §4.3)
 * 작성과 다녀감은 앱에서만 허용한다(INV-D08).
 */
enum class Platform(
    val isApp: Boolean,
) {
    IOS(isApp = true),
    ANDROID(isApp = true),
    WEB(isApp = false),
}
