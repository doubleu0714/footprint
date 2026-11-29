# 도메인 스펙
## 모듈
domain:comment-domain
## Domain Model
| Bounded Context | Name    | Type   | Aggregate Root? | Description            |
|-----------------|---------|--------|-----------------|------------------------|
| Comment         | Comment | Entity | Y               | 사용자가 특정 Doodle에 남기는 댓글 |
| Content         | Media   | VO     | N               | 사용자의 컨텐츠에 이미지나 영상 정보   |
## Domain Model Specification
| Name    | Property   | Max Length | Type        | Description             |
|---------|------------|------------|-------------|-------------------------|
| Content | guid       | 40         | String      | 고유아이디                   |
| Content | writerGuid | 40         | String      | 작성자 고유 아이디              |
| Content | message    | 1000       | String      | 작성 글                    |
| Content | medias     | 5          | List<Media> | 작성 글에 포함된 이미지 혹은 동영상 링크 |
| Content | latitude   |            | Double      | 작성 위치의 위도               |
| Content | longitude  |            | Double      | 작성 위치의 경도               |
| Content | timezone   | 30         | String      | 작성 위치의 타임존              |
| Content | wroteAt    |            | Timestamp   | 작성 위치기반의 작성일            |
| Media   | type       |            | Enum        | Image, Video            |
| Media   | link       | 500        | String      | 미디어 링크                  |
| Media   | size       |            | Double      | 미디어 크기                  |
| Media   | length     |            | Int         | 미디어 재생시간                |
## 도메인 기능정의
- 사용자는 특정 위치에서 글을 작성할 수 있다.
  - 글에는 미디어가 있을수도 있고 없을 수 도 있다.
- 사용자는 본인 글만 수정하거나 삭제할 수 있다.
  - 단, 위도, 경도, 타임존, 작성일시는 수정할 수 없다.
