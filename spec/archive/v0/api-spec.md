# API 명세서

## 개요
Footprint 서비스의 RESTful API 명세서입니다.

### Base URL
```
http://localhost:8080/api/v1
```

### 공통 응답 형식
```json
{
  "success": true,
  "data": {},
  "error": {
    "code": "ERROR_CODE",
    "message": "에러 메시지"
  }
}
```

### 공통 에러 코드
| HTTP Status | Error Code | 설명 |
|------------|-----------|------|
| 400 | INVALID_REQUEST | 잘못된 요청 |
| 401 | UNAUTHORIZED | 인증 필요 |
| 403 | FORBIDDEN | 권한 없음 |
| 404 | NOT_FOUND | 리소스를 찾을 수 없음 |
| 500 | INTERNAL_SERVER_ERROR | 서버 내부 오류 |

---

## 1. 인증 API

### 1.1 OAuth 로그인/가입
비회원이 OAuth를 통해 로그인하거나 회원가입합니다.

**Endpoint**
```
POST /auth/oauth/{provider}
```

**Path Parameters**
| Name | Type | Required | Description |
|------|------|----------|-------------|
| provider | string | Yes | OAuth 제공자 (google, kakao, naver) |

**Request Body**
```json
{
  "code": "authorization_code",
  "redirectUri": "http://localhost:3000/oauth/callback"
}
```

**Response (200 OK)**
```json
{
  "success": true,
  "data": {
    "accessToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
    "refreshToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
    "user": {
      "id": "user_123",
      "email": "user@example.com",
      "nickname": "사용자",
      "profileImage": "https://example.com/profile.jpg"
    }
  }
}
```

**Error Response**
- `400 INVALID_OAUTH_CODE`: 유효하지 않은 인증 코드
- `400 UNSUPPORTED_PROVIDER`: 지원하지 않는 OAuth 제공자

---

### 1.2 로그아웃
로그인된 사용자의 세션을 종료합니다.

**Endpoint**
```
POST /auth/logout
```

**Headers**
```
Authorization: Bearer {accessToken}
```

**Response (200 OK)**
```json
{
  "success": true,
  "data": null
}
```

---

## 2. 글(Posts) API

### 2.1 공개 글 목록 조회
위치 기반으로 공개 상태의 글 목록을 조회합니다. (비회원/회원 모두 가능)

**Endpoint**
```
GET /posts
```

**Query Parameters**
| Name | Type | Required | Description |
|------|------|----------|-------------|
| latitude | number | Yes | 조회 위치의 위도 (-90 ~ 90) |
| longitude | number | Yes | 조회 위치의 경도 (-180 ~ 180) |
| radius | number | No | 검색 반경(미터), 기본값: 1000 |
| page | number | No | 페이지 번호, 기본값: 0 |
| size | number | No | 페이지 크기, 기본값: 20 |

**Request Example**
```
GET /posts?latitude=37.5665&longitude=126.9780&radius=5000&page=0&size=20
```

**Response (200 OK)**
```json
{
  "success": true,
  "data": {
    "content": [
      {
        "id": "post_123",
        "title": "서울 여행 후기",
        "content": "정말 좋았어요!",
        "location": {
          "latitude": 37.5665,
          "longitude": 126.9780,
          "address": "서울특별시 중구 세종대로 110"
        },
        "distance": 150.5,
        "author": {
          "id": "user_456",
          "nickname": "여행러버"
        },
        "visibility": "PUBLIC",
        "createdAt": "2026-02-10T10:30:00Z",
        "updatedAt": "2026-02-10T10:30:00Z"
      }
    ],
    "page": 0,
    "size": 20,
    "totalElements": 100,
    "totalPages": 5
  }
}
```

**Field Description**
- `distance`: 조회 위치로부터의 거리(미터)
- `visibility`: 공개 상태 (PUBLIC, PRIVATE)

**Error Response**
- `400 INVALID_COORDINATES`: 유효하지 않은 좌표값

---

### 2.2 내 글 목록 조회
로그인한 회원 본인의 모든 글을 조회합니다.

**Endpoint**
```
GET /posts/my
```

**Headers**
```
Authorization: Bearer {accessToken}
```

**Query Parameters**
| Name | Type | Required | Description |
|------|------|----------|-------------|
| page | number | No | 페이지 번호, 기본값: 0 |
| size | number | No | 페이지 크기, 기본값: 20 |
| visibility | string | No | 공개상태 필터 (PUBLIC, PRIVATE) |

**Response (200 OK)**
```json
{
  "success": true,
  "data": {
    "content": [
      {
        "id": "post_123",
        "title": "나만의 장소",
        "content": "비공개 메모",
        "location": {
          "latitude": 37.5665,
          "longitude": 126.9780,
          "address": "서울특별시 중구 세종대로 110"
        },
        "visibility": "PRIVATE",
        "createdAt": "2026-02-10T10:30:00Z",
        "updatedAt": "2026-02-10T10:30:00Z"
      }
    ],
    "page": 0,
    "size": 20,
    "totalElements": 50,
    "totalPages": 3
  }
}
```

**Error Response**
- `401 UNAUTHORIZED`: 인증 필요

---

### 2.3 글 상세 조회
특정 글의 상세 정보를 조회합니다.

**Endpoint**
```
GET /posts/{postId}
```

**Headers** (비공개 글 조회 시 필요)
```
Authorization: Bearer {accessToken}
```

**Path Parameters**
| Name | Type | Required | Description |
|------|------|----------|-------------|
| postId | string | Yes | 글 ID |

**Response (200 OK)**
```json
{
  "success": true,
  "data": {
    "id": "post_123",
    "title": "서울 여행 후기",
    "content": "정말 좋았어요! 다음에 또 방문하고 싶습니다.",
    "location": {
      "latitude": 37.5665,
      "longitude": 126.9780,
      "address": "서울특별시 중구 세종대로 110"
    },
    "author": {
      "id": "user_456",
      "nickname": "여행러버",
      "profileImage": "https://example.com/profile.jpg"
    },
    "visibility": "PUBLIC",
    "createdAt": "2026-02-10T10:30:00Z",
    "updatedAt": "2026-02-10T10:30:00Z"
  }
}
```

**Error Response**
- `404 NOT_FOUND`: 글을 찾을 수 없음
- `403 FORBIDDEN`: 비공개 글에 접근 권한 없음

---

### 2.4 글 등록
회원이 새로운 글을 등록합니다.

**Endpoint**
```
POST /posts
```

**Headers**
```
Authorization: Bearer {accessToken}
```

**Request Body**
```json
{
  "title": "서울 여행 후기",
  "content": "정말 좋았어요!",
  "location": {
    "latitude": 37.5665,
    "longitude": 126.9780,
    "address": "서울특별시 중구 세종대로 110"
  },
  "visibility": "PUBLIC"
}
```

**Field Validation**
| Field | Type | Required | Constraints |
|-------|------|----------|-------------|
| title | string | Yes | 1~100자 |
| content | string | Yes | 1~5000자 |
| location.latitude | number | Yes | -90 ~ 90 |
| location.longitude | number | Yes | -180 ~ 180 |
| location.address | string | No | 최대 200자 |
| visibility | string | Yes | PUBLIC 또는 PRIVATE |

**Response (201 Created)**
```json
{
  "success": true,
  "data": {
    "id": "post_123",
    "title": "서울 여행 후기",
    "content": "정말 좋았어요!",
    "location": {
      "latitude": 37.5665,
      "longitude": 126.9780,
      "address": "서울특별시 중구 세종대로 110"
    },
    "visibility": "PUBLIC",
    "createdAt": "2026-02-10T10:30:00Z",
    "updatedAt": "2026-02-10T10:30:00Z"
  }
}
```

**Error Response**
- `401 UNAUTHORIZED`: 인증 필요
- `400 INVALID_REQUEST`: 유효성 검증 실패

---

### 2.5 글 수정
회원이 본인의 글을 수정합니다. (위치는 수정 불가)

**Endpoint**
```
PUT /posts/{postId}
```

**Headers**
```
Authorization: Bearer {accessToken}
```

**Path Parameters**
| Name | Type | Required | Description |
|------|------|----------|-------------|
| postId | string | Yes | 글 ID |

**Request Body**
```json
{
  "title": "수정된 제목",
  "content": "수정된 내용",
  "visibility": "PRIVATE"
}
```

**Field Validation**
| Field | Type | Required | Constraints |
|-------|------|----------|-------------|
| title | string | No | 1~100자 |
| content | string | No | 1~5000자 |
| visibility | string | No | PUBLIC 또는 PRIVATE |

**Response (200 OK)**
```json
{
  "success": true,
  "data": {
    "id": "post_123",
    "title": "수정된 제목",
    "content": "수정된 내용",
    "location": {
      "latitude": 37.5665,
      "longitude": 126.9780,
      "address": "서울특별시 중구 세종대로 110"
    },
    "visibility": "PRIVATE",
    "createdAt": "2026-02-10T10:30:00Z",
    "updatedAt": "2026-02-10T11:00:00Z"
  }
}
```

**Error Response**
- `401 UNAUTHORIZED`: 인증 필요
- `403 FORBIDDEN`: 본인의 글이 아님
- `404 NOT_FOUND`: 글을 찾을 수 없음
- `400 INVALID_REQUEST`: 유효성 검증 실패

---

### 2.6 글 삭제
회원이 본인의 글을 삭제합니다.

**Endpoint**
```
DELETE /posts/{postId}
```

**Headers**
```
Authorization: Bearer {accessToken}
```

**Path Parameters**
| Name | Type | Required | Description |
|------|------|----------|-------------|
| postId | string | Yes | 글 ID |

**Response (204 No Content)**
```json
{
  "success": true,
  "data": null
}
```

**Error Response**
- `401 UNAUTHORIZED`: 인증 필요
- `403 FORBIDDEN`: 본인의 글이 아님
- `404 NOT_FOUND`: 글을 찾을 수 없음

---

## 3. 관리자 API

### 3.1 사용자 잠김 처리
관리자가 특정 사용자를 잠금 처리합니다.

**Endpoint**
```
PUT /admin/users/{userId}/lock
```

**Headers**
```
Authorization: Bearer {adminAccessToken}
```

**Path Parameters**
| Name | Type | Required | Description |
|------|------|----------|-------------|
| userId | string | Yes | 사용자 ID |

**Request Body**
```json
{
  "reason": "스팸 행위",
  "lockUntil": "2026-03-10T00:00:00Z"
}
```

**Response (200 OK)**
```json
{
  "success": true,
  "data": {
    "userId": "user_123",
    "locked": true,
    "reason": "스팸 행위",
    "lockUntil": "2026-03-10T00:00:00Z",
    "lockedAt": "2026-02-10T12:00:00Z"
  }
}
```

**Error Response**
- `401 UNAUTHORIZED`: 인증 필요
- `403 FORBIDDEN`: 관리자 권한 없음
- `404 NOT_FOUND`: 사용자를 찾을 수 없음

---

### 3.2 글 삭제 (관리자)
관리자가 모든 사용자의 글을 삭제할 수 있습니다.

**Endpoint**
```
DELETE /admin/posts/{postId}
```

**Headers**
```
Authorization: Bearer {adminAccessToken}
```

**Path Parameters**
| Name | Type | Required | Description |
|------|------|----------|-------------|
| postId | string | Yes | 글 ID |

**Request Body**
```json
{
  "reason": "부적절한 콘텐츠"
}
```

**Response (204 No Content)**
```json
{
  "success": true,
  "data": null
}
```

**Error Response**
- `401 UNAUTHORIZED`: 인증 필요
- `403 FORBIDDEN`: 관리자 권한 없음
- `404 NOT_FOUND`: 글을 찾을 수 없음

---

## 부록

### A. 데이터 모델

#### User
```typescript
{
  id: string
  email: string
  nickname: string
  profileImage?: string
  role: "USER" | "ADMIN"
  locked: boolean
  lockReason?: string
  lockUntil?: string
  createdAt: string
  updatedAt: string
}
```

#### Post
```typescript
{
  id: string
  title: string
  content: string
  location: {
    latitude: number
    longitude: number
    address?: string
  }
  visibility: "PUBLIC" | "PRIVATE"
  authorId: string
  createdAt: string
  updatedAt: string
}
```

### B. 인증 방식
- JWT (JSON Web Token) 기반 인증
- Access Token: 1시간 유효
- Refresh Token: 2주 유효
- Authorization 헤더: `Bearer {token}`

### C. Rate Limiting
- 인증된 사용자: 1000 requests/hour
- 비인증 사용자: 100 requests/hour
- 초과 시 `429 Too Many Requests` 응답
