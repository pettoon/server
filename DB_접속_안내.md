# PETTOON 개발 DB 접속 안내

개발서버 PostgreSQL(AWS RDS) 접속 방법입니다. 개발용 DB이며 운영 데이터가 아닙니다.

> **비밀번호는 이 문서에 없습니다.** 관리자에게 별도로 안전한 방식으로 전달받으세요. 이 문서에도, Git 저장소에도 비밀번호를 적지 마세요.

## 1. 접속 정보

| 항목 | 값 |
|---|---|
| 서비스 | AWS RDS for PostgreSQL |
| 리전 | 시드니 (`ap-southeast-2`) |
| Host | `pettoon-dev-db.cn4o646i4x2n.ap-southeast-2.rds.amazonaws.com` |
| Port | `5432` |
| Database | `pettoon` |
| Username | 관리자에게 전달받은 본인 계정 |
| Password | 관리자에게 전달받은 비밀번호 |
| SSL | 필수 (`require` 이상) |

## 2. 접속 전 준비

DB는 허용된 IP에서만 접속됩니다. 아래 순서를 지켜 주세요.

1. 본인 PC에서 **공인 IP**를 확인합니다.
   ```bash
   curl https://checkip.amazonaws.com
   ```
   - `ipconfig`로 보이는 `192.168.x.x`는 사설 IP라 쓸 수 없습니다.
   - 접속에 쓸 네트워크(집, 사무실 등)에서 확인하세요. VPN을 켜면 다른 IP가 나옵니다.
2. 확인한 IP를 관리자에게 전달합니다. 관리자가 보안그룹에 `내IP/32`로 등록합니다.
3. 등록 완료 안내를 받은 뒤 접속을 시도합니다.

## 3. DBeaver로 접속

1. 새 연결 → **PostgreSQL**을 선택합니다.
2. **Main** 탭에 입력합니다.

   | 항목 | 값 |
   |---|---|
   | Host | 위 접속 정보의 Host |
   | Port | `5432` |
   | Database | `pettoon` |
   | Username | 본인 계정 |
   | Password | 전달받은 비밀번호 |

3. **Test Connection**에서 성공하면 **완료**를 누릅니다.
4. 공용 PC라면 **Save password** 체크를 끄세요.

## 4. psql로 접속

```bash
psql "host=pettoon-dev-db.cn4o646i4x2n.ap-southeast-2.rds.amazonaws.com port=5432 dbname=pettoon user=본인계정 sslmode=require"
```

- 실행하면 비밀번호를 물어봅니다. 화면에 입력이 보이지 않는 것이 정상입니다.
- 서버 신원까지 검증하려면 `sslmode=verify-full`과 인증서가 필요합니다. (선택)
  ```bash
  curl.exe -o global-bundle.pem https://truststore.pki.rds.amazonaws.com/global/global-bundle.pem
  ```
  PowerShell에서는 `curl`이 다른 명령이라 `curl.exe`로 입력합니다. 인증서는 공개 파일이라 비밀이 아닙니다.

## 5. 내 PC에서 앱을 실행할 때 이 DB에 접속하기

앱은 프로파일로 접속 대상을 정합니다. 프로파일을 지정하지 않으면 `local`로 실행됩니다.

| 프로파일 | 접속 대상 | 설정 |
|---|---|---|
| `local` (기본값) | **이 개발 DB(RDS)** | `application-local.yaml` (Git에 포함). 공유 개발 DB 계정이 파일에 들어 있음 |
| `dev` | 개발서버에서 쓰는 RDS | `application-dev.yaml` (Git에 포함). 접속 정보는 서버 환경변수 |
| (테스트) | 항상 인메모리 H2 | 자동. 테스트는 공유 DB를 건드리지 않습니다. |

**저장소를 받은 뒤 할 일**

1. 내 공인 IP를 관리자에게 전달해서 보안그룹에 등록받습니다. (위 2번) **이 단계가 없으면 접속되지 않습니다.**
2. 앱을 실행합니다. 계정 정보는 `application-local.yaml`에 이미 들어 있어서 따로 설정할 것이 없습니다.

개인 계정으로 실행하고 싶다면 파일을 고치지 말고, 시스템 환경변수나 IntelliJ 실행 설정의 Environment variables에 아래 두 값을 지정하세요. 환경변수가 파일 값보다 우선합니다.

```
SPRING_DATASOURCE_USERNAME=<본인 계정>
SPRING_DATASOURCE_PASSWORD=<본인 비밀번호>
```

**주의**

- `application-local.yaml`에는 **공유 개발 DB 전용 계정**만 들어 있어야 합니다. 마스터 계정이나 개발서버 앱 계정을 넣지 마세요. 이 파일은 Git 기록에 남으므로, 다른 서비스와 같은 비밀번호를 쓰지 마세요.
- 이 파일의 비밀번호를 바꿀 때는 DB 계정의 비밀번호도 함께 바꾸고 팀에 알려야 합니다. 프로젝트가 끝나면 비밀번호를 바꾸세요.
- 계정 정보가 맞지 않으면 `password authentication failed` 오류가 납니다. `<DB 계정 입력>` 같은 자리 표시 문구가 그대로 남아 있지 않은지 확인하세요.
- 로컬 설정은 `ddl-auto: none`입니다. 앱이 공유 DB의 테이블을 만들거나 지우지 않습니다. `create`, `create-drop`, `update`로 바꾸지 마세요.
- **공유 DB입니다.** 로컬에서 실행해도 팀원과 같은 데이터를 봅니다. 데이터를 지우거나 바꾸는 테스트는 신중히 하세요.
- 내 IP가 보안그룹에 등록되어 있어야 접속됩니다. (위 2번)

## 6. 주의사항

- **관리자(마스터) 계정은 공유하지 않습니다.** 개발자에게는 조회용이나 개인 계정을 줍니다.
- 테이블 구조 변경은 **Flyway 마이그레이션**으로만 합니다. DBeaver에서 직접 `CREATE TABLE`이나 `ALTER TABLE`을 하지 마세요.
- 개발 DB라도 **실제 사용자 개인정보는 넣지 않습니다.**
- 개발서버(`dev` 프로파일)의 DB 계정도 `application-dev.yaml`에 들어 있습니다. 서버에서 환경변수(`SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`)를 지정하면 파일 값보다 우선합니다.
- 공인 IP가 바뀌면(공유기 재부팅, 네트워크 변경) 접속이 막힙니다. 새 IP를 관리자에게 다시 전달하세요.
- 팀을 떠나는 사람은 계정과 보안그룹 IP를 삭제합니다.

## 7. 문제 해결

| 증상 | 원인과 해결 |
|---|---|
| 연결이 오래 걸리다가 시간 초과 | 내 공인 IP가 보안그룹에 없거나 IP가 바뀐 경우입니다. 현재 IP를 다시 확인해서 관리자에게 전달하세요. |
| `password authentication failed` | 계정 이름이나 비밀번호가 틀렸습니다. 대소문자와 공백을 확인하세요. |
| `database "..." does not exist` | Database 칸에 DB 이름이 아닌 다른 값(예: 서버 식별자)을 넣은 경우입니다. `pettoon`을 입력하세요. |
| SSL 관련 오류 | `sslmode=require`를 쓰고 있는지 확인하세요. DBeaver는 SSL 탭에서 SSL 사용을 켭니다. |
| `psql` 명령을 찾을 수 없음 | PostgreSQL 클라이언트 도구가 설치되지 않았습니다. DBeaver를 쓰거나 클라이언트를 설치하세요. |
