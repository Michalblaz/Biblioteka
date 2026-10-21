# Biblioteka

Prywatny katalog książek Android + Windows (Kotlin Compose Multiplatform).
Motyw Atrament i mosiądz.

## M2 — czytanie i lista życzeń
- Katalog książek, wydania, okładki, fizyczne egzemplarze, edycja i usuwanie.
- Import metadanych po ISBN przez Open Library i skanowanie Android (Google Play Services).
- Lista życzeń, także dla książek bez posiadanego egzemplarza.
- Status czytania: nieczytana, czytam, przeczytana, odłożona.
- Postęp w stronach i procentach, ocena 0–5.
- Filtrowanie i sortowanie w katalogu.
- SQLite/SQLDelight z migracją v1 → v2 (dotychczasowe wpisy zostają).

W planie: wypożyczenia, kolekcje, logowanie i synchronizacja Android–Windows.

Dokumentacja: [M2](docs/M2_CZYTANIE_I_ZYCZENIA.md).

Windows (JDK 21, Android SDK, Gradle Wrapper):

    git checkout main
    git pull origin main
    .\gradlew.bat :desktopApp:run

Android:

    .\gradlew.bat :androidApp:assembleDebug
