
# PAWTORY (포토리) Server

> 반려견과 함께하는 소중한 일상을 AI 웹툰으로 기록하고, 추억을 공유하는 서비스

[![Google Play](https://img.shields.io/badge/Google%20Play-414141?style=for-the-badge&logo=googleplay&logoColor=white)](https://play.google.com/store/apps/details?id=io.github.pettoon.pawtory)

<br>


## ✨ 주요 기능

<p align="center">
  <img src="./README-images/onboarding1.png" width="16%" alt="온보딩 1"/>
  <img src="./README-images/onboarding2.png" width="16%" alt="온보딩 2"/>
  <img src="./README-images/onboarding3.png" width="16%" alt="온보딩 3"/>
  <img src="./README-images/onboarding4.png" width="16%" alt="온보딩 4"/>
  <img src="./README-images/login.png" width="16%" alt="로그인 화면"/>
  <img src="./README-images/home.png" width="16%" alt="홈 화면"/>
</p>

<img src="./README-images/feature1.jpg" width="100%"/>

- **AI 만화 생성**: 반려동물 사진 3장과 원하는 그림체를 선택해 3컷 만화를 만들어요.
- **만화 컷 수정**: 마음에 들지 않는 컷만 다시 생성하고 수정 전·후 결과를 비교해 선택할 수 있어요.
- **일상 기록**: 생성한 만화와 함께 일기를 작성하고 캘린더에서 날짜별 추억을 확인해요.
- **앨범 및 즐겨찾기**: 소중한 만화를 앨범에 모아 관리하고 다시 감상할 수 있어요.
- **커뮤니티**: 반려동물의 일상을 공유하고 좋아요, 댓글, 팔로우를 통해 다른 사용자와 소통해요.

<br>


## 🏗️ 시스템 아키텍처

<img src="./README-images/architecture.jpg" width="100%"/>

- Android 앱의 요청은 CloudFront를 거쳐 EC2에서 실행 중인 Spring Boot 서버로 전달돼요
- 서비스 데이터는 Amazon RDS for PostgreSQL에, 반려동물 사진과 AI 생성 만화는 S3에 저장하고 Presigned URL을 통해 업로드·조회해요
- develop 브랜치에 변경사항이 반영되면 GitHub Actions가 JAR 빌드 및 Release 생성을 진행하고, EC2에서 Pull 방식으로 자동 배포하며 실패 시 이전 버전으로 롤백해요

<br>

## 🛠️ 기술 스택

| 분류 | 기술 |
| :--- | :--- |
| Language | Java 17 |
| Framework | Spring Boot 4.1.1 |
| ORM | Spring Data JPA, Hibernate |
| Database | PostgreSQL, H2 |
| Migration | Flyway |
| Authentication | Spring Security, JWT, Kakao Login API |
| AI | OpenAI API |
| Push Notification | Firebase Cloud Messaging (FCM) |
| Infrastructure | AWS EC2, RDS, S3, CloudFront |
| CI/CD | GitHub Actions, GitHub Release, systemd |
| Build Tool | Gradle |
| API Documentation | Swagger (OpenAPI) |
| Test | JUnit 5, Mockito |
| Collaboration | GitHub, Notion |

<br>


## 🤖 AI 모델

| 용도 | 모델 | 설명 |
| :--- | :--- | :--- |
| 만화 이미지 생성 | `gpt-image-2.5-flare` | 반려동물 사진으로 3컷 만화를 만들고 컷을 수정해요 |
| 동물 사진 판별 | `gpt-6-luna` | 업로드한 사진이 동물 사진인지 확인해요 |
| 입력 내용 검사 | `omni-moderation-latest` | 상황 설명에 부적절한 내용이 있는지 검사해요 |

<br>
