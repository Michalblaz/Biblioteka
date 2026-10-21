# Biblioteka

Prywatny katalog książek na **Androida i Windows**, budowany w Kotlin
i Compose Multiplatform. Docelowo: synchronizacja konta przez Supabase.

## Aktualny stan — M1.3

Wspólny motyw **Atrament i mosiądz**, adaptacyjny widok biblioteki,
podgląd wydań i egzemplarzy oraz **lokalna baza SQLite** przez SQLDelight.
Dodawanie książek, dodatkowych wydań i egzemplarzy oraz wybór okładki
głównej zachowują się po ponownym uruchomieniu aplikacji.

**Uwaga:** prawdziwe zdjęcia okładek, pełna edycja metadanych, logowanie
i synchronizacja pomiędzy urządzeniami nie są jeszcze gotowe.

Dokumentacja: [M1.3](docs/M1_3_SQLITE.md) i [M1.1–M1.2](docs/M1_FUNDAMENT.md).

## Moduły

- shared — wspólny UI, modele i lokalne repozytorium.
- androidApp — aplikacja Android.
- desktopApp — aplikacja Windows / JVM.

## Uruchomienie (Windows, JDK 21)

~~~powershell
.\gradlew.bat :desktopApp:run
.\gradlew.bat :androidApp:assembleDebug
.\gradlew.bat :shared:jvmTest
~~~
