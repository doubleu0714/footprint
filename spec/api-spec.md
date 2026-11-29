# API 명세서

| 항목 | 내용 |
|------|------|
| 버전 | v1.0 (v0 원본: [archive/v0/api-spec.md](archive/v0/api-spec.md)) |
| 기준 문서 | [prd.md](prd.md), `*-domain.md` |

---

## 0. 공통

### 0.1 Base URL

| 환경 | URL |
|------|-----|
| 로컬 | `http://localhost:8080/api/v1` |
| 운영 | `https://api.<domain>/api/v1` (HTTPS만 허용, NFR-SEC-01) |

### 0.2 인증

- `Authorization: Bearer {accessToken}`
- 🔓 표시는 비회원도 호출할 수 있는 API, 🔒는 회원 전용, 🛡️는 ADMIN 전용이다.
- 잠긴 회원(`LOCKED`)이 쓰기 API를 호출하면 `403 MEMBER_LOCKED`를 받는다(FR-MOD-06).

### 0.3 위치 헤더

현재 위치가 필요한 API(📍 표시)는 아래 헤더를 보낸다. 쿼리 파라미터 대신 헤더를 쓰는 이유는 URL이 액세스 로그, 프록시, CDN에 그대로 남기 때문이다(NFR-PRIV-02).

```
X-Location: lat=37.56650;lng=126.97800;acc=12.5;ts=2026-11-29T10:30:00Z;mock=0
X-Platform: ANDROID
X-Device-Id: 7b1e...   (비회원 레이트 리밋 및 위치 이력 키)
```

| 필드 | 필수 | 설명 |
|------|:----:|------|
| lat, lng | ○ | 위도, 경도 |
| acc | ○ | 수평 정확도(m) |
| ts | ○ | 측정 시각(ISO-8601 UTC) |
| mock | △ | Android 필수. 모의 위치이면 1 |

헤더가 없거나 형식이 틀리면 `400 LOCATION_REQUIRED`, 판정이 REJECTED면 `422 LOCATION_UNTRUSTED`를 반환한다.

### 0.4 응답 형식

성공:
```json
{ "data": { } }
```
목록(커서 페이지네이션):
```json
{ "data": [ ], "page": { "nextCursor": "eyJkIjoxNTAuNSwiZyI6Ii4uLiJ9", "hasNext": true } }
```
실패:
```json
{ "error": { "code": "OUT_OF_VIEW_RADIUS", "message": "Doodle에 더 가까이 가야 열 수 있어요.", "details": { "remainingMeters": 150 } }, "traceId": "a1b2c3" }
```

> v0과의 차이:
> - `success` 필드를 없앴다. HTTP 상태 코드와 내용이 겹친다.
> - `page/size/totalElements` 대신 **커서**를 쓴다. 거리순 위치 검색에서 `COUNT(*)`와 `OFFSET`은 비용이 크고, 새 글이 들어오면 항목이 중복되거나 빠진다.
> - `204 No Content`에는 본문을 넣지 않는다. v0에는 204인데 body가 있는 모순이 있었다.

### 0.5 공통 규칙

- 식별자는 UUID 문자열이다.
- 시각은 ISO-8601 UTC(`2026-11-29T10:30:00Z`)로 주고, 현지 시각 표시용으로 `zoneId`를 함께 준다.
- 부분 수정은 `PATCH`를 쓴다. 보내지 않은 필드는 바꾸지 않고, `null`을 보내면 값을 지운다(지울 수 있는 필드만).
- 수정 API는 `If-Match: {version}` 헤더를 받을 수 있다. 버전이 맞지 않으면 `409 VERSION_CONFLICT`.
- 작성 API는 `Idempotency-Key` 헤더를 지원한다(24시간 동안 같은 키면 같은 응답을 준다). 모바일 네트워크에서 재시도해도 Doodle이 두 번 생기지 않게 하기 위해서다.

### 0.6 에러 코드

| HTTP | code | 설명 |
|------|------|------|
| 400 | INVALID_REQUEST | 유효성 검증 실패(`details.fields`에 필드별 사유) |
| 400 | LOCATION_REQUIRED | 위치 헤더가 없거나 형식 오류 |
| 400 | DOODLE_TEXT_REQUIRED | 텍스트 레이어가 없음(INV-D02) |
| 400 | DOODLE_TEXT_TOO_LONG | 텍스트 합계 초과(INV-D03) |
| 400 | MEDIA_NOT_READY | 업로드가 끝나지 않았거나 다른 회원의 미디어 |
| 400 | UNSUPPORTED_PROVIDER / INVALID_OAUTH_CODE | OAuth 오류 |
| 401 | UNAUTHORIZED / TOKEN_EXPIRED | 인증 필요 / 토큰 만료 |
| 401 | REFRESH_TOKEN_REUSED | 리프레시 토큰 재사용 감지. 모든 세션 무효화(FR-AUTH-05) |
| 403 | FORBIDDEN | 권한 없음 |
| 403 | OUT_OF_VIEW_RADIUS | 열람 반경 밖(`details.remainingMeters`, 50m 단위 올림) |
| 403 | MEMBER_LOCKED | 잠긴 회원(`details.lockedUntil`) |
| 403 | COMMENTS_DISABLED | 댓글이 막힌 Doodle |
| 404 | NOT_FOUND | 없음. **권한이 없어서 존재를 감춰야 할 때도 이 코드를 쓴다**(doodle-domain §6.1) |
| 409 | HANDLE_TAKEN / ALREADY_REPORTED / VERSION_CONFLICT | 충돌 |
| 422 | LOCATION_UNTRUSTED | 위치 신뢰도 REJECTED(`details.reason`) |
| 429 | RATE_LIMITED | 한도 초과. `Retry-After` 헤더와 `details.retryAt` |
| 500 | INTERNAL_SERVER_ERROR | 서버 오류 |

---

## 1. 인증

### 1.1 OAuth 로그인 🔓
```
POST /auth/oauth/{provider}        provider: google | apple | kakao
```
**Request**
```json
{ "authorizationCode": "...", "redirectUri": "footprint://oauth/callback", "codeVerifier": "...", "nonce": "..." }
```
- 모바일은 PKCE(`codeVerifier`)가 필수다. Apple은 `idToken`과 `nonce`로 대신할 수 있다.

**Response 200 — 기존 회원**
```json
{ "data": { "status": "SIGNED_IN", "accessToken": "...", "refreshToken": "...", "expiresIn": 3600,
  "member": { "guid": "0193...", "handle": "doodler", "nickname": "낙서꾼", "profileImageUrl": "https://cdn/..." } } }
```
**Response 200 — 신규 회원**
```json
{ "data": { "status": "SIGNUP_REQUIRED", "signupToken": "...", "expiresIn": 600, "suggestedNickname": "홍길동" } }
```
> v0에는 "로그인/가입"이 한 엔드포인트에 섞여 있어서 약관 동의와 핸들 입력 단계(FR-AUTH-03)를 넣을 자리가 없었다. 그래서 단계를 둘로 나눴다.

### 1.2 회원가입 완료 🔓
```
POST /auth/signup
```
```json
{ "signupToken": "...", "handle": "doodler", "nickname": "낙서꾼", "birthYear": 1995,
  "consents": [ { "type": "TERMS", "version": "2026-11", "agreed": true },
                { "type": "PRIVACY", "version": "2026-11", "agreed": true },
                { "type": "LOCATION", "version": "2026-11", "agreed": true },
                { "type": "PUSH", "version": "2026-11", "agreed": false } ] }
```
- 201: 1.1의 `SIGNED_IN` 응답과 같다.
- 오류: `409 HANDLE_TAKEN`, `400 INVALID_REQUEST`(필수 약관 미동의, 연령 미달)

### 1.3 토큰 재발급 🔓
```
POST /auth/token/refresh      { "refreshToken": "..." }
```
- 200: 새 `accessToken`과 **새 `refreshToken`**. 이전 토큰은 바로 무효가 된다.
- 401 `REFRESH_TOKEN_REUSED`

### 1.4 로그아웃 🔒
```
POST /auth/logout      { "refreshToken": "...", "deviceId": "..." }
```
- 204. 해당 리프레시 토큰과 푸시 토큰을 무효화한다.

### 1.5 핸들 사용 가능 여부 🔓
```
GET /auth/handles/{handle}/availability   → 200 { "data": { "available": false, "reason": "TAKEN" } }
```

---

## 2. 회원

| Method | Path | 권한 | 설명 |
|--------|------|:----:|------|
| GET | `/members/me` | 🔒 | 내 정보(동의 내역, 잠금 상태 포함) |
| PATCH | `/members/me` | 🔒 | `nickname`, `bio`, `profileMediaGuid`, `handle`(`POL-MEMBER-01`) 수정 |
| PUT | `/members/me/consents` | 🔒 | 선택 약관 동의 변경 |
| DELETE | `/members/me` | 🔒 | 탈퇴(204). member-domain §5 |
| GET | `/members/by-handle/{handle}` | 🔓 | 공개 프로필. 차단 관계면 404 |
| GET | `/members/{memberGuid}` | 🔓 | 공개 프로필 |

**공개 프로필 응답**
```json
{ "data": { "guid": "0193...", "handle": "doodler", "nickname": "낙서꾼", "bio": "...", "profileImageUrl": "...",
  "stats": { "doodleCount": 42, "followerCount": 120, "followingCount": 80 },
  "relation": { "following": true, "followedBy": false, "muted": false } } }
```
- `doodleCount`는 PUBLIC 기준이다. `relation`은 로그인한 경우에만 준다.

### 2.1 팔로우·차단·뮤트 🔒 (P2, 차단은 MVP)

| Method | Path | 응답 | 설명 |
|--------|------|------|------|
| PUT | `/members/{guid}/follow` | 204 | 팔로우(멱등) |
| DELETE | `/members/{guid}/follow` | 204 | 언팔로우 |
| DELETE | `/members/me/followers/{guid}` | 204 | 내 팔로워 삭제 |
| GET | `/members/{guid}/followers`, `/following` | 200 목록 | 커서 페이지네이션 |
| PUT / DELETE | `/members/{guid}/block` | 204 | 차단 / 해제 |
| GET | `/members/me/blocks` | 200 목록 | 내 차단 목록 |
| PUT / DELETE | `/members/{guid}/mute` | 204 | 뮤트 / 해제 |
| GET | `/members/me/mutes` | 200 목록 | 내 뮤트 목록 |

- 자기 자신이 대상이면 400, 차단 관계에서 팔로우하면 404.

---

## 3. 미디어

### 3.1 업로드 URL 발급 🔒
```
POST /media/uploads
```
```json
{ "type": "IMAGE", "mimeType": "image/jpeg", "sizeBytes": 2483011, "width": 3024, "height": 4032, "durationMs": null, "purpose": "DOODLE" }
```
**201**
```json
{ "data": { "mediaGuid": "0193...", "uploadUrl": "https://storage/...signed", "method": "PUT",
  "headers": { "Content-Type": "image/jpeg" }, "expiresAt": "2026-11-29T10:45:00Z" } }
```
- `purpose`: `DOODLE`, `PROFILE`
- 크기와 길이 제한: `POL-MEDIA-*`

### 3.2 업로드 완료 🔒
```
POST /media/uploads/{mediaGuid}/complete
```
- 서버는 객체가 실제로 있는지, 크기와 MIME 타입(매직 바이트)이 맞는지 확인하고, **EXIF를 지운**(NFR-SEC-04) 다음 `READY`로 바꾼다. 영상은 트랜스코딩을 비동기로 하며 `PROCESSING`을 거친다.
- 200 `{ "data": { "mediaGuid": "...", "status": "READY" | "PROCESSING" } }`
- 업로드한 뒤 24시간 안에 Doodle에 붙지 않은 미디어는 지운다.

---

## 4. Doodle

### 4.1 근처 Doodle 목록 🔓📍
```
GET /doodles/nearby?radius=1000&sort=DISTANCE&cursor=...&size=30
```
| 파라미터 | 기본값 | 설명 |
|----------|--------|------|
| radius | 1000 | 미터. 최대 `POL-GEO-01`(3000)을 넘으면 잘라서 처리한다 |
| sort | DISTANCE | `DISTANCE` 또는 `LATEST` |
| size | 30 | 1..100 |

- 중심 좌표는 `X-Location`이다. **임의 좌표를 지정하는 파라미터는 없다**(현재 위치 근처만 조회한다는 결정).
- 대상: PUBLIC, 그리고 로그인했다면 내가 볼 수 있는 FOLLOWERS·RECIPIENTS Doodle과 내 Doodle. 차단·뮤트한 회원의 Doodle은 뺀다.

**200**
```json
{ "data": [ {
    "guid": "0193...",
    "displayLocation": { "latitude": 37.5662, "longitude": 126.9781 },
    "fuzzed": true,
    "distanceMeters": 150,
    "openable": false,
    "visited": false,
    "visibility": "PUBLIC",
    "writer": { "guid": "0193...", "handle": "doodler", "profileImageUrl": "..." },
    "preview": { "thumbnailUrl": "https://cdn/.../blur.webp", "pageCount": 2, "hasVideo": false },
    "place": { "guid": "0193...", "name": "광화문 광장" },
    "counts": { "likes": 12, "visited": 5, "comments": 3 },
    "createdAt": "2026-11-29T10:30:00Z", "zoneId": "Asia/Seoul"
  } ],
  "page": { "nextCursor": "...", "hasNext": true } }
```
- `distanceMeters`: 표시 위치까지의 거리, 50m 단위 반올림
- `openable`: 지금 상세를 열 수 있는지(열람 반경 안이거나, 방문했거나, 작성자 본인)
- `preview.thumbnailUrl`: `openable == false`이면 **블러 처리한** 썸네일(FR-VIEW-02)

### 4.2 Doodle 상세 🔓📍
```
GET /doodles/{doodleGuid}
```
- 작성자 본인이나 방문했던 회원은 `X-Location`을 보내지 않아도 된다.
- 회원이 현장에서 열면 Visit이 기록된다.

**200**
```json
{ "data": {
    "guid": "0193...",
    "writer": { "guid": "0193...", "handle": "doodler", "nickname": "낙서꾼", "profileImageUrl": "..." },
    "pages": [ {
      "index": 0,
      "background": { "mediaGuid": "0193...", "type": "IMAGE", "url": "https://cdn/...", "width": 3024, "height": 4032, "durationMs": null },
      "textLayers": [ { "text": "여기 노을 최고 @friend", "x": 0.5, "y": 0.72, "rotation": -8.0, "scale": 1.4,
                        "color": "#FFFFFF", "font": "HANDWRITING_1", "style": "OUTLINE", "zIndex": 1 } ]
    } ],
    "altText": "여기 노을 최고 @friend",
    "mentions": [ { "memberGuid": "0193...", "handle": "friend" } ],
    "displayLocation": { "latitude": 37.5662, "longitude": 126.9781 },
    "location": null,
    "fuzzed": true,
    "visibility": "PUBLIC",
    "place": { "guid": "0193...", "name": "광화문 광장" },
    "commentsEnabled": true,
    "counts": { "likes": 12, "visited": 5, "comments": 3 },
    "myReactions": [ "LIKE" ],
    "access": "ON_SITE",
    "edited": false,
    "createdAt": "2026-11-29T10:30:00Z", "updatedAt": "2026-11-29T10:30:00Z", "zoneId": "Asia/Seoul",
    "version": 3
} }
```
- `location`(실제 작성 위치)은 **작성자 본인에게만** 값이 있고, 다른 사람에게는 항상 `null`이다.
- `access`: `OWNER`, `ON_SITE`, `REVISIT`
- `altText`: 모든 텍스트 레이어를 이은 것(NFR-UX-03)

**오류**: `403 OUT_OF_VIEW_RADIUS`, `403 FORBIDDEN`(FOLLOWERS이고 팔로우하지 않음), `404 NOT_FOUND`(PRIVATE, 남의 RECIPIENTS, 차단, 숨김, 삭제), `422 LOCATION_UNTRUSTED`

### 4.3 Doodle 작성 🔒📍
```
POST /doodles
Idempotency-Key: 5f0c...
```
```json
{
  "pages": [ {
    "backgroundMediaGuid": "0193...",
    "textLayers": [ { "text": "여기 노을 최고 @friend", "x": 0.5, "y": 0.72, "rotation": -8.0, "scale": 1.4,
                      "color": "#FFFFFF", "font": "HANDWRITING_1", "style": "OUTLINE", "zIndex": 1 } ]
  } ],
  "visibility": "RECIPIENTS",
  "recipientGuids": [ "0193..." ],
  "fuzzed": true,
  "placeGuid": "0193...",
  "commentsEnabled": true,
  "capturedAt": "2026-11-29T10:29:40Z"
}
```

**유효성 검증**

| 필드 | 필수 | 제약 |
|------|:----:|------|
| pages | ○ | 1..`POL-DOODLE-01` |
| pages[].backgroundMediaGuid | ○ | 내가 올리고 READY 또는 PROCESSING 상태인 미디어 |
| pages[].textLayers | — | 0..`POL-DOODLE-03`. 전체 Doodle에 1개 이상(INV-D02) |
| textLayers[].text | ○ | 1..`POL-DOODLE-02`. 합계 `POL-DOODLE-04` 이하 |
| textLayers[].x, y | ○ | 0.0..1.0 |
| textLayers[].rotation | — | -180..180, 기본 0 |
| textLayers[].scale | — | 0.5..4.0, 기본 1.0 |
| textLayers[].color | — | `#RRGGBB[AA]`, 기본 `#FFFFFF` |
| textLayers[].font / style | — | enum, 기본 `HANDWRITING_1` / `PLAIN` |
| visibility | — | 기본 `PUBLIC` |
| recipientGuids | 조건부 | `RECIPIENTS`면 1..`POL-DOODLE-05`. 나를 차단한 회원은 조용히 뺀다 |
| fuzzed | — | 기본 false |
| placeGuid | — | 작성 위치에서 `POL-GEO-06` 안 |

- **작성 위치는 요청 본문이 아니라 `X-Location`에서만 가져온다**(FR-DOODLE-01). 본문에 좌표 필드를 두지 않아 클라이언트가 위치를 고를 수 없게 한다.
- 멘션(`@handle`)은 서버가 텍스트에서 추출한다. 없는 핸들이나 나를 차단한 회원은 일반 텍스트로 남긴다.
- 201: 4.2와 같은 형식. `Location: /api/v1/doodles/{guid}` 헤더
- 오류: `400 DOODLE_TEXT_REQUIRED`, `400 DOODLE_TEXT_TOO_LONG`, `400 MEDIA_NOT_READY`, `422 LOCATION_UNTRUSTED`, `429 RATE_LIMITED`(POL-SPAM-01, 02)

### 4.4 Doodle 수정 🔒
```
PATCH /doodles/{doodleGuid}
If-Match: 3
```
```json
{
  "textLayers": [ { "pageIndex": 0, "layers": [ { "text": "수정된 낙서", "x": 0.4, "y": 0.6 } ] } ],
  "visibility": "PUBLIC",
  "recipientGuids": null,
  "fuzzed": false,
  "placeGuid": null,
  "commentsEnabled": false
}
```
- 수정 가능: 텍스트 레이어(페이지 단위로 통째 교체), 공개 범위, 수신자, 퍼징, 장소, 댓글 허용
- **수정 불가**(보내면 400): 위치, 작성 시각, 배경 미디어, 페이지 추가·삭제·순서(FR-EDIT-02, 03)
- `fuzzed: false`로 바꾸려면 `confirmExposePreciseLocation: true`도 함께 보내야 한다(FR-EDIT-04)
- 200: 4.2 형식. 오류: `403 FORBIDDEN`, `404`, `409 VERSION_CONFLICT`

### 4.5 Doodle 삭제 🔒
```
DELETE /doodles/{doodleGuid}      → 204
```

### 4.6 내 Doodle 목록 🔒
```
GET /members/me/doodles?visibility=PRIVATE&cursor=...&size=30
```
- 최신순. 4.1 항목 형식에 `location`(실제 위치)이 포함된다.

### 4.7 특정 회원의 Doodle 목록 🔓 (P2)
```
GET /members/{guid}/doodles?cursor=...
```
- 미리보기만 준다(4.1 형식, `openable` 포함). 내가 볼 수 있는 공개 범위만 포함한다.
- 현장성 원칙 때문에 위치 제한 없이 미리보기를 보여 주는 것이 맞는지는 OI-17.

### 4.8 받은 Doodle 🔒 (P2)
```
GET /members/me/received-doodles?cursor=...
```
- RECIPIENTS로 나에게 온 Doodle의 미리보기(4.1 형식)와 표시 위치. 상세를 열려면 현장에 가야 한다(FR-VIEW-08).

### 4.9 팔로잉 소식 🔒 (P2)
```
GET /feed/following?cursor=...
```
- 팔로우한 회원의 최근 Doodle 미리보기. 최신순.

---

## 5. 반응 🔒 (P2)

| Method | Path | 위치 | 응답 | 설명 |
|--------|------|:----:|------|------|
| PUT | `/doodles/{guid}/reactions/LIKE` | — | 204 | 좋아요(멱등). 열람할 수 있어야 한다 |
| DELETE | `/doodles/{guid}/reactions/LIKE` | — | 204 | 취소 |
| PUT | `/doodles/{guid}/reactions/VISITED` | 📍 | 204 | 다녀감. 열람 반경 안이고 TRUSTED여야 한다(FR-REACT-02) |
| DELETE | `/doodles/{guid}/reactions/VISITED` | — | 204 | 취소 |
| GET | `/doodles/{guid}/reactions?type=LIKE` | — | 200 목록 | 반응한 회원 목록. **작성자만** 볼 수 있다(OI-09) |

---

## 6. 댓글

| Method | Path | 권한 | 설명 |
|--------|------|:----:|------|
| GET | `/doodles/{guid}/comments?cursor=` | 🔓 | 최상위 댓글 목록(오래된 순). 각 댓글에 `replyCount`와 미리보기 답글 2개를 포함한다 |
| GET | `/comments/{commentGuid}/replies?cursor=` | 🔓 | 답글 목록 |
| POST | `/doodles/{guid}/comments` | 🔒 | 댓글 또는 답글 작성 |
| PATCH | `/comments/{commentGuid}` | 🔒 | 수정(작성자) |
| DELETE | `/comments/{commentGuid}` | 🔒 | 삭제(작성자, Doodle 작성자, 관리자). 204 |

- 댓글 목록과 작성은 **Doodle 상세를 열 수 있는 사람만** 할 수 있다. 판정 규칙은 4.2와 같고, 필요하면 📍 헤더를 보낸다.

**작성 요청**
```json
{ "message": "저도 어제 다녀왔어요 @doodler", "parentGuid": null }
```
- `parentGuid`가 답글이면 서버가 최상위 댓글로 바꾸고 원래 답글 작성자를 멘션한다(comment-domain §2.1).

**댓글 항목**
```json
{ "guid": "0193...", "parentGuid": null,
  "writer": { "guid": "0193...", "handle": "friend", "profileImageUrl": "..." },
  "message": "저도 어제 다녀왔어요 @doodler",
  "mentions": [ { "memberGuid": "0193...", "handle": "doodler" } ],
  "status": "ACTIVE", "edited": false, "replyCount": 2,
  "createdAt": "2026-11-29T11:00:00Z" }
```
- 삭제된 댓글: `status: "DELETED"`, `message: null`, `writer: null`
- 오류: `403 COMMENTS_DISABLED`, `429 RATE_LIMITED`(POL-SPAM-03)

---

## 7. 지도와 장소

| Method | Path | 권한 | 단계 | 설명 |
|--------|------|:----:|:----:|------|
| GET | `/places/nearby?query=` | 🔒📍 | P2 | 작성 위치 주변 장소 후보(`POL-GEO-06`) |
| GET | `/places/{placeGuid}` | 🔓 | P2 | 장소 정보와 태깅된 PUBLIC Doodle 수 |
| GET | `/places/{placeGuid}/doodles?cursor=` | 🔓 | P2 | 장소의 Doodle 미리보기(4.1 형식). 상세는 현장에서만 열린다 |
| GET | `/members/me/footprints?bbox=&from=&to=` | 🔒 | P2 | 발자국 지도. `{ type: WROTE \| VISITED, doodleGuid, displayLocation, at }` 목록 |
| DELETE | `/members/me/visits/{doodleGuid}` | 🔒 | P2 | 방문 기록 하나 지우기. 204 |
| DELETE | `/members/me/visits` | 🔒 | P2 | 방문 기록 전부 지우기. 204 |
| GET | `/map/heatmap?bbox=&zoom=` | 🔓 | P3 | 히트맵 칸 목록 |

**히트맵 응답**
```json
{ "data": { "precision": 5, "cells": [ { "geohash": "wydm9", "center": { "latitude": 37.56, "longitude": 126.97 }, "count": 128 } ] } }
```
- `bbox`: `minLng,minLat,maxLng,maxLat`. 영역이 너무 크면 줌 레벨에 맞춰 정밀도를 낮춘다.
- `count < POL-GEO-05`인 칸은 응답에서 뺀다.
- 히트맵은 현재 위치와 관계없이 지도 전역에서 조회할 수 있다. 개별 Doodle을 드러내지 않으므로 현장성 원칙과 충돌하지 않는다.

---

## 8. 신고 🔒

```
POST /reports
```
```json
{ "targetType": "DOODLE", "targetGuid": "0193...", "reason": "PRIVACY_EXPOSURE", "detail": "제 얼굴이 나와요" }
```
- 201 `{ "data": { "reportGuid": "..." } }`
- 오류: `409 ALREADY_REPORTED`, `400`(자기 콘텐츠 신고)
- 신고할 수 있는 조건: 대상이 나에게 보여야 한다(볼 수 없는 대상은 404).

---

## 9. 알림 🔒

| Method | Path | 설명 |
|--------|------|------|
| GET | `/notifications?cursor=` | 알림 목록(updatedAt 최신순) |
| GET | `/notifications/unread-count` | `{ "count": 3 }` |
| POST | `/notifications/{guid}/read` | 읽음 처리. 204 |
| POST | `/notifications/read-all` | 모두 읽음. 204 |
| GET / PUT | `/members/me/notification-settings` | `{ "MENTIONED": true, "COMMENTED": false, ... }` |
| PUT | `/members/me/push-devices/{deviceId}` | `{ "token": "...", "platform": "IOS" }` 등록·갱신. 204 |
| DELETE | `/members/me/push-devices/{deviceId}` | 204 |

**알림 항목**
```json
{ "guid": "0193...", "type": "REACTED",
  "actors": [ { "guid": "...", "handle": "a" }, { "guid": "...", "handle": "b" } ], "actorCount": 6,
  "subject": { "type": "DOODLE", "guid": "0193..." },
  "payload": { "reactionType": "LIKE", "thumbnailUrl": "https://cdn/.../blur.webp" },
  "read": false, "createdAt": "...", "updatedAt": "..." }
```

---

## 10. 관리자 🛡️

관리자 API는 별도 경로 접두사(`/admin`)를 쓰고, 운영 네트워크에서만 접근할 수 있게 한다(NFR-OPS-02). 모든 쓰기 요청에는 `reason`이 필수다.

| Method | Path | 설명 |
|--------|------|------|
| GET | `/admin/report-cases?status=OPEN&targetType=&cursor=` | 신고 케이스 목록(신고 수가 많은 순) |
| GET | `/admin/report-cases/{caseGuid}` | 케이스 상세: 대상 스냅샷, 신고 목록, 이전 조치 이력 |
| POST | `/admin/report-cases/{caseGuid}/assign` | 담당자 지정 |
| POST | `/admin/report-cases/{caseGuid}/resolve` | `{ "action": "HIDE" \| "DELETE" \| "WARN" \| "LOCK_MEMBER", "reason": "...", "lockUntil": null }` |
| POST | `/admin/report-cases/{caseGuid}/dismiss` | `{ "reason": "..." }` |
| POST | `/admin/moderation-actions` | 신고 없이 직접 조치: `{ "targetType", "targetGuid", "type", "reason", "lockUntil" }` |
| GET | `/admin/moderation-actions?targetGuid=` | 조치 이력(감사 로그) |
| GET | `/admin/doodles/{guid}` | 현장 제약 없이 열람. 열람 사실을 감사 로그에 남긴다 |
| GET | `/admin/members/{guid}` | 회원 상세(잠금 이력, 신고받은 이력, 위치 신뢰도 SUSPICIOUS 횟수) |

> v0과의 차이:
> - `DELETE /admin/posts/{id}`에 요청 본문(reason)을 넣지 않는다. DELETE 요청의 본문은 일부 프록시와 클라이언트가 지원하지 않는다. 조치는 `POST /admin/moderation-actions`로 통일했다.
> - 잠금 해제 API가 없었는데(PRD에 "잠금/해제"가 있음) `UNLOCK_MEMBER`로 추가했다.

---

## 부록 A. 요청 한도

| 대상 | 한도 | 정책 |
|------|------|------|
| 회원 | 분당 120회 | POL-RATE-01 |
| 비회원 | IP와 `X-Device-Id` 단위로 분당 30회 | POL-RATE-02 |
| 작성 계열 | 도메인 규칙을 따름 | POL-SPAM-* |

응답 헤더: `X-RateLimit-Limit`, `X-RateLimit-Remaining`, `X-RateLimit-Reset`

## 부록 B. v0 → v1 엔드포인트 대응

| v0 | v1 |
|----|----|
| `POST /auth/oauth/{provider}` (google, kakao, naver) | `POST /auth/oauth/{provider}` (google, apple, kakao) + `POST /auth/signup` |
| — | `POST /auth/token/refresh` |
| `GET /posts?latitude&longitude&radius&page&size` | `GET /doodles/nearby` + `X-Location` + 커서 |
| `GET /posts/my` | `GET /members/me/doodles` |
| `GET /posts/{id}` | `GET /doodles/{guid}` (현장 판정) |
| `POST /posts` (title, content, location in body) | `POST /doodles` (pages + textLayers, 위치는 헤더) |
| `PUT /posts/{id}` | `PATCH /doodles/{guid}` |
| `DELETE /posts/{id}` (204 + body) | `DELETE /doodles/{guid}` (204, body 없음) |
| `PUT /admin/users/{id}/lock` | `POST /admin/moderation-actions` (LOCK_MEMBER / UNLOCK_MEMBER) |
| `DELETE /admin/posts/{id}` (body) | `POST /admin/moderation-actions` (DELETE) |
| `title`, `address` 필드 | 없앰. 제목 개념이 없고, 주소는 Place로 옮겼다 |
