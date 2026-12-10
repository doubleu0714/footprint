# 결정 기록 · 미결 사항 · 코드-스펙 차이

## 1. 결정 기록 (ADR 요약)

| ID | 날짜 | 결정 | 근거 | 결정자 |
|----|------|------|------|--------|
| D-01 | 2026-11-29 | 표준 용어를 **Doodle**로 통일한다(Content, Post 폐기) | PRD의 도메인 언어를 우선한다 | 사용자 |
| D-02 | 2026-11-29 | Comment를 **별도 애그리거트**로 분리한다. 답글은 `parentGuid`로 표현한다(깊이 1) | 애그리거트가 한없이 커지는 문제와 동시 수정 충돌을 피한다 | 사용자 |
| D-03 | 2026-11-29 | 조회는 **현재 위치 근처만** 허용한다. 목록은 미리보기, 상세는 열람 반경 안에서만 연다 | 서비스의 핵심 가치(현장성) | 사용자 |
| D-04 | 2026-11-29 | Doodle은 **배경 미디어 위에 텍스트 레이어를 얹는** 구조로 만든다 | "오프라인 낙서처럼" 요구 | 사용자 |
| D-05 | 2026-11-29 | 반응, 팔로우, 차단/뮤트, 지정 수신자, 발자국 지도, 히트맵, 장소 태깅, 위치 검증, 도배 방지, 위치 퍼징을 채택한다 | 기능 후보 중 선택 | 사용자 |
| D-06 | 2026-11-29 | 텍스트 레이어는 구조화해서 저장한다(이미지로 굽지 않는다) | 수정, 멘션, 검토, 접근성 | 제안 |
| D-07 | 2026-11-29 | 작성 위치는 애플리케이션 수준에서 암호화하지 않는다(저장소 암호화 + 접근 통제) | 공간 인덱스와 함께 쓸 수 없다 | 제안 |
| D-08 | 2026-11-29 | 퍼징은 무작위 오프셋이 아니라 고정 격자로 한다 | 여러 번 관찰하면 평균이 실제 위치로 수렴하는 문제를 막는다 | 제안 |
| D-09 | 2026-11-29 | 목록 API는 커서 페이지네이션을 쓴다 | 거리순 OFFSET/COUNT 비용, 항목 중복·누락 | 제안 |
| D-10 | 2026-11-29 | Mention VO는 공유 커널로 빼지 않고 doodle과 comment 컨텍스트에 각각 둔다(OI-C04 해소) | 필드 2개짜리 VO 때문에 두 컨텍스트를 묶는 비용이 중복 비용보다 크다. 세 번째 사용처가 생기면 다시 검토한다 | 구현 |
| D-11 | 2026-11-29 | 정책 수치는 일단 도메인 상수(`DoodlePolicy`, `CommentPolicy`)로 둔다 | 런타임 설정은 애플리케이션 계층을 만들 때 주입 방식으로 바꾼다 | 구현 |
| D-12 | 2026-11-29 (2026-12-06 수정) | guid는 당분간 UUID v4(`UUID.randomUUID`)로 만든다. **생성은 애플리케이션 계층의 `GuidGenerator`(`UuidV4GuidGenerator`)가 하고, 도메인은 `CreateCommand.guid`로 받는다**(OI-C17) | JDK 21에는 v7 생성기가 없다. 외부 라이브러리를 도입할 때 `GuidGenerator` 구현만 v7로 바꾼다(glossary 권장안) | 구현 |
| D-13 | 2026-11-29 | 플랫폼은 앱(iOS·Android), 모바일 웹, PC 웹이다. PC 웹은 조회·관리 중심이다 | PC 위치는 정확도가 낮아 현장 판정이 불가능하다 | 사용자 |
| D-14 | 2026-11-29 | 모바일 웹은 현장 열람까지 허용하고, 작성과 다녀감은 앱에서만 한다 | 웹 위치는 위조 여부를 알 수 없다 | 사용자 |
| D-15 | 2026-11-29 | 앱을 먼저 출시하고 웹은 나중에 낸다. MVP 웹은 공유 페이지와 관리자 콘솔만 | 핵심 경험(촬영, GPS, 푸시)은 앱에서만 제대로 동작한다 | 사용자 |
| D-16 | 2026-11-29 | API에 HATEOAS를 적용한다. 형식은 HAL이고, "링크가 있다 = 지금 할 수 있다"는 원칙을 따른다 | 사용자 요청. 플랫폼·위치·권한에 따른 판정을 서버 한 곳에 모으고 세 클라이언트가 공유한다 | 사용자 |
| D-17 | 2026-11-29 (2026-12-06 확정) | 오류는 RFC 9457 `application/problem+json`으로 바꾸고, `{ data }` 감싸기를 없앤다 | HAL과 감싸기는 함께 쓰기 어렵다. 표준 형식이고 Spring 6(WebFlux 포함)이 `ProblemDetail`로 기본 지원한다 | 사용자 |
| D-18 | 2026-11-29 (2026-12-06 확정) | 웹 Refresh Token은 httpOnly 쿠키로만 다룬다. `X-CSRF-Token`은 **쿠키가 실리는 요청(`/auth/refresh`, `/auth/logout`)에만** 요구한다 | localStorage에 둔 토큰은 XSS로 탈취될 수 있다. 그 밖의 API는 `Authorization: Bearer` 헤더로 인증해 브라우저가 자동으로 붙이지 않으므로 CSRF 대상이 아니다 | 사용자 |

## 2. 미결 사항 (결정 필요)

| ID | 주제 | 선택지 | 제안 | 영향 문서 |
|----|------|--------|------|-----------|
| OI-01 | 성공 지표 목표치 | — | 베타 데이터로 정한다 | prd §2 |
| OI-02 | 출시 단계 구분 | 전부 MVP / 3단계 분할 | 3단계(prd §3) | 전체 |
| OI-03 | 만 14세 미만 가입 | 차단 / 법정대리인 동의 절차 | 차단. 법률 검토 필요 | prd FR-AUTH-07, member |
| OI-04 | 텍스트 없는 Doodle | 금지 / 허용 | 금지(낙서라는 정체성) | doodle INV-D02 |
| OI-05 | 갤러리 사진 업로드 | 카메라만 / 갤러리 허용 / 갤러리는 촬영 시각·위치 메타데이터 확인 후 허용 | **카메라만**. 갤러리를 허용하면 "그 자리에서 남긴다"는 의미가 약해진다 | prd FR-DOODLE-05 |
| OI-06 | 배경 미디어 수정 | 불가 / 허용 | 불가 | doodle INV-D05 |
| OI-07 | 방문한 Doodle 원격 재열람 | 허용 / 불가 / 기간 한정(예: 7일) | 허용. 다만 현장성이 약해지므로 기간 한정도 검토 | doodle §6.1, location §6 |
| OI-08 | 퍼징 기본값 | 꺼짐 / 켜짐 / 처음 한 번 묻기 | 처음 한 번 묻기 | prd FR-LOC-04 |
| OI-09 | 반응한 사람과 방문한 사람 공개 | 작성자에게만 / 모두에게 / 비공개 | 좋아요는 작성자에게만, 방문은 인원수만(방문 기록은 위치 정보다) | doodle §3.7, notification |
| OI-10 | 제재 이의 제기 | MVP 포함 / 이메일 대응 / 이후 단계 | MVP는 이메일 대응 | moderation |
| OI-11 | 공간 인덱스 방식 | MySQL SPATIAL / geohash 컬럼 / 외부 엔진 | MySQL 8 SPATIAL(SRID 4326). R2DBC 드라이버에서 POINT 타입 지원 여부를 먼저 검증해야 한다 | prd NFR-SCALE-02 |
| OI-12 | RPO/RTO 목표 | — | 1시간 / 4시간 | prd NFR-AVAIL-03 |
| OI-13 | 데이터 내려받기, 방문 기록 보관 기간 | 무기한 / 1년 | 1년이 지나면 자동 삭제를 검토 | prd NFR-PRIV-05~06 |
| OI-14 | 탈퇴 시 Doodle과 댓글 처리 | 전부 삭제 / 익명화 후 유지 | Doodle은 삭제, 댓글은 익명화 | member §5 |
| OI-15 | 장소 제공자 | Kakao Local / Google Places / 둘 다 | 국내는 Kakao. 캐시 정책은 약관을 확인해야 한다 | location §5 |
| OI-16 | 답글 알림을 Doodle 작성자에게도 보낼지 | 보낸다 / 보내지 않는다 | 보내지 않는다(알림 피로) | notification §4 |
| OI-17 | 프로필·장소 페이지에서 원격 미리보기 | 허용 / 불가 | 허용(블러 썸네일). 본문은 현장에서만 | api §4.7 |
| OI-19 | 숨김 처리된 Doodle을 작성자가 볼 수 있게 할지 | 404 유지 / 작성자에게는 사유와 함께 노출 | 작성자에게는 노출(제재 알림 FR-MOD-05와 연결) | doodle §6.1, api §4.2 |
| OI-18 | 비회원 상세 열람 | 허용 / 로그인 유도 | 허용(PRD v0 유지). 다만 비회원은 위치 이력 키가 기기 ID뿐이라 위조 판정이 약하다 | prd §4.2 |
| OI-20 | 클라이언트 기술 스택 | 네이티브(Swift/Kotlin) + Next.js / Flutter(앱·웹) / React Native + Next.js | 텍스트 레이어를 세 플랫폼에서 똑같이 렌더링해야 하므로(FR-PLAT-06), 렌더러 코드를 공유할 수 있는 스택이 유리하다. 카메라·위치 성능은 네이티브가 가장 좋다 | prd §1.3 |
| OI-21 | 손글씨 폰트 라이선스 | 상용 구매 / 오픈 폰트(OFL) / 자체 제작 | OFL 폰트로 시작. 웹 임베딩, 앱 내장, 서버 썸네일 렌더링이 모두 허용되는지 확인해야 한다 | prd FR-PLAT-06 |
| OI-22 | HAL-FORMS 도입 | HAL만 / 쓰기 행위에 HAL-FORMS `_templates`도 제공 | MVP는 HAL만. 입력 제약을 서버가 내려 주는 장점은 있지만 클라이언트 지원 라이브러리가 적다 | api §0.4 |
| OI-23 | 웹 방문의 다녀감 집계 | 제외 / 별도 표시 | 제외(location §2.2.1) | location §6 |
| OI-24 | 여러 기기 푸시 중복 | 모든 기기 / 최근 활동 기기 우선 | 최근 활동 기기 우선(10분 안에 활동한 기기로만) | notification §5.1 |
| OI-26 | ID value class를 컨텍스트 사이에 공유할지 | 컨텍스트마다 정의하고 경계에서 변환 / 공유 커널 모듈 | `MemberGuid`처럼 여러 컨텍스트가 쓰는 ID는 공유 커널로 빼는 것을 검토한다. D-10(Mention 중복 허용)과 기준이 다르다. ID는 의미가 모든 컨텍스트에서 같고 변하지 않기 때문이다 | 전체 |
| OI-27 | 웹 `csrfToken` 보관 위치 | 메모리 / JS가 읽을 수 있는 쿠키(double-submit) / 재발급 응답 대신 별도 발급 API | double-submit 쿠키(`fp_csrf`, HttpOnly 아님, SameSite=Lax). 메모리에만 두면 새로고침 뒤 재발급 요청에 넣을 값이 없어 매번 로그아웃된다 | api §0.3, prd NFR-SEC-06 |
| OI-25 | `X-Platform` 위조 대응 | 신뢰 / 앱 요청에 무결성 토큰 요구 | Phase 3에서 무결성 토큰 요구. 그 전에는 위치 신뢰도 판정에 기댄다 | api §0.2 |

## 3. 코드와 스펙의 차이

### 3.1 리팩터링 결과 (2026-11-29)

`domain:content-domain`을 지우고 `domain:doodle-domain`과 `domain:comment-domain`으로 다시 만들었다. 이전 소스는 [archive/v0/code/](archive/v0/code/)에 보관했다.

| ID | v0 코드 | 조치 | 상태 |
|----|---------|------|:----:|
| OI-C01 | 모듈 `content-domain`, 클래스 `Content` | `doodle-domain`, `Doodle` | ✅ |
| OI-C02 | Comment와 Reply가 Content 안에 있음 | `comment-domain`의 `Comment` 애그리거트, 답글은 `parentGuid` | ✅ |
| OI-C03 | `message` + `medias` | `pages: List<DoodlePage>`(배경 `Media` + `TextLayer`) | ✅ |
| OI-C04 | Mention 모델 없음 | 컨텍스트별 `Mention` VO(D-10) | ✅ |
| OI-C05 | `findNearby`가 애그리거트 Repository에 있음 | Repository에서 뺐다. Query Port는 애플리케이션 계층에서 만든다 | ✅ |
| OI-C06 | `delete(guid)` 하드 삭제 | 상태 전이(`delete`, `hide`, `restore`) | ✅ |
| OI-C07 | 이벤트를 아무도 발행하지 않음 | 애그리거트의 `events`에 쌓고 `withoutEvents()`로 비운다 | ✅ |
| OI-C08 | `version` 없음 | `version` 필드 추가. 증가는 저장소 어댑터가 맡는다 | ✅ |
| OI-C09 | 저장소에서 읽어 복원할 방법이 없음(생성자가 private) | `reconstitute(ReconstituteCommand)` 추가 | ✅ |

### 3.2 결함 수정 내역

모든 항목에 회귀 테스트를 두었다. 테스트 이름에 결함 ID를 붙였다. OI-B01과 OI-B05는 해당 검증 코드를 일부러 지웠을 때 테스트가 실패하는지(뮤테이션) 확인했다.

| ID | v0 문제 | 수정 | 회귀 테스트 |
|----|---------|------|-------------|
| OI-B01 | 수정 시 1,000자 미검사 | 수정할 때도 `validateContent` 실행 | `DoodleUpdateTextTest` |
| OI-B02 | `addMedia`가 5개 제한 미검사 | 페이지 추가·변경을 막았다(FR-EDIT-03). 생성 시 페이지 수 검사 | `DoodleCreateTest` |
| OI-B03 | Comment/Reply에 `writerGuid` 없음 | `writerGuid` 필수 | `CommentCreateTest` |
| OI-B04 | 댓글 길이 상한 없음 | 생성·수정 모두 `POL-CMT-01` 검사 | `CommentCreateTest`, `CommentEditTest` |
| OI-B05 | 작성자 확인 없음 | 모든 변경 Command에 `actorGuid`를 넣고 검사 | `DoodleUpdateTextTest`, `CommentEditTest` 외 |
| OI-B06 | 링크 기준 미디어 삭제 | 미디어 삭제 기능 자체를 없앴다(배경 수정 불가) | — |
| OI-B07 | 없는 대상을 지정해도 Success | 없는 페이지를 지정하면 Failure. 댓글은 별도 애그리거트라 저장소 조회가 없으면 404 | `DoodleUpdateTextTest` |
| OI-B08 | `ZonedDateTime` + `timezone` 중복, 클라이언트 시각 | `Instant`(서버 `now`) + IANA `zoneId` 검증 | `DoodleCreateTest` |
| OI-B09 | `size: Double` | `sizeBytes: Long`, `durationMs: Long` | `MediaTest` |
| OI-B10 | 같은 값으로 바꿔도 변경 처리 | 같은 값이면 자기 자신을 그대로 돌려준다(이벤트 없음) | `DoodleVisibilityTest`, `CommentEditTest` |
| OI-B11 | 테스트 없음 | 2026-11-29 106개 → 2026-12-06 129개(doodle 99, comment 26, 애플리케이션 4) | — |

### 3.3 남은 차이와 기타

- member, location, moderation, notification 도메인 모듈은 아직 없다(스펙만 있음).
- ~~플랫폼 규칙(INV-D08)이 코드에 없음 [OI-C10]~~ → 2026-12-06 구현. `Platform` enum, `Doodle.create`와 `Reaction.create`(VISITED)에서 검사
- ~~`DoodleCapabilityPolicy`가 없음 [OI-C11]~~ → 2026-12-06 구현(테스트 11개). 순수 함수이며 이벤트·I/O가 없다

### 3.3.1 스펙과 코드의 남은 차이 (2026-12-06 점검)

| ID | 스펙 | 코드 | 조치 |
|----|------|------|------|
| OI-C15 | api-spec §5.3: 작성할 때 `commentsEnabled`를 정할 수 있다 | `Doodle.CreateCommand`에 `commentsEnabled`가 없어 항상 true로 생성된다 | `CreateCommand`에 추가한다(기능 변경 커밋으로 처리) |
| OI-C16 | doodle-domain §6.1: 방문 기록 생성(Visit) | location-domain 모듈이 없어 Visit이 구현되지 않았다 | location 모듈을 만들 때 처리한다 |

### 3.4 프로젝트 규칙(`.claude/rules`, 2026-12-06 추가)과 기존 코드의 충돌

아래 항목은 **기능 변경과 섞지 않고 별도 리팩터링 커밋으로 처리한다**(kotlin-code 규칙 "리팩터링과 기능 변경을 같은 커밋에 섞지 않는다").

| ID | 규칙 | 현재 코드 | 조치 |
|----|------|-----------|------|
| OI-C12 | 엔터티는 이벤트를 만들거나 보관하지 않는다. 이벤트는 애플리케이션 서비스가 변경 전후 상태를 보고 만든다 | ~~`Reaction`이 `events`를 쌓고 `remove`가 이벤트를 돌려준다~~ → 2026-12-06 해소: `Reaction.events`를 없애고 `ReactionService`(루트 프로젝트 `application.reaction`)가 `ReactionAdded`/`ReactionRemoved`를 만들어 `DomainEventOutbox`에 기록한다. **남은 것**: `Doodle`, `Comment`가 아직 `events` 목록을 쌓는다 | 엔터티에서 `events`와 `withoutEvents()`를 뺀다. 변경 전후 상태로 이벤트를 만드는 순수 함수 `DoodleEvents.of(before, after)`와 `CommentEvents.of(before, after)`로 옮기고 단위 테스트한다. 스펙 §7도 고친다 |
| OI-C13 | 도메인에서 ID와 현재 시각을 생성하지 않는다(Command로 받는다) | ~~`Doodle.create`, `Comment.create`, `Reaction.create`가 `UUID.randomUUID()`를 호출한다~~ | ✅ 2026-12-06: 세 `CreateCommand`에 `guid`를 추가하고 공백을 검사한다. 도메인 모듈에 `UUID` 호출이 없다 |
| OI-C17 | 도메인 계층은 ID 생성(`UUID.randomUUID()`)을 호출하지 않는다(kotlin-code "액션 / 계산 분리") | **D-12와 충돌**: D-12는 "guid를 `UUID.randomUUID`로 만든다"고만 적고 어디서 만드는지 정하지 않아, 도메인 팩토리(`create`) 안에서 호출하는 구현이 나왔다 | ✅ 2026-12-06: UUID v4를 쓴다는 D-12의 결정은 그대로 두고 **생성 위치만** 애플리케이션 계층으로 옮겼다(`GuidGenerator`, `UuidV4GuidGenerator`). D-12 문구에 생성 위치를 적었다. v7로 바꿀 때도 도메인은 바뀌지 않는다 |
| OI-C14 | 의미 있는 기본형(ID 등)은 `@JvmInline value class`로 감싼다 | 모든 식별자가 `String`이다(`writerGuid`, `doodleGuid`, `recipientGuids` …) | `DoodleGuid`, `MemberGuid`, `CommentGuid`, `MediaGuid`, `PlaceGuid` 등을 도입한다. 컨텍스트 사이에 공유할 ID 타입은 D-10과 같은 기준으로 판단한다(OI-26) |
- `DoodleAccessPolicy`는 스펙대로 숨김·삭제 상태를 작성자에게도 404로 처리한다. 작성자가 자기 Doodle이 숨겨진 이유를 보려면 별도 조회가 필요하다 [OI-19].
- `mock-api-1` 모듈은 빌드 설정만 있고 소스가 없다. 용도를 정하거나 지운다.
- `.claude/skills/controller/SKILL.md`는 description이 `pre`뿐이고 내용이 비어 있다.
- 루트 애플리케이션에 `src/main/kotlin`(메인 클래스)이 없어 `./gradlew build`가 `:bootJar`에서 실패한다. `TestcontainersConfiguration`도 없다. CLAUDE.md의 설명과 맞지 않는다. 지금은 `./gradlew build -x bootJar`로 검증한다.
- 저장소가 Documents 폴더 동기화(iCloud 등) 대상이라 `build/` 안에 `* 2.kt` 같은 중복 파일이 생겨 컴파일이 깨진 적이 있다. 프로젝트를 동기화 대상 밖으로 옮기거나 `build/`를 동기화에서 제외하는 것을 권한다.
