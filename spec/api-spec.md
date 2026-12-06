# API 명세서

| 항목 | 내용 |
|------|------|
| 버전 | v1.1 (v0 원본: [archive/v0/api-spec.md](archive/v0/api-spec.md)) |
| 기준 문서 | [prd.md](prd.md), `*-domain.md` |
| 스타일 | **HATEOAS** — HAL(`application/hal+json`) + RFC 9457 Problem Details |

---

## 0. 공통

### 0.1 Base URL과 진입점

| 환경 | URL |
|------|-----|
| 로컬 | `http://localhost:8080/api/v1` |
| 운영 | `https://api.<domain>/api/v1` (HTTPS만 허용, NFR-SEC-01) |

클라이언트가 직접 아는 URL은 **진입점 `GET /api/v1` 하나뿐**이다. 나머지 URL은 모두 응답의 링크를 따라가서 얻는다(§0.4). 공유 링크나 푸시로 받은 guid로 바로 이동할 때도, 진입점에 있는 템플릿 링크(`fp:doodle`)를 펼쳐서 쓴다.

### 0.2 클라이언트 식별 헤더

모든 요청에 보낸다.

```
X-Platform: IOS | ANDROID | WEB
X-App-Version: 1.4.0            (앱만)
X-Device-Id: 7b1e...            (앱은 설치 ID, 웹은 최초 방문 때 만든 값)
```

- 기능 허용 여부는 서버가 `X-Platform`으로 판정하고, 그 결과를 **링크로** 알려 준다(FR-PLAT-01). 작성과 다녀감은 `IOS`와 `ANDROID`만 허용한다(FR-PLAT-02).
- `X-Platform`은 클라이언트가 보내는 값이라 위조할 수 있다. 그래서 앱 요청에는 Phase 3에서 기기 무결성 증명(App Attest / Play Integrity) 토큰을 함께 요구한다. 그 전까지 이 헤더는 정상 사용자의 동선을 나누는 용도이지 보안 경계가 아니다. 위조에 대한 방어는 위치 신뢰도 판정(location-domain §2)이 맡는다.
- `X-App-Version`이 최소 지원 버전보다 낮으면 `426 UPGRADE_REQUIRED`를 반환한다(NFR-COMPAT-04).

### 0.3 인증

| 클라이언트 | Access Token | Refresh Token |
|------------|--------------|---------------|
| 앱 | `Authorization: Bearer …` | 응답 본문으로 받아 Keychain/Keystore에 보관 |
| 웹 | `Authorization: Bearer …` (메모리에만 보관) | `Set-Cookie: fp_rt=…; HttpOnly; Secure; SameSite=Lax; Path=/api/v1/auth` — **본문에 넣지 않는다** |

- 웹에서 Refresh Token 쿠키가 실리는 요청(`POST /auth/refresh`, `POST /auth/logout`)에는 `X-CSRF-Token` 헤더가 필요하다. 값은 로그인과 토큰 재발급 응답의 `csrfToken`이다(NFR-SEC-06, D-18). 그 밖의 API는 Bearer 헤더로 인증하므로 CSRF 토큰을 요구하지 않는다. `csrfToken` 보관 위치는 OI-27.
- 🔓는 비회원도 호출할 수 있는 API, 🔒는 회원 전용, 🛡️는 ADMIN 전용, 📱는 앱 전용이다.
- 잠긴 회원(`LOCKED`)에게는 쓰기 행위 링크를 주지 않는다. 그래도 호출하면 `403 MEMBER_LOCKED`를 반환한다.

### 0.4 HATEOAS 규칙

#### 0.4.1 형식

- 응답의 `Content-Type`은 `application/hal+json`이고, 요청 본문은 `application/json`이다.
- 리소스는 `_links`를 가지고, 하위 리소스나 목록은 `_embedded`에 넣는다.
- 링크 관계 이름은 IANA에 등록된 이름(`self`, `next`, `edit` 등)을 먼저 쓰고, 서비스 고유의 관계는 `fp:` 접두사(CURIE)를 붙인다.

```json
"_links": {
  "curies": [ { "name": "fp", "href": "https://api.<domain>/docs/rels/{rel}", "templated": true } ],
  "self": { "href": "https://api.<domain>/api/v1/doodles/0193..." }
}
```

#### 0.4.2 핵심 원칙: 링크가 있다 = 지금 할 수 있다

| 원칙 | 설명 |
|------|------|
| **행위 링크는 허용될 때만 준다** | 권한, 상태, 플랫폼, 위치를 모두 고려해서 **지금 이 사용자가 이 클라이언트에서** 할 수 있는 행위의 링크만 넣는다. 클라이언트는 링크가 있는지 없는지만 보고 버튼을 보여 줄지 정한다. 권한 규칙을 클라이언트에 다시 구현하지 않는다. |
| **막힌 이유가 사용자에게 의미 있으면 대안 링크를 준다** | 웹에서 작성이나 다녀감이 막혔으면 `fp:open-in-app`을, 열람 반경 밖이면 거리 정보를 준다. 존재를 감춰야 하는 경우(PRIVATE, 차단 등)에는 아무 링크도 주지 않는다. |
| **URL을 조합하지 않는다** | 클라이언트는 `"/doodles/" + guid` 같은 문자열 조합을 하지 않는다. 템플릿 링크(RFC 6570)를 펼치는 것만 허용한다. |
| **링크는 판정 결과일 뿐 보안 경계가 아니다** | 링크가 없는 URL을 직접 호출해도 서버는 같은 규칙으로 다시 검사한다. |
| **메서드는 관계 문서가 정한다** | HAL 링크에는 메서드 정보가 없다. 관계마다 메서드를 §0.4.4 표와 `/docs/rels/{rel}` 문서에 고정한다. |

#### 0.4.3 템플릿 링크

```json
"fp:doodle": { "href": "https://api.<domain>/api/v1/doodles/{guid}", "templated": true },
"fp:nearby": { "href": "https://api.<domain>/api/v1/doodles/nearby{?radius,sort,size}", "templated": true }
```

#### 0.4.4 링크 관계 카탈로그

| rel | 메서드 | 대상 | 주는 조건(요약) |
|-----|:------:|------|-----------------|
| `self` | GET | 자기 자신 | 항상 |
| `next` | GET | 다음 페이지 | 다음 페이지가 있을 때 |
| `edit` | PATCH | Doodle·댓글·프로필 수정 | 작성자이고 ACTIVE |
| `fp:delete` | DELETE | Doodle·댓글 삭제 | 삭제 권한이 있고 DELETED가 아님 |
| `fp:doodle` | GET | Doodle 상세(템플릿) | 진입점 |
| `fp:nearby` | GET | 근처 탐색(템플릿) | 진입점. 위치가 필요하다(📍) |
| `fp:detail` | GET | 목록 항목의 상세 | 지금 열 수 있을 때(OWNER, ON_SITE, REVISIT) |
| `fp:create-doodle` | POST | Doodle 작성 | 회원이고, 앱이고, 잠기지 않았을 때 |
| `fp:upload-media` | POST | 미디어 업로드 URL 발급 | 회원, 앱 |
| `fp:writer` | GET | 작성자 프로필 | 항상(차단 관계면 목록에 아예 나오지 않음) |
| `fp:place` | GET | 태깅된 장소 | 장소가 있을 때 |
| `fp:comments` | GET | 댓글 목록 | 상세를 열 수 있을 때 |
| `fp:add-comment` | POST | 댓글 작성 | 열람 가능 + 댓글 허용 + 회원 |
| `fp:replies` | GET | 답글 목록 | 답글이 있을 때 |
| `fp:reply` | POST | 답글 작성 | 최상위 댓글이고 `fp:add-comment` 조건을 만족할 때 |
| `fp:like` / `fp:unlike` | PUT / DELETE | 좋아요 / 취소 | 열람 가능한 회원. 이미 눌렀는지에 따라 둘 중 하나만 준다 |
| `fp:mark-visited` / `fp:unmark-visited` | PUT / DELETE | 다녀감 / 취소 | `fp:mark-visited`: **앱**, ON_SITE, TRUSTED. `fp:unmark-visited`: 이미 남겼으면 플랫폼과 무관하게 |
| `fp:reactions` | GET | 반응한 회원 목록 | 작성자 |
| `fp:report` | POST | 신고 | 회원이고 대상이 내 것이 아닐 때 |
| `fp:open-in-app` | GET | 앱 딥링크(Universal/App Link) | 웹에서 앱 전용 행위가 막혔을 때 |
| `fp:follow` / `fp:unfollow` | PUT / DELETE | 팔로우 | 본인이 아니고 차단 관계가 아닐 때, 상태에 따라 하나 |
| `fp:block` / `fp:unblock`, `fp:mute` / `fp:unmute` | PUT / DELETE | 차단·뮤트 | 본인이 아닐 때, 상태에 따라 하나 |
| `fp:me`, `fp:my-doodles`, `fp:received`, `fp:feed`, `fp:footprints`, `fp:notifications`, `fp:settings` | GET | 개인 리소스 | 회원 |
| `fp:heatmap` | GET | 히트맵(템플릿) | 항상 |
| `fp:member`, `fp:member-by-handle` | GET | 회원 프로필(멘션 대상 / 핸들 템플릿) | 항상 |
| `fp:login` | POST | OAuth 로그인(템플릿 `{provider}`) | 비회원 |
| `fp:signup`, `fp:check-handle`, `fp:terms` | POST / GET / GET | 가입 완료 / 핸들 확인 / 현재 약관 | `SIGNUP_REQUIRED` 응답 |
| `fp:entry` | GET | 진입점 | 로그인 직후, 공유 미리보기 |
| `fp:refresh`, `fp:logout` | POST | 토큰 | 회원 |
| `fp:share`, `fp:preview` | GET | 공유 URL / 개인화하지 않은 공유 미리보기 | PUBLIC이고 ACTIVE |
| `fp:target` | GET | 알림이 가리키는 대상 | 알림 항목 |
| `fp:admin` | GET | 관리자 진입점 | ADMIN이고 웹일 때 |

### 0.5 위치 헤더 (📍)

현재 위치가 필요한 요청(근처 탐색, 현장 열람, 작성, 다녀감)에는 아래 헤더를 보낸다. URL은 액세스 로그, 프록시, CDN에 남기 때문에 쿼리 파라미터가 아니라 헤더로 보낸다(NFR-PRIV-02).

```
X-Location: lat=37.56650;lng=126.97800;acc=12.5;ts=2026-11-29T10:30:00Z;mock=0
```

| 필드 | 필수 | 설명 |
|------|:----:|------|
| lat, lng | ○ | 위도, 경도 |
| acc | ○ | 수평 정확도(m) |
| ts | ○ | 측정 시각(ISO-8601 UTC) |
| mock | △ | Android 앱은 필수. 웹과 iOS는 보내지 않는다(알 수 없다) |

- 모바일 웹은 브라우저 Geolocation API(`enableHighAccuracy: true`)로 얻은 값을 보낸다. PC 웹은 위치를 보내지 않는다(FR-PLAT-03).
- 헤더가 필요한데 없으면 `400 LOCATION_REQUIRED`, 판정이 REJECTED면 `422 LOCATION_UNTRUSTED`를 반환한다.
- 커스텀 헤더라 웹에서는 CORS preflight가 생긴다. `Access-Control-Max-Age`를 길게 잡아 preflight 횟수를 줄인다.

### 0.6 목록과 페이지네이션

목록은 HAL 컬렉션이다. 페이지는 **커서** 방식이며, 다음 페이지 URL을 `next` 링크로 준다. 클라이언트는 커서 값을 해석하지 않는다.

```json
{
  "_embedded": { "fp:doodles": [ { … }, { … } ] },
  "_links": {
    "self": { "href": "…/doodles/nearby?radius=1000" },
    "next": { "href": "…/doodles/nearby?radius=1000&cursor=eyJkIjoxNTAuNSwiZyI6Ii4uLiJ9" }
  }
}
```

> v0은 `page/size/totalElements`를 썼다. 거리순 위치 검색에서 `COUNT(*)`와 `OFFSET`은 비용이 크고, 새 글이 들어오면 항목이 중복되거나 빠진다.

### 0.7 오류: Problem Details (RFC 9457)

```
HTTP/1.1 403 Forbidden
Content-Type: application/problem+json
```
```json
{
  "type": "https://api.<domain>/docs/problems/out-of-view-radius",
  "title": "Doodle에 더 가까이 가야 열 수 있어요.",
  "status": 403,
  "code": "OUT_OF_VIEW_RADIUS",
  "remainingMeters": 150,
  "traceId": "a1b2c3",
  "_links": { "fp:nearby": { "href": "…/doodles/nearby{?radius,sort,size}", "templated": true } }
}
```

- `code`는 클라이언트가 분기에 쓰는 안정적인 값이다. `title`은 사람에게 보여 줄 문구라 바뀔 수 있다.
- 오류에도 다음에 할 수 있는 행위가 있으면 `_links`를 넣는다(예: `APP_REQUIRED` → `fp:open-in-app`).
- 유효성 오류는 `errors: [ { "field": "pages[0].textLayers[1].text", "reason": "TOO_LONG" } ]`를 함께 준다.

| HTTP | code | 설명 | 함께 주는 링크 |
|------|------|------|----------------|
| 400 | INVALID_REQUEST | 유효성 검증 실패 | — |
| 400 | LOCATION_REQUIRED | 위치 헤더 없음 또는 형식 오류 | — |
| 400 | DOODLE_TEXT_REQUIRED / DOODLE_TEXT_TOO_LONG | INV-D02 / INV-D03 위반 | — |
| 400 | MEDIA_NOT_READY | 업로드가 끝나지 않았거나 다른 회원의 미디어 | — |
| 400 | UNSUPPORTED_PROVIDER / INVALID_OAUTH_CODE | OAuth 오류 | `fp:login` |
| 401 | UNAUTHORIZED / TOKEN_EXPIRED | 인증 필요 / 토큰 만료 | `fp:login` / `fp:refresh` |
| 401 | REFRESH_TOKEN_REUSED | 재사용 감지. 모든 세션 무효화(FR-AUTH-05) | `fp:login` |
| 403 | FORBIDDEN | 권한 없음 | — |
| 403 | APP_REQUIRED | 웹에서 앱 전용 행위 요청(FR-PLAT-02) | `fp:open-in-app` |
| 403 | OUT_OF_VIEW_RADIUS | 열람 반경 밖(`remainingMeters`, 50m 단위 올림) | `fp:nearby` |
| 403 | MEMBER_LOCKED | 잠긴 회원(`lockedUntil`) | — |
| 403 | COMMENTS_DISABLED | 댓글이 막힌 Doodle | — |
| 403 | CSRF_TOKEN_INVALID | 웹 CSRF 토큰 불일치 | `fp:refresh` |
| 404 | NOT_FOUND | 없음. **권한이 없어 존재를 감춰야 할 때도 같다**(doodle-domain §6.1) | — |
| 409 | HANDLE_TAKEN / ALREADY_REPORTED / VERSION_CONFLICT | 충돌 | `self`(VERSION_CONFLICT: 최신 상태 다시 읽기) |
| 422 | LOCATION_UNTRUSTED | 위치 신뢰도 REJECTED(`reason`) | — |
| 426 | UPGRADE_REQUIRED | 앱 버전이 최소 지원 버전보다 낮음 | `fp:open-in-app`(스토어) |
| 429 | RATE_LIMITED | 한도 초과. `Retry-After` 헤더와 `retryAt` | — |
| 500 | INTERNAL_SERVER_ERROR | 서버 오류 | — |

### 0.8 기타 공통 규칙

- 식별자는 UUID 문자열이다. 링크 `href`는 절대 URL이다(프록시 뒤에서는 `X-Forwarded-*` 헤더로 만든다).
- 시각은 ISO-8601 UTC로 주고, 현지 시각 표시용으로 `zoneId`를 함께 준다.
- 부분 수정은 `PATCH`(`application/merge-patch+json`, RFC 7396)를 쓴다. 보내지 않은 필드는 바꾸지 않고, `null`은 값을 지운다.
- 수정할 수 있는 리소스는 `ETag: "3"`(version)을 준다. 수정 요청에 `If-Match: "3"`을 보내야 하며, 맞지 않으면 `412 Precondition Failed`(code `VERSION_CONFLICT`)를 반환한다.
- 작성 API는 `Idempotency-Key` 헤더를 지원한다(24시간 동안 같은 키면 같은 응답). 모바일 네트워크에서 재시도해도 Doodle이 두 번 생기지 않게 하기 위해서다.
- 개인화된 응답(링크가 사용자·위치·플랫폼마다 다르다)은 `Cache-Control: private, no-store`로 보낸다. 공유 미리보기(§12)만 CDN에 캐시한다.

---

## 1. 진입점 🔓

```
GET /api/v1
```

**200 — 비회원, 웹**
```json
{
  "_links": {
    "curies": [ { "name": "fp", "href": "https://api.<domain>/docs/rels/{rel}", "templated": true } ],
    "self": { "href": "…/api/v1" },
    "fp:doodle": { "href": "…/doodles/{guid}", "templated": true },
    "fp:nearby": { "href": "…/doodles/nearby{?radius,sort,size}", "templated": true },
    "fp:heatmap": { "href": "…/map/heatmap{?bbox,zoom}", "templated": true },
    "fp:member-by-handle": { "href": "…/members/by-handle/{handle}", "templated": true },
    "fp:login": { "href": "…/auth/oauth/{provider}", "templated": true },
    "fp:open-in-app": { "href": "https://<domain>/app" }
  }
}
```

**200 — 회원, 앱**: 위 링크에 `fp:me`, `fp:my-doodles`, `fp:received`, `fp:feed`, `fp:footprints`, `fp:notifications`, `fp:settings`, `fp:create-doodle`, `fp:upload-media`, `fp:refresh`, `fp:logout`이 추가되고 `fp:login`과 `fp:open-in-app`은 빠진다. ADMIN이 웹에서 접속하면 `fp:admin`이 추가된다.

> PC 웹에도 `fp:nearby`를 준다. 서버는 모바일 웹과 PC 웹을 구분하지 않기 때문이다. PC 웹 클라이언트는 이 링크를 쓰지 않고 안내 문구를 보여 준다(FR-PLAT-03).

---

## 2. 인증

### 2.1 OAuth 로그인 🔓 (`fp:login`)
```
POST /auth/oauth/{provider}        provider: google | apple | kakao
```
```json
{ "authorizationCode": "...", "redirectUri": "footprint://oauth/callback", "codeVerifier": "...", "nonce": "..." }
```
- PKCE(`codeVerifier`)는 필수다. 웹은 리다이렉트 방식이고, 웹 Apple 로그인은 Services ID로 받은 코드를 쓴다(FR-AUTH-09).

**200 — 기존 회원**
```json
{
  "status": "SIGNED_IN",
  "accessToken": "...", "expiresIn": 3600,
  "refreshToken": "...",
  "csrfToken": null,
  "_embedded": { "fp:member": { "guid": "0193...", "handle": "doodler", "nickname": "낙서꾼", "_links": { "self": { "href": "…/members/0193..." } } } },
  "_links": { "self": { "href": "…/auth/oauth/google" }, "fp:me": { "href": "…/members/me" }, "fp:entry": { "href": "…/api/v1" } }
}
```
- 웹: `refreshToken`은 `null`이고 쿠키로 내려간다. 대신 `csrfToken`에 값이 있다.
- 로그인한 뒤 클라이언트는 진입점(`fp:entry`)을 다시 읽어 링크 집합을 바꾼다.

**200 — 신규 회원**
```json
{
  "status": "SIGNUP_REQUIRED",
  "signupToken": "...", "expiresIn": 600, "suggestedNickname": "홍길동",
  "_links": {
    "fp:signup": { "href": "…/auth/signup" },
    "fp:check-handle": { "href": "…/auth/handles/{handle}/availability", "templated": true },
    "fp:terms": { "href": "…/terms/current" }
  }
}
```
> 가입 절차(약관 동의, 핸들 입력, FR-AUTH-03)가 필요해서 로그인과 가입을 두 단계로 나눴다. v0에는 이 단계가 들어갈 자리가 없었다.

### 2.2 회원가입 완료 🔓 (`fp:signup`)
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
- 201: 2.1의 `SIGNED_IN`과 같다. 오류: `409 HANDLE_TAKEN`, `400 INVALID_REQUEST`(필수 약관 미동의, 연령 미달)

### 2.3 토큰 재발급 🔓 (`fp:refresh`)
```
POST /auth/token/refresh
```
- 앱: 본문 `{ "refreshToken": "..." }`. 웹: 본문 없이 쿠키로 보낸다.
- 200: 새 Access Token과 **새 Refresh Token**(웹은 쿠키, `csrfToken` 갱신). 이전 토큰은 바로 무효가 된다.
- 401 `REFRESH_TOKEN_REUSED`

### 2.4 로그아웃 🔒 (`fp:logout`)
```
POST /auth/logout
```
- 204. 리프레시 토큰과 이 기기의 푸시 등록을 무효화한다. 웹은 쿠키도 지운다.

### 2.5 핸들 사용 가능 여부 🔓 (`fp:check-handle`)
```
GET /auth/handles/{handle}/availability   → 200 { "available": false, "reason": "TAKEN", "_links": { "self": … } }
```

---

## 3. 회원

### 3.1 내 정보 🔒 (`fp:me`)
```
GET /members/me
```
```json
{
  "guid": "0193...", "handle": "doodler", "nickname": "낙서꾼", "bio": "...", "status": "ACTIVE",
  "consents": [ { "type": "PUSH", "agreed": false, "version": "2026-11" } ],
  "_links": {
    "self": { "href": "…/members/me" },
    "edit": { "href": "…/members/me" },
    "fp:consents": { "href": "…/members/me/consents" },
    "fp:withdraw": { "href": "…/members/me" },
    "fp:my-doodles": { "href": "…/members/me/doodles{?visibility}", "templated": true },
    "fp:blocks": { "href": "…/members/me/blocks" },
    "fp:mutes": { "href": "…/members/me/mutes" },
    "fp:notification-settings": { "href": "…/members/me/notification-settings" },
    "fp:push-device": { "href": "…/members/me/push-devices/{deviceId}", "templated": true }
  }
}
```
- `edit`(PATCH): `nickname`, `bio`, `profileMediaGuid`, `handle`(`POL-MEMBER-01`)
- `fp:withdraw`(DELETE): 탈퇴. 처리 방식은 member-domain §5
- `fp:consents`(PUT): 선택 약관 동의 변경

### 3.2 공개 프로필 🔓
```
GET /members/{memberGuid}            (fp:writer 등으로 도달)
GET /members/by-handle/{handle}      (fp:member-by-handle)
```
```json
{
  "guid": "0193...", "handle": "friend", "nickname": "친구", "bio": "...",
  "stats": { "doodleCount": 42, "followerCount": 120, "followingCount": 80 },
  "relation": { "following": false, "followedBy": true, "muted": false },
  "_links": {
    "self": { "href": "…/members/0193..." },
    "fp:doodles": { "href": "…/members/0193.../doodles" },
    "fp:followers": { "href": "…/members/0193.../followers" },
    "fp:following": { "href": "…/members/0193.../following" },
    "fp:follow": { "href": "…/members/0193.../follow" },
    "fp:block": { "href": "…/members/0193.../block" },
    "fp:mute": { "href": "…/members/0193.../mute" },
    "fp:report": { "href": "…/reports" }
  }
}
```
- 차단 관계면 404를 반환한다. `relation`과 행위 링크는 로그인했을 때만 준다.
- 이미 팔로우하고 있으면 `fp:follow` 대신 `fp:unfollow`를 준다. 차단·뮤트도 같다.

### 3.3 관계 행위 🔒 (P2, 차단은 MVP)

| rel | 메서드 | URL | 응답 |
|-----|:------:|-----|------|
| `fp:follow` / `fp:unfollow` | PUT / DELETE | `/members/{guid}/follow` | 204 |
| `fp:remove-follower` | DELETE | `/members/me/followers/{guid}` | 204 |
| `fp:block` / `fp:unblock` | PUT / DELETE | `/members/{guid}/block` | 204 |
| `fp:mute` / `fp:unmute` | PUT / DELETE | `/members/{guid}/mute` | 204 |
| `fp:followers`, `fp:following`, `fp:blocks`, `fp:mutes` | GET | — | 회원 컬렉션(`_embedded.fp:members`) |

- PUT과 DELETE는 멱등이다. 204 응답에는 본문이 없으므로, 바뀐 링크가 필요하면 프로필을 다시 읽는다.

---

## 4. 미디어 🔒📱

### 4.1 업로드 URL 발급 (`fp:upload-media`)
```
POST /media/uploads
```
```json
{ "type": "IMAGE", "mimeType": "image/heic", "sizeBytes": 2483011, "width": 3024, "height": 4032, "durationMs": null, "purpose": "DOODLE" }
```
**201**
```json
{
  "mediaGuid": "0193...", "status": "PENDING", "expiresAt": "2026-11-29T10:45:00Z",
  "_links": {
    "fp:upload": { "href": "https://storage/...signed" },
    "fp:complete": { "href": "…/media/uploads/0193.../complete" }
  },
  "uploadHeaders": { "Content-Type": "image/heic" }
}
```
- `fp:upload`는 저장소의 사전 서명 URL이다(메서드 PUT). 우리 API가 아니므로 인증 헤더를 붙이지 않는다.
- `purpose`가 `PROFILE`이면 웹에서도 쓸 수 있다(프로필 사진 변경).

### 4.2 업로드 완료 (`fp:complete`, POST)
- 서버는 객체가 실제로 있는지, 크기와 MIME 타입(매직 바이트)이 맞는지 확인한다. 그다음 **EXIF를 지우고**(NFR-SEC-04), **웹 호환 형식으로 변환**한다(HEIC → WebP/JPEG, 영상 → H.264 MP4, NFR-COMPAT-02).
- 200 `{ "mediaGuid": "...", "status": "READY" | "PROCESSING", "_links": { "self": … } }`
- 24시간 안에 Doodle에 붙지 않은 미디어는 지운다.

---

## 5. Doodle

### 5.1 근처 Doodle 목록 🔓📍 (`fp:nearby`)
```
GET /doodles/nearby{?radius,sort,size}
```
| 파라미터 | 기본값 | 설명 |
|----------|--------|------|
| radius | 1000 | 미터. 최대 `POL-GEO-01`(3000)을 넘으면 잘라서 처리한다 |
| sort | DISTANCE | `DISTANCE` 또는 `LATEST` |
| size | 30 | 1..100 |

- 중심 좌표는 `X-Location`이다. **임의 좌표를 지정하는 파라미터는 없다**(현재 위치 근처만 조회한다는 결정, D-03).
- 대상: PUBLIC, 그리고 로그인했다면 내가 볼 수 있는 FOLLOWERS·RECIPIENTS Doodle과 내 Doodle. 차단·뮤트한 회원의 Doodle은 뺀다.

**200**
```json
{
  "_embedded": {
    "fp:doodles": [ {
      "guid": "0193...",
      "displayLocation": { "latitude": 37.5662, "longitude": 126.9781 },
      "fuzzed": true,
      "distanceMeters": 150,
      "visibility": "PUBLIC",
      "preview": { "thumbnailUrl": "https://cdn/.../blur.webp", "blurred": true, "pageCount": 2, "hasVideo": false },
      "writerHandle": "doodler",
      "placeName": "광화문 광장",
      "counts": { "likes": 12, "visited": 5, "comments": 3 },
      "createdAt": "2026-11-29T10:30:00Z", "zoneId": "Asia/Seoul",
      "_links": {
        "self": { "href": "…/doodles/0193..." },
        "fp:writer": { "href": "…/members/0193..." }
      }
    }, {
      "guid": "0194...",
      "distanceMeters": 50,
      "preview": { "thumbnailUrl": "https://cdn/.../thumb.webp", "blurred": false, "pageCount": 1, "hasVideo": false },
      "…": "…",
      "_links": {
        "self": { "href": "…/doodles/0194..." },
        "fp:detail": { "href": "…/doodles/0194..." },
        "fp:writer": { "href": "…/members/0195..." }
      }
    } ]
  },
  "_links": { "self": { "href": "…/doodles/nearby?radius=1000" }, "next": { "href": "…&cursor=…" } }
}
```
- **`fp:detail`이 있으면 지금 열 수 있다**(열람 반경 안이거나, 방문했거나, 작성자). 없으면 지도에 마커와 거리만 보여 준다. v1.0의 `openable` 필드를 이 링크로 대체했다.
- `self`는 항목을 식별하는 URL이다. `fp:detail`이 없는데 `self`를 GET하면 `403 OUT_OF_VIEW_RADIUS`가 반환된다.
- `distanceMeters`: 표시 위치까지의 거리, 50m 단위 반올림
- `preview.blurred`: `fp:detail`이 없으면 항상 true(FR-VIEW-02)
- 목록 항목에는 행위 링크(좋아요 등)를 넣지 않는다. 응답 크기를 줄이기 위해서이며, 행위는 상세에서 한다.

### 5.2 Doodle 상세 🔓📍 (`fp:detail`, `fp:doodle`)
```
GET /doodles/{guid}
```
- 작성자 본인이나 방문했던 회원은 `X-Location`을 보내지 않아도 된다. 회원이 현장에서 열면 Visit이 기록된다.
- `ETag: "3"`

**200 — 앱으로 현장에서 연 회원(작성자 아님)**
```json
{
  "guid": "0193...",
  "pages": [ {
    "index": 0,
    "background": { "type": "IMAGE", "url": "https://cdn/.../0.webp", "width": 3024, "height": 4032, "durationMs": null },
    "textLayers": [ { "text": "여기 노을 최고 @friend", "x": 0.5, "y": 0.72, "rotation": -8.0, "scale": 1.4,
                      "color": "#FFFFFF", "font": "HANDWRITING_1", "style": "OUTLINE", "zIndex": 1 } ]
  } ],
  "altText": "여기 노을 최고 @friend",
  "mentions": [ { "handle": "friend", "_links": { "fp:member": { "href": "…/members/0196..." } } } ],
  "displayLocation": { "latitude": 37.5662, "longitude": 126.9781 },
  "location": null,
  "fuzzed": true,
  "visibility": "PUBLIC",
  "commentsEnabled": true,
  "counts": { "likes": 12, "visited": 5, "comments": 3 },
  "access": "ON_SITE",
  "edited": false,
  "createdAt": "2026-11-29T10:30:00Z", "updatedAt": "2026-11-29T10:30:00Z", "zoneId": "Asia/Seoul",
  "_embedded": {
    "fp:writer": { "guid": "0193...", "handle": "doodler", "nickname": "낙서꾼", "profileImageUrl": "…", "_links": { "self": { "href": "…/members/0193..." } } },
    "fp:place": { "guid": "0197...", "name": "광화문 광장", "_links": { "self": { "href": "…/places/0197..." } } }
  },
  "_links": {
    "self": { "href": "…/doodles/0193..." },
    "fp:comments": { "href": "…/doodles/0193.../comments" },
    "fp:add-comment": { "href": "…/doodles/0193.../comments" },
    "fp:like": { "href": "…/doodles/0193.../reactions/LIKE" },
    "fp:mark-visited": { "href": "…/doodles/0193.../reactions/VISITED" },
    "fp:share": { "href": "…/doodles/0193.../share" },
    "fp:report": { "href": "…/reports" }
  }
}
```

**상황별 링크 차이**

| 상황 | 추가되는 링크 | 빠지는 링크 |
|------|---------------|-------------|
| 작성자 | `edit`, `fp:delete`, `fp:reactions` | `fp:report`, `fp:mark-visited`. 작성자에게는 `location`에 실제 위치가 들어간다 |
| 모바일 웹에서 현장 열람 | `fp:open-in-app` | `fp:mark-visited`(FR-PLAT-02) |
| 원격 재열람(`access: REVISIT`) | — | `fp:mark-visited` |
| 이미 좋아요·다녀감을 남김 | `fp:unlike`, `fp:unmark-visited` | `fp:like`, `fp:mark-visited` |
| 댓글 막힘 / 잠긴 회원 / 비회원 | — | `fp:add-comment`(비회원·잠긴 회원은 모든 쓰기 링크) |
| PUBLIC이 아님 | — | `fp:share` |

- `location`(실제 작성 위치)은 **작성자 본인에게만** 값이 있고, 다른 사람에게는 항상 `null`이다.
- `access`: `OWNER`, `ON_SITE`, `REVISIT`
- `altText`: 모든 텍스트 레이어를 이은 것(NFR-UX-03)

**오류**: `403 OUT_OF_VIEW_RADIUS`, `403 FORBIDDEN`(FOLLOWERS이고 팔로우하지 않음), `404 NOT_FOUND`(PRIVATE, 남의 RECIPIENTS, 차단, 숨김, 삭제), `422 LOCATION_UNTRUSTED`

### 5.3 Doodle 작성 🔒📍📱 (`fp:create-doodle`)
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

- **작성 위치는 본문이 아니라 `X-Location`에서만 가져온다**(FR-DOODLE-01). 본문에 좌표 필드를 두지 않아 클라이언트가 위치를 고를 수 없게 한다.
- 멘션(`@handle`)은 서버가 텍스트에서 추출한다. 없는 핸들이나 나를 차단한 회원은 일반 텍스트로 남긴다.
- 201: 5.2와 같은 형식. `Location` 헤더에 새 Doodle의 URL을 준다.
- 오류: `403 APP_REQUIRED`(웹), `400 DOODLE_TEXT_REQUIRED`, `400 DOODLE_TEXT_TOO_LONG`, `400 MEDIA_NOT_READY`, `422 LOCATION_UNTRUSTED`, `429 RATE_LIMITED`(POL-SPAM-01, 02)

### 5.4 Doodle 수정 🔒 (`edit`)
```
PATCH /doodles/{guid}
Content-Type: application/merge-patch+json
If-Match: "3"
```
```json
{
  "textLayers": [ { "pageIndex": 0, "layers": [ { "text": "수정된 낙서", "x": 0.4, "y": 0.6 } ] } ],
  "visibility": "PUBLIC",
  "recipientGuids": null,
  "fuzzed": false,
  "confirmExposePreciseLocation": true,
  "placeGuid": null,
  "commentsEnabled": false
}
```
- 수정할 수 있는 것: 텍스트 레이어(페이지 단위로 통째로 교체), 공개 범위, 수신자, 퍼징, 장소, 댓글 허용. 위치와 관계없는 행위라 **웹에서도 할 수 있다**.
- **수정할 수 없는 것**(보내면 400): 위치, 작성 시각, 배경 미디어, 페이지 추가·삭제·순서(FR-EDIT-02, 03)
- `fuzzed: false`로 바꾸려면 `confirmExposePreciseLocation: true`도 보내야 한다(FR-EDIT-04).
- 200: 5.2 형식과 새 `ETag`. 오류: `403`, `404`, `412 VERSION_CONFLICT`

### 5.5 Doodle 삭제 🔒 (`fp:delete`)
```
DELETE /doodles/{guid}      → 204
```

### 5.6 Doodle 컬렉션

| rel | URL | 권한 | 단계 | 설명 |
|-----|-----|:----:|:----:|------|
| `fp:my-doodles` | `GET /members/me/doodles{?visibility}` | 🔒 | MVP | 최신순. 항목에 `location`(실제 위치)이 포함된다 |
| `fp:doodles` (프로필) | `GET /members/{guid}/doodles` | 🔓 | P2 | 미리보기만 준다. 내가 볼 수 있는 공개 범위만 포함한다(OI-17) |
| `fp:received` | `GET /members/me/received-doodles` | 🔒 | P2 | RECIPIENTS로 나에게 온 Doodle(FR-VIEW-08) |
| `fp:feed` | `GET /feed/following` | 🔒 | P2 | 팔로우한 회원의 최근 Doodle |

- 항목 형식은 5.1과 같다. 열 수 있는 항목에만 `fp:detail`이 붙는다.

---

## 6. 반응 🔒 (P2)

| rel | 메서드 | URL | 위치 | 응답 |
|-----|:------:|-----|:----:|------|
| `fp:like` / `fp:unlike` | PUT / DELETE | `/doodles/{guid}/reactions/LIKE` | — | 204 |
| `fp:mark-visited` | PUT | `/doodles/{guid}/reactions/VISITED` | 📍📱 | 204. 열람 반경 안이고 TRUSTED여야 한다(FR-REACT-02). 웹이면 `403 APP_REQUIRED` |
| `fp:unmark-visited` | DELETE | `/doodles/{guid}/reactions/VISITED` | — | 204 |
| `fp:reactions` | GET | `/doodles/{guid}/reactions{?type}` | — | 반응한 회원 컬렉션. **작성자만**(OI-09) |

---

## 7. 댓글

| rel | 메서드 | URL | 권한 | 설명 |
|-----|:------:|-----|:----:|------|
| `fp:comments` | GET | `/doodles/{guid}/comments` | 🔓 | 최상위 댓글(오래된 순). 각 댓글에 `replyCount`와 미리보기 답글 2개를 `_embedded`로 포함한다 |
| `fp:replies` | GET | `/comments/{guid}/replies` | 🔓 | 답글 목록 |
| `fp:add-comment` | POST | `/doodles/{guid}/comments` | 🔒 | 댓글 작성 |
| `fp:reply` | POST | `/comments/{guid}/replies` | 🔒 | 답글 작성 |
| `edit` | PATCH | `/comments/{guid}` | 🔒 | 수정(작성자) |
| `fp:delete` | DELETE | `/comments/{guid}` | 🔒 | 삭제(작성자, Doodle 작성자, 관리자). 204 |

- 댓글 목록과 작성은 **Doodle 상세를 열 수 있는 사람만** 할 수 있다. 판정 규칙은 5.2와 같다. 원격 재열람(REVISIT)으로도 할 수 있으므로 PC 웹에서도 쓸 수 있다.
- v1.0의 "`parentGuid`를 본문에 넣는 방식"을 답글 전용 URL(`fp:reply`)로 바꿨다. 답글을 달 수 있는지가 링크로 드러난다.

**댓글 작성 요청**: `{ "message": "저도 어제 다녀왔어요 @doodler" }`

**댓글 항목**
```json
{
  "guid": "0193...", "message": "저도 어제 다녀왔어요 @doodler", "status": "ACTIVE", "edited": false,
  "replyCount": 2, "createdAt": "2026-11-29T11:00:00Z",
  "_embedded": {
    "fp:writer": { "handle": "friend", "profileImageUrl": "…", "_links": { "self": { "href": "…/members/0196..." } } },
    "fp:replies": [ { "guid": "…", "message": "…", "_links": { "self": { "href": "…/comments/…" } } } ]
  },
  "_links": {
    "self": { "href": "…/comments/0193..." },
    "fp:replies": { "href": "…/comments/0193.../replies" },
    "fp:reply": { "href": "…/comments/0193.../replies" },
    "edit": { "href": "…/comments/0193..." },
    "fp:delete": { "href": "…/comments/0193..." },
    "fp:report": { "href": "…/reports" }
  }
}
```
- 삭제된 댓글: `status: "DELETED"`, `message: null`, `fp:writer` 없음, 행위 링크 없음
- 오류: `403 COMMENTS_DISABLED`, `429 RATE_LIMITED`(POL-SPAM-03)

---

## 8. 지도와 장소

| rel | 메서드 | URL | 권한 | 단계 | 설명 |
|-----|:------:|-----|:----:|:----:|------|
| `fp:place-candidates` | GET | `/places/nearby{?query}` | 🔒📍📱 | P2 | 작성 화면의 장소 후보(`POL-GEO-06`). 작성 화면에서 쓰므로 진입점이 아니라 `fp:create-doodle` 응답 흐름에서 쓴다 |
| `fp:place` | GET | `/places/{guid}` | 🔓 | P2 | 장소 정보와 태깅된 PUBLIC Doodle 수 |
| `fp:place-doodles` | GET | `/places/{guid}/doodles` | 🔓 | P2 | 장소의 Doodle 미리보기(5.1 항목 형식) |
| `fp:footprints` | GET | `/members/me/footprints{?bbox,from,to}` | 🔒 | P2 | 발자국 지도. 항목은 `{ type: WROTE \| VISITED, displayLocation, at }`이고 `fp:detail` 링크를 가진다 |
| `fp:erase-visit` | DELETE | `/members/me/visits/{doodleGuid}` | 🔒 | P2 | 방문 기록 하나 지우기. 발자국 항목(type=VISITED)에 붙는다 |
| `fp:erase-all-visits` | DELETE | `/members/me/visits` | 🔒 | P2 | 방문 기록 전부 지우기. `fp:footprints` 컬렉션에 붙는다 |
| `fp:heatmap` | GET | `/map/heatmap{?bbox,zoom}` | 🔓 | P3 | 히트맵 칸 목록 |

**히트맵 응답**
```json
{ "precision": 5, "cells": [ { "geohash": "wydm9", "center": { "latitude": 37.56, "longitude": 126.97 }, "count": 128 } ],
  "_links": { "self": { "href": "…/map/heatmap?bbox=…&zoom=12" } } }
```
- `bbox`: `minLng,minLat,maxLng,maxLat`. 영역이 너무 크면 줌 레벨에 맞춰 정밀도를 낮춘다.
- `count < POL-GEO-05`인 칸은 뺀다. 히트맵은 현재 위치와 관계없이 조회할 수 있고(PC 웹 포함), 개별 Doodle을 드러내지 않으므로 현장성 원칙과 충돌하지 않는다. 같은 bbox·zoom이면 결과가 같으므로 CDN에 캐시한다.

---

## 9. 신고 🔒 (`fp:report`)

```
POST /reports
```
```json
{ "targetType": "DOODLE", "targetGuid": "0193...", "reason": "PRIVACY_EXPOSURE", "detail": "제 얼굴이 나와요" }
```
- 201 `{ "reportGuid": "...", "_links": { "self": … } }`
- 오류: `409 ALREADY_REPORTED`, `400`(자기 콘텐츠). 볼 수 없는 대상은 404
- `fp:report` 링크는 모든 대상에서 같은 URL을 가리키고, 대상은 본문으로 지정한다. 대상별 URL(`/doodles/{guid}/reports`)로 나누지 않은 이유는 신고 처리가 대상 종류와 무관한 하나의 흐름이기 때문이다.

---

## 10. 알림 🔒

| rel | 메서드 | URL | 설명 |
|-----|:------:|-----|------|
| `fp:notifications` | GET | `/notifications` | 알림 컬렉션(updatedAt 최신순). 컬렉션에 `unreadCount`와 `fp:read-all` 링크를 포함한다 |
| `fp:read` | POST | `/notifications/{guid}/read` | 읽음 처리(204). 안 읽은 알림에만 붙는다 |
| `fp:read-all` | POST | `/notifications/read-all` | 모두 읽음(204) |
| `fp:notification-settings` | GET / PUT | `/members/me/notification-settings` | `{ "MENTIONED": true, "COMMENTED": false, … }` |
| `fp:push-device` | PUT / DELETE | `/members/me/push-devices/{deviceId}` | 푸시 등록·해제(204) |

**푸시 등록 요청**
```json
{ "channel": "APNS" | "FCM" | "WEB_PUSH", "token": "...", "webPushKeys": { "p256dh": "...", "auth": "..." } }
```
- `WEB_PUSH`(P2)는 Push API 구독 정보(`endpoint`를 `token`에, 키를 `webPushKeys`에)를 보낸다. 서버는 VAPID로 서명해서 보낸다.

**알림 항목**
```json
{
  "type": "REACTED", "actorCount": 6, "read": false, "createdAt": "…", "updatedAt": "…",
  "actors": [ { "handle": "a" }, { "handle": "b" } ],
  "payload": { "reactionType": "LIKE", "thumbnailUrl": "https://cdn/.../blur.webp" },
  "_links": {
    "self": { "href": "…/notifications/0193..." },
    "fp:target": { "href": "…/doodles/0193..." },
    "fp:read": { "href": "…/notifications/0193.../read" }
  }
}
```
- 클라이언트는 알림 종류마다 이동 경로를 하드코딩하지 않고, 알림을 누르면 `fp:target`을 따라간다. 알림 종류가 늘어나도 클라이언트를 고칠 필요가 없다.

---

## 11. 관리자 🛡️ (`fp:admin`)

관리자 API는 PC 웹의 관리자 콘솔에서만 쓰고, 운영 네트워크에서만 접근할 수 있게 한다(NFR-OPS-02). 쓰기 요청에는 `reason`이 필수다.

```
GET /admin       → fp:report-cases, fp:moderation-actions, fp:member-lookup, fp:doodle-lookup 링크
```

| rel | 메서드 | URL | 설명 |
|-----|:------:|-----|------|
| `fp:report-cases` | GET | `/admin/report-cases{?status,targetType}` | 신고 케이스 컬렉션(신고 수가 많은 순) |
| `self` | GET | `/admin/report-cases/{guid}` | 케이스 상세: 대상 스냅샷, 신고 목록, 이전 조치 이력 |
| `fp:assign` | POST | `/admin/report-cases/{guid}/assign` | 담당자 지정. OPEN일 때만 |
| `fp:resolve` | POST | `/admin/report-cases/{guid}/resolve` | `{ "action": "HIDE" \| "DELETE" \| "WARN" \| "LOCK_MEMBER", "reason": "...", "lockUntil": null }`. IN_REVIEW일 때만 |
| `fp:dismiss` | POST | `/admin/report-cases/{guid}/dismiss` | `{ "reason": "..." }`. 닫히지 않았을 때만 |
| `fp:moderation-actions` | GET / POST | `/admin/moderation-actions{?targetGuid}` | 조치 이력(감사 로그) / 신고 없이 직접 조치 |
| `fp:doodle-lookup` | GET | `/admin/doodles/{guid}` | 현장 제약 없이 열람. 열람 사실을 감사 로그에 남긴다 |
| `fp:member-lookup` | GET | `/admin/members/{guid}` | 회원 상세(잠금 이력, 신고받은 이력, 위치 SUSPICIOUS 횟수). `fp:lock` 또는 `fp:unlock` 링크 포함 |

- 케이스의 상태에 따라 `fp:assign`, `fp:resolve`, `fp:dismiss` 중 할 수 있는 것만 링크로 준다. 관리자 콘솔은 상태 전이 규칙을 몰라도 된다(moderation-domain §4.1).

---

## 12. 공유 링크와 앱 연결 🔓

### 12.1 공유 정보 (`fp:share`)
```
GET /doodles/{guid}/share
```
```json
{
  "shareUrl": "https://<domain>/d/0193...",
  "_links": { "self": { "href": "…/doodles/0193.../share" }, "fp:preview": { "href": "…/share/doodles/0193..." } }
}
```

### 12.2 공유 미리보기 (웹 공유 페이지용)
```
GET /share/doodles/{guid}
```
```json
{
  "writerHandle": "doodler",
  "areaName": "서울 종로구",
  "thumbnailUrl": "https://cdn/.../blur.webp",
  "counts": { "likes": 12, "visited": 5 },
  "createdAt": "2026-11-29T10:30:00Z",
  "_links": {
    "self": { "href": "…/share/doodles/0193..." },
    "fp:open-in-app": { "href": "https://<domain>/d/0193..." },
    "fp:entry": { "href": "…/api/v1" }
  }
}
```
- PUBLIC이고 ACTIVE인 Doodle만 응답한다. 그 밖에는 404이고, 웹 공유 페이지는 존재를 드러내지 않는 일반 안내를 보여 준다(FR-PLAT-05).
- **개인화하지 않는다**(인증·위치 무시). 그래서 CDN에 캐시할 수 있고(`Cache-Control: public, max-age=300`), 웹 서버가 Open Graph 메타 태그를 만들 때도 쓴다.
- 좌표를 주지 않고 `areaName`(행정구역 수준)만 준다. 공유 링크는 누구에게나 퍼질 수 있기 때문이다.
- `fp:open-in-app`의 URL은 공유 URL과 같다. 앱이 설치되어 있으면 Universal Links/App Links로 앱이 열리고, 없으면 웹 공유 페이지가 열린다. 도메인에 `/.well-known/apple-app-site-association`과 `/.well-known/assetlinks.json`을 배포해야 한다.

---

## 부록 A. 요청 한도

| 대상 | 한도 | 정책 |
|------|------|------|
| 회원 | 분당 120회 | POL-RATE-01 |
| 비회원 | IP와 `X-Device-Id` 단위로 분당 30회 | POL-RATE-02 |
| 작성 계열 | 도메인 규칙을 따른다 | POL-SPAM-* |

응답 헤더: `RateLimit-Limit`, `RateLimit-Remaining`, `RateLimit-Reset`(IETF draft 표준 이름)

## 부록 B. 구현 메모 (비규범)

- **의존성**: `spring-boot-starter-hateoas`는 `spring-boot-starter-web`(Spring MVC)을 끌어온다. WebFlux와 함께 클래스패스에 있으면 Boot가 서블릿 MVC로 기동한다. 그래서 `org.springframework.hateoas:spring-hateoas`만 추가하고, 링크는 `WebFluxLinkBuilder`로 만든다. 구현을 시작할 때 실제 의존성 트리를 확인한다.
- **링크 판정 위치**: "어떤 링크를 줄지"는 도메인 정책(`DoodleAccessPolicy` 등)의 판정 결과를 그대로 쓰고, 표현 계층(RepresentationModelAssembler)에서 링크로 바꾼다. 어셈블러 안에서 권한을 다시 계산하지 않는다. 판정이 두 곳에 생기면 링크와 실제 허용 여부가 어긋난다.
- **링크 계약 테스트**: 상황별 링크 차이(§5.2 표)는 API 계약 테스트로 고정한다. 링크가 사라지는 변경은 하위 호환이 깨지는 변경으로 본다.
- **절대 URL**: 프록시 뒤에서는 `server.forward-headers-strategy=framework`로 `X-Forwarded-*`를 반영한다.
- **오류**: Spring 6의 `ProblemDetail`을 쓰고, 링크가 필요한 오류는 확장 속성으로 `_links`를 넣는다.

## 부록 C. 버전별 변경

| v0 | v1.0 | v1.1 (HATEOAS) |
|----|------|----------------|
| `{ success, data, error }` | `{ data }` / `{ error }` | HAL 리소스 그대로 / `application/problem+json` |
| URL을 문서에서 보고 하드코딩 | 같음 | 진입점 하나와 링크 따라가기 |
| `page, size, totalElements` | `page.nextCursor` | `_links.next` |
| — | `openable: true/false` | `fp:detail` 링크가 있는지 |
| — | 권한 규칙을 클라이언트도 알아야 함 | 행위 링크가 있는지로 판단 |
| — | `If-Match: {version}` → 409 | `ETag` / `If-Match` → 412 |
| — | 댓글 작성 본문의 `parentGuid` | 답글 전용 링크 `fp:reply` |
| `/posts/*` (title, content) | `/doodles/*` (pages + textLayers) | 같음 |
| `DELETE /admin/posts/{id}`(본문 있음) | `POST /admin/moderation-actions` | 케이스 상태에 따른 링크 |
| — | — | `X-Platform`, `APP_REQUIRED`, 공유 링크(§12), 웹 쿠키 인증 |
