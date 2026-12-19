# ScreenTranslator (ML Kit On-Device)

API 키 없이 100% 무료로 동작하는 Android 화면 번역 앱 프로젝트입니다.
`MediaProjection` + `Google ML Kit (OCR + On-Device Translation)` 기반으로 동작합니다.

## 주요 기능
- **플로팅 버튼 드래그 이동** 및 화면 가장자리 자동 붙기(Edge Snap)
- **짧게 탭:** 전체 화면 OCR 및 번역 후 원문 위치에 오버레이 표시
- **길게 누르기(롱클릭):** 드래그로 원하는 영역만 지정해 부분 번역
- **번역 오버레이 터치:** 번역 결과 닫기
- **번역 박스 스타일 커스터마이징:** 글자 색상, 배경 색상·불투명도, 테두리(Border) 색상·불투명도·두께 및 좌우/상하 패딩 설정 (패딩·테두리는 원문 바깥쪽으로 확장되어 좌표 불변) 및 실시간 미리보기 (실행 중인 서비스에도 즉시 반영)
- **지원 언어:** 영어 / 일본어 / 중국어 → 한국어 (또는 영어)
- **완전 무료 / 오프라인:** 최초 1회 언어 모델(약 30MB) 다운로드 후 오프라인 동작

## GitHub Actions로 APK 빌드하는 방법 (Android Studio 불필요)
1. 이 압축 파일의 내용을 GitHub 새 저장소(Repository)에 업로드(Push)합니다.
2. GitHub 저장소 상단의 **Actions** 탭으로 이동합니다.
3. `Build Android Debug APK` 워크플로우가 완료되면(약 2~3분 소요), 하단 **Artifacts**에서 `ScreenTranslator-debug-apk`를 다운로드합니다.
4. 압축을 풀고 `app-debug.apk`를 스마트폰으로 옮겨 설치합니다.

## 로컬 빌드 방법
Android Studio에서 프로젝트를 열거나 터미널에서 아래 명령을 실행합니다.
```bash
gradle assembleDebug
```
생성된 APK 경로: `app/build/outputs/apk/debug/app-debug.apk`
