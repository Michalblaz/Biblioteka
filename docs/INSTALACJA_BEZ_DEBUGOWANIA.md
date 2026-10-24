# Instalowanie Biblioteki bez terminala

## Pobierz gotowe pliki z GitHub

1. Otwórz zakładkę **Actions** w repozytorium i wybierz workflow **Biblioteka — instalatory Windows i Android**.
2. Otwórz ostatnie **zielone wykonanie** lub kliknij **Run workflow → Run workflow**, by wygenerować paczki ręcznie.
3. Na dole wykonania, w sekcji **Artifacts**, pobierz jedną z paczek:
   - **Biblioteka-Windows-instalator** — zwykły instalator `.exe`, opcjonalnie `.msi`.
   - **Biblioteka-Windows-portable** — ZIP: rozpakuj cały folder i uruchom `Biblioteka.exe`. Nie przenoś samego `.exe` bez sąsiednich plików.
   - **Biblioteka-Android-APK** — plik do zainstalowania bez Android Studio i kabla USB.
4. Artefakty Actions są dostępne przez 30 dni. Jeśli wygasną, uruchom workflow ponownie.

## Windows

Wybierz instalator `Biblioteka-Windows-installer.exe` lub wersję portable. Obie zawierają własne środowisko uruchomieniowe Java: nie trzeba instalować JDK ani Gradle.

Przy pierwszym uruchomieniu niezależnie podpisany instalator może wymagać dodatkowego potwierdzenia Windows SmartScreen. Nie uruchamiaj plików z nieznanych źródeł; pobieraj je wyłącznie z własnego repozytorium.

Bazę zapisujemy nadal w `%LOCALAPPDATA%\Biblioteka\biblioteka.db`, a więc instalacja aplikacji nie przenosi ani nie usuwa katalogu książek.

### Budowanie lokalnie

Z Windows i zainstalowanym JDK 21:
```powershell
.\gradlew.bat :desktopApp:createDistributable
.\gradlew.bat :desktopApp:packageExe
.\gradlew.bat :desktopApp:packageMsi
```
Wymagana jest dostępność WiX dla instalatorów Windows (wtyczka Compose potrafi też pobrać wspierany toolset). Dla przenośnej wersji WiX nie jest potrzebny.

## Android

W paczce `Biblioteka-Android-APK` znajdują się:
- `Biblioteka-Android-test.apk` — zawsze dostępna, instalowalna bez debugowania USB wersja testowa, ale nadal z podpisem debug użytym na serwerze CI.
- `Biblioteka-Android-release.apk` — **tylko po skonfigurowaniu trwałego klucza podpisu**, właściwa wersja użytkowa.

Prześlij APK na telefon, otwórz w menedżerze plików i pozwól temu menedżerowi na instalowanie aplikacji z tego źródła, jeśli Android o to poprosi. Nie potrzeba programisty, debugowania USB, Android Studio ani połączenia przez ADB.

**Uwaga na aktualizacje:** Android wymaga tego samego identyfikatora aplikacji i tego samego certyfikatu podpisu, żeby instalować nowy APK nad istniejącą instalacją. APK debug podpisany na innym komputerze lub wersja release z nowym kluczem nie nadpisze starszej instalacji. Przed zmianą podpisu **wyeksportuj kopię ZIP z ustawień Biblioteki**. Nie odinstalowuj programu bez tej kopii — odinstalowanie może usunąć jego lokalne dane.

### Jednorazowa konfiguracja podpisanego Android-release.apk (do kolejnych aktualizacji)

Klucz należy wygenerować i przechowywać **poza repozytorium**. Na Windows z JDK 21 uruchom:
```powershell
keytool -genkeypair -keystore biblioteka-release.jks -alias biblioteka -keyalg RSA -keysize 3072 -validity 10000
[Convert]::ToBase64String([IO.File]::ReadAllBytes(".\biblioteka-release.jks")) | Set-Clipboard
```
W ustawieniach repozytorium GitHub **Settings → Secrets and variables → Actions → New repository secret** utwórz:
- `BIBLIOTEKA_ANDROID_KEYSTORE_BASE64` — zawartość schowka z drugiej komendy,
- `BIBLIOTEKA_ANDROID_KEYSTORE_PASSWORD` — hasło magazynu,
- `BIBLIOTEKA_ANDROID_KEY_ALIAS` — `biblioteka`,
- `BIBLIOTEKA_ANDROID_KEY_PASSWORD` — hasło klucza (może być takie samo).

**Bardzo ważne:** zachowaj plik `biblioteka-release.jks` i hasła w bezpiecznej kopii. Nie dołączaj pliku ani haseł do commitów. Utrata klucza utrudni aktualizację tej samej aplikacji bez utraty danych. Po uzupełnieniu sekretów uruchom ponownie workflow — pojawi się podpisany `Biblioteka-Android-release.apk`.

## Jak przygotować kolejną aktualizację

Po kolejnych zmianach zatwierdzonych do `main` nowy workflow zbuduje pliki automatycznie, kiedy zmienił się kod aplikacji. Można też uruchomić go ręcznie przez **Run workflow**.
