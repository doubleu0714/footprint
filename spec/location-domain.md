# 도메인 스펙: Location

> 관련 요구사항: FR-LOC-*, FR-VIEW-03~04, FR-REACT-02, FR-MAP-*, FR-PLACE-*, NFR-PRIV-*

위치에 관한 판단(신뢰도, 거리, 퍼징), 장소, 방문 기록, 히트맵을 맡는다. 다른 컨텍스트는 이 컨텍스트의 **판정 결과**만 받고, 판정 로직을 따로 구현하지 않는다.

## 1. 모듈

| 항목 | 값 |
|------|-----|
| Gradle 모듈 | `domain:location-domain` (신규) |
| 패키지 | `io.doubleu0714.footprint.domain.location` |

## 2. 위치 신뢰도 판정 (도메인 서비스 `LocationTrustEvaluator`)

### 2.1 입력: `LocationReport` (VO)

| Property | Type | 제약 | Description |
|----------|------|------|-------------|
| point | GeoPoint | 필수 | 기기가 보고한 위치 |
| accuracyMeters | Double | > 0 | 수평 정확도 |
| measuredAt | Instant | 서버 시각 기준 ±2분 안 | 측정 시각 |
| isMock | Boolean? | — | Android `isMock`(구 `isFromMockProvider`) |
| platform | Enum | IOS, ANDROID, WEB | — |
| attestation | String? | — | 기기 무결성 토큰(Phase 3) |

### 2.2 판정 규칙

| 순서 | 조건 | 결과 | 사유 코드 |
|:----:|------|------|-----------|
| 1 | `isMock == true` | REJECTED | MOCK_PROVIDER |
| 2 | `accuracyMeters > POL-GEO-03` | REJECTED | LOW_ACCURACY |
| 3 | `measuredAt`이 서버 시각과 2분 넘게 차이남 | REJECTED | STALE |
| 4 | 직전 보고(`POL-RET-03` 이내)와 비교한 이동 속도 > `POL-TRUST-01` | SUSPICIOUS | IMPOSSIBLE_TRAVEL |
| 5 | 최근 1시간 동안 SUSPICIOUS가 3회 이상 | REJECTED | REPEATED_SUSPICIOUS |
| 6 | 그 밖 | TRUSTED | — |

### 2.2.1 웹 위치의 취급

- 웹(`platform = WEB`)에는 `isMock`이 없다. 판정 규칙 1은 건너뛰고 2~6만 적용한다.
- 브라우저 위치는 개발자 도구나 확장 프로그램으로 쉽게 바꿀 수 있다. 그래서 웹 위치는 **열람 판정에만** 쓰고, 콘텐츠를 만들거나 현장 인증을 남기는 행위(작성, 다녀감)에는 쓰지 않는다(FR-PLAT-02, INV-D08). 웹 열람으로 생긴 방문(Visit)은 기록하지만 `source = WEB`으로 표시하고, 다녀감 수와 랭킹에는 넣지 않는다.
- PC 웹은 위치를 보내지 않는다. IP나 Wi-Fi로 추정한 위치가 오더라도 대부분 정확도 한계(`POL-GEO-03`)를 넘어 규칙 2에서 걸러진다.

> 한계: 클라이언트 신호(`isMock` 등)는 루팅되거나 탈옥된 기기에서 조작할 수 있다. 이 규칙은 **흔한 위조 앱을 막는 수준**일 뿐 확실한 방어가 아니다. 확실히 막으려면 Phase 3의 기기 무결성 증명이 필요하다. 그래서 현장성에 의존하는 보상 기능(예: 다녀감 배지로 받는 혜택)은 이 한계를 전제로 설계해야 한다.

### 2.3 위치 이력 `RecentLocation`

- 회원(비회원은 기기 ID)마다 가장 최근 보고 1건만 보관하고, TTL은 `POL-RET-03`이다. 판정 4번에만 쓴다.
- 저장소: Redis 같은 TTL 저장소(비규범).

## 3. 근접 판정 (도메인 서비스 `ProximityEvaluator`)

```
evaluate(report: LocationReport, target: GeoPoint, trust: LocationTrust): Proximity
  distanceMeters = haversine(report.point, target)
  effective      = max(0, distanceMeters - min(report.accuracyMeters, 30))   # 정확도 보정. 상한 30m
  return Proximity(trust, effective, withinViewRadius = effective <= POL-GEO-02,
                   roundedRemaining = roundUp(max(0, effective - POL-GEO-02), 50m))
```

- 정확도를 보정해 주는 이유: 도심 GPS 오차 때문에 실제로 그 자리에 있는데도 열리지 않는 일을 줄인다. 상한(30m)을 두는 이유는 정확도를 일부러 나쁘게 보고해서 반경을 넓히는 것을 막기 위해서다.
- 응답에 쓰는 남은 거리는 **50m 단위로 올림**한다. 정확한 거리를 주면 여러 지점에서 요청해 퍼징된 Doodle의 실제 위치를 삼변측량으로 알아낼 수 있다.
- 목록의 거리는 표시 위치 기준으로 계산하고 50m 단위로 반올림한다.

## 4. 위치 퍼징 (도메인 서비스 `LocationFuzzer`)

- 격자 크기 `POL-GEO-04`의 고정 격자에 작성 위치를 맞추고(snap), 그 칸의 중심을 표시 위치로 쓴다.
- **무작위 오프셋을 쓰지 않는다.** 무작위로 흩으면, 퍼징을 껐다 켜거나 다시 계산할 때마다 다른 값이 나오고 그 평균이 실제 위치로 수렴한다. 고정 격자는 몇 번을 계산해도 같은 값이 나온다.
- 같은 칸에 퍼징된 Doodle이 여러 개 있으면 지도에서는 클러스터 하나로 보인다.

## 5. Place (Aggregate)

| Property | Type | 제약 | Description |
|----------|------|------|-------------|
| guid | String | UUID | 내부 식별자 |
| provider | Enum | KAKAO, GOOGLE | 장소 정보 제공자 [OI-15] |
| externalId | String | `(provider, externalId)` 유일 | 제공자의 장소 ID |
| name | String | ≤ 100 | 이름 |
| category | String? | ≤ 50 | 분류 |
| point | GeoPoint | — | 대표 좌표 |
| address | String? | ≤ 200 | 주소(v0 API의 `address`는 여기로 옮겼다) |
| refreshedAt | Instant | — | 제공자 정보를 마지막으로 동기화한 시각 |

- 처음 태깅할 때 외부 API에서 받아 저장한다(지연 생성). 외부 API 약관의 캐시 허용 기간을 지켜야 한다 [OI-15].
- 태깅 규칙: `distance(doodle.location, place.point) <= POL-GEO-06`
- 집계(Doodle 수 등)는 읽기 모델이 맡는다.

## 6. Visit (Aggregate)

| Property | Type | 제약 | Description |
|----------|------|------|-------------|
| guid | String | UUID | — |
| memberGuid | String | UUID | 방문한 회원 |
| doodleGuid | String | UUID. `(member, doodle)` 유일 | 방문한 Doodle |
| firstVisitedAt | Instant | — | 처음 방문한 시각 |
| lastVisitedAt | Instant | — | 마지막으로 방문한 시각 |
| visitCount | Int | ≥ 1 | 현장 열람 횟수(같은 날 여러 번 열어도 1로 센다) |
| source | Enum | APP, WEB | 처음 방문한 플랫폼. 앱으로 다시 방문하면 APP으로 올린다 |

- 생성 조건: `DoodleAccessPolicy`가 `ALLOW(onSite)`를 돌려줬고, 회원이며, 작성자 본인이 아니어야 한다.
- 방문 기록이 있으면 원격 재열람이 허용된다(OI-07). 회원이 방문 기록을 지우면 원격 재열람 권한도 사라진다.
- 발자국 지도(FR-MAP-01)는 `내가 작성한 Doodle ∪ 내 Visit`을 합친 읽기 모델이다. 방문한 Doodle은 **표시 위치**로 그린다. 방문했다고 해서 퍼징된 실제 위치를 알게 해서는 안 된다.
- 이벤트: `DoodleVisited`(작성자에게 "누군가 다녀감" 알림을 보낼지는 OI-09), `VisitErased`

## 7. Heatmap (읽기 모델)

| 항목 | 규칙 |
|------|------|
| 대상 | `status = ACTIVE`, `visibility = PUBLIC`인 Doodle의 **표시 위치** |
| 격자 | 줌 레벨별 geohash 정밀도(예: 줌 ≤ 10 → 4자리, ≤ 13 → 5자리, 그 이상 → 6자리) |
| 표시 조건 | 칸당 `POL-GEO-05`개 이상 |
| 갱신 | DoodleCreated / Deleted / Hidden / VisibilityChanged / DisplayLocationChanged 이벤트로 카운터를 증감하고, 하루에 한 번 전체를 다시 계산해 어긋난 값을 바로잡는다 |
| 개인화 | 하지 않는다(차단 필터를 적용하지 않는다). 집계값만 주므로 차단한 상대의 정보가 드러나지 않는다 |

## 8. 이 컨텍스트가 제공하는 Port

```kotlin
interface LocationTrustService { suspend fun evaluate(subjectKey: String, report: LocationReport): TrustResult }
interface ProximityService    { fun evaluate(report: LocationReport, target: GeoPoint, trust: LocationTrust): Proximity }
interface LocationFuzzer      { fun fuzz(point: GeoPoint): GeoPoint }
interface VisitRepository     { suspend fun record(memberGuid: String, doodleGuid: String, now: Instant); suspend fun exists(memberGuid: String, doodleGuid: String): Boolean; suspend fun erase(memberGuid: String, doodleGuid: String?) }
```
