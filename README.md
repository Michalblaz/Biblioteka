# Biblioteka

Prywatny katalog książek na Android + Windows (Kotlin + Compose Multiplatform).
Motyw Atrament i mosiądz.

## Aktualne funkcje — M4
- Katalog książek, wydania, okładki i egzemplarze (SQLite offline).
- Edycja i usuwanie książek, wydań i egzemplarzy.
- Import danych po ISBN z Open Library; na Androidzie skaner aparatem.
- Lista życzeń, status i postęp czytania, ocena książki.
- Wypożyczenia własnych egzemplarzy, terminy zwrotu i historia.
- **Serie książkowe:** nazwa, numer tomu i kolejność tomów w katalogu.
- **Własne kolekcje/półki:** tworzenie, edycja, usuwanie, przypisywanie
  książki do wielu półek i filtrowanie po półce.
- Migracje bazy SQLite 1→2→3→4 zachowują dotychczasowe wpisy.

Do zrobienia: konta użytkowników, prywatna synchronizacja Android–Windows,
zaawansowany import/eksport i kopia bezpieczeństwa.

Dokumentacja: [M4](docs/M4_SERIE_KOLEKCJE.md),
[M3](docs/M3_WYPOZYCZENIA.md), [M2](docs/M2_CZYTANIE_I_ZYCZENIA.md).

## Uruchomienie Windows (JDK 21 i Android SDK)

    git checkout main
    git pull origin main
    .\gradlew.bat :desktopApp:run

Android debug APK:

    .\gradlew.bat :androidApp:assembleDebug
