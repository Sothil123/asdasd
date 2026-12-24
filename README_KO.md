# Deepslate Helper (Fabric client mod)

## 포함 기능
- F6: 보조 기능 켜기/끄기
- F7: 즉시 정지
- 조준점이 `minecraft:cobbled_deepslate` 블록을 가리킬 때만 일반 공격 입력을 유지
- 다른 블록이나 빈 공간을 바라보면 공격 입력을 유지하지 않음

## 대상 환경
- Minecraft Java 26.4.1
- Fabric Loader 0.20.1 이상
- Fabric API 0.170.1+26.4.1
- Java 25 이상

## 빌드
Gradle 9.8 및 Java 25 환경에서 프로젝트 폴더에서 실행:

```bash
gradle build
```

생성된 모드 파일은 `build/libs/` 안에 있습니다. `src` 폴더가 아니라 빌드된 `.jar`를 클라이언트의 `mods` 폴더에 넣으세요.

## 주의
이 프로젝트는 클라이언트의 일반 공격 입력을 자동으로 누르는 간단한 편의 기능입니다. 서버 규칙이나 보호 플러그인의 제한을 우회하지 않습니다. 서버에서 자동 입력이 금지되어 있으면 사용하지 마세요. 루나클라이언트가 외부 Fabric 모드 로딩을 지원하는 설치 구성인지도 먼저 확인해야 합니다.
