# 용어집 (Ubiquitous Language)

코드, API, DB, 문서는 아래 **표준 명칭**을 사용한다. "사용 금지" 열의 명칭은 신규 코드/문서에서 쓰지 않는다.

| 표준 명칭 (KO) | 코드/API 명칭 | 사용 금지 | 정의 |
|---------------|--------------|-----------|------|
| 두들 | `Doodle` / `/doodles` | Content, Post, 글 | 회원이 특정 위치에서, 촬영한 사진·영상 위에 텍스트를 직접 써서 남기는 낙서. 그 장소 근처에 있어야 열람할 수 있다 |
| 페이지 | `DoodlePage` | 슬라이드 | Doodle을 이루는 한 장. 배경 미디어 1개와 텍스트 레이어 0개 이상으로 구성된다. Doodle 하나는 1~N개의 페이지를 가진다 |
| 배경 미디어 | `Media` | 첨부파일 | 페이지의 바탕이 되는 사진(IMAGE) 또는 영상(VIDEO) |
| 텍스트 레이어 | `TextLayer` | 캡션, 스티커 | 배경 미디어 위에 놓인 텍스트 한 덩어리. 위치, 회전, 크기, 색, 폰트를 가진다 |
| 작성 위치 | `location` (`GeoPoint`) | 좌표 | Doodle을 작성할 때 기기가 보고한 실제 위도·경도. **작성 후에는 바꿀 수 없다** |
| 표시 위치 | `displayLocation` | — | 다른 사용자에게 보여 주는 위치. 퍼징을 켜면 작성 위치와 다르다 |
| 퍼징 | `fuzzing` | 블러 | 표시 위치를 격자 단위로 뭉개서 정확한 작성 위치가 노출되지 않게 하는 것 |
| 열람 반경 | `viewRadius` | — | Doodle 상세(본문)를 열 수 있는, 작성 위치로부터의 최대 거리 |
| 탐색 반경 | `discoveryRadius` | — | 근처 Doodle 목록에 포함되는, 현재 위치로부터의 최대 거리 |
| 공개 범위 | `Visibility` | 공개여부 | `PUBLIC`, `FOLLOWERS`, `RECIPIENTS`, `PRIVATE` |
| 지정 수신자 | `recipients` | — | 공개 범위가 `RECIPIENTS`인 Doodle을 열람할 수 있는 회원들 |
| 댓글 | `Comment` (parentGuid = null) | — | Doodle에 남기는 텍스트 응답 |
| 답글 | `Comment` (parentGuid ≠ null) | Reply | 댓글에 대한 응답. 깊이는 1단계까지만 허용한다 |
| 멘션 | `Mention` | 태그 | 텍스트 안에 `@핸들` 형식으로 회원을 지칭하는 것 |
| 핸들 | `handle` | 아이디, userId | 멘션과 프로필 URL에 쓰는 회원의 공개 식별자. 바꿀 수 있다 |
| 회원 GUID | `memberGuid` | userId | 회원의 내부 불변 식별자(UUID). 외부에 노출해도 되지만 사람이 읽는 용도로 쓰지 않는다 |
| 반응 | `Reaction` | — | Doodle에 남기는 `LIKE`(좋아요) 또는 `VISITED`(다녀감) |
| 다녀감 | `VISITED` | 체크인 | 열람 반경 안에서만 남길 수 있는 "나도 여기 왔다" 반응 |
| 방문 | `Visit` | 열람기록 | 회원이 열람 반경 안에서 Doodle 상세를 연 기록. 본인만 볼 수 있다 |
| 발자국 지도 | `Footprints` | — | 내가 작성한 Doodle과 방문한 Doodle을 모아 보여 주는 개인 지도 |
| 히트맵 | `Heatmap` | — | 공개 Doodle의 밀도를 격자 단위로 집계한 지도. 개별 Doodle은 드러내지 않는다 |
| 장소 | `Place` | POI, 매장 | 외부 지도 제공자의 장소(카페, 랜드마크 등). Doodle에 선택적으로 태깅한다 |
| 팔로우 | `Follow` | 구독, 친구 | 한 회원이 다른 회원의 활동을 받아 보겠다는 단방향 관계 |
| 차단 | `Block` | — | 상호 비노출 및 상호작용 금지. 상대에게 알리지 않는다 |
| 뮤트 | `Mute` | 숨김 | 내 화면에서만 상대의 콘텐츠를 숨기는 것. 상대의 상호작용은 막지 않는다 |
| 신고 | `Report` | — | 부적절한 콘텐츠나 회원을 관리자에게 알리는 것 |
| 제재 | `ModerationAction` | — | 관리자가 내린 조치(숨김, 삭제, 계정 잠금 등) |
| 위치 신뢰도 | `LocationTrust` | — | 보고된 위치가 위조되지 않았을 가능성을 평가한 결과. `TRUSTED`, `SUSPICIOUS`, `REJECTED` |
| 플랫폼 | `Platform` / `X-Platform`: `IOS`, `ANDROID`, `WEB` | 채널 | 요청을 보낸 클라이언트 종류. 앱 전용 기능(작성, 다녀감)을 판정할 때 쓴다 |
| 앱 | — | 네이티브 | iOS 앱과 Android 앱 |
| 공유 링크 | `https://<domain>/d/{guid}` | 퍼머링크 | 웹 공유 페이지이자 앱 딥링크(Universal/App Link)인 URL |
| 링크 관계 | `rel` (`fp:*`) | 액션명 | HATEOAS 응답에서 링크의 의미. 링크가 있으면 그 행위를 지금 할 수 있다 |
| 진입점 | `GET /api/v1` | — | 클라이언트가 직접 아는 유일한 API URL |
| 행위 가능 여부 | `Capability` (`DoodleCapabilityPolicy`) | 권한, 퍼미션 | 열람이 허용된 Doodle에서 지금 할 수 있는 행위. API 링크 관계와 1:1로 대응한다(api-spec §0.4.4) |

## 식별자 규칙

- 모든 애그리거트의 식별자는 `guid`(UUID v7 권장, 문자열 36자)다. 시간순 정렬이 되는 v7은 인덱스 지역성에 유리하다. 지금은 v4를 쓴다(D-12).
- `guid`는 애플리케이션 계층의 `GuidGenerator`가 만들어 `CreateCommand`로 넘긴다. 도메인 계층은 ID를 만들지 않는다.
- API의 경로와 필드에서도 같은 값을 쓴다. `post_123` 같은 접두사형 ID는 쓰지 않는다.

## 시간 규칙

- 시각은 `Instant`(UTC)로 저장하고, 작성 위치의 IANA 타임존(`Asia/Seoul` 등)은 `zoneId`로 따로 저장한다. "그 장소의 현지 시각"은 `Instant + zoneId`로 계산한다.
- `createdAt` 같은 사건 시각은 **서버가 정한다**. 클라이언트가 보낸 시각은 참고값(`clientCapturedAt`)으로만 저장한다.
