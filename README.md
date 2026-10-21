# Biblioteka

Prywatny katalog książek na **Androida i Windows**, budowany w Kotlin
i Compose Multiplatform. Docelowo: praca offline z synchronizacją konta
przez Supabase.

## Aktualny stan

Pierwszy krok projektu (M1.1–M1.2) obejmuje ekran katalogu, motyw
**Atrament i mosiądz** i obsługę wielu wydań, egzemplarzy oraz wyboru
okładki głównej. Dostępne są **dane demonstracyjne w pamięci**.
Nie ma jeszcze trwałego zapisu, prawdziwych okładek, logowania ani
synchronizacji.

Szczegóły, zakres oraz następne kroki: [docs/M1_FUNDAMENT.md](docs/M1_FUNDAMENT.md).

## Moduły

- shared — wspólny UI, model i przyszła logika/repozytoria.
- androidApp — uruchomienie na Androidzie.
- desktopApp — uruchomienie na Windowsie przez JVM.

## Uruchomienie (Windows)

Wymagane: JDK zgodne z konfiguracją Gradle, Android SDK dla Androida.

~~~powershell
.\gradlew.bat :desktopApp:run
.\gradlew.bat :androidApp:assembleDebug
.\gradlew.bat :shared:jvmTest
~~~

Gradle i wersje bibliotek pochodzą z wygenerowanego szkieletu kreatora
Kotlin Multiplatform. Projekt nie ma jeszcze skonfigurowanego CI.
