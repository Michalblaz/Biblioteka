# Biblioteka

Prywatny katalog książek Android + Windows (Kotlin Compose Multiplatform).
Motyw Atrament i mosiądz.

## M3 — wypożyczenia i historia egzemplarzy
- Katalog książek, wydania, okładki, fizyczne egzemplarze, edycja i usuwanie.
- Import metadanych po ISBN przez Open Library i skanowanie Android (Google Play Services).
- Lista życzeń, także dla książek bez posiadanego egzemplarza.
- Wypożyczanie własnych egzemplarzy z terminem i notatką, zwroty i historia.
- Osobny widok aktywnych wypożyczeń, ostrzeżenia po terminie.
- Status czytania: nieczytana, czytam, przeczytana, odłożona.
- Postęp w stronach i procentach, ocena 0–5.
- Filtrowanie i sortowanie w katalogu.
- SQLite/SQLDelight z migracją v1 → v2 (dotychczasowe wpisy zostają).

W planie: kolekcje, logowanie i synchronizacja Android–Windows.

Dokumentacja: [M3](docs/M3_WYPOZYCZENIA.md), [M2](docs/M2_CZYTANIE_I_ZYCZENIA.md).

Windows (JDK 21, Android SDK, Gradle Wrapper):

    git checkout main
    git pull origin main
    .\gradlew.bat :desktopApp:run

Android:

    .\gradlew.bat :androidApp:assembleDebug
