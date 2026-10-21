# Biblioteka

Prywatny katalog książek na **Androida i Windows**. Kotlin + Compose
Multiplatform, baza danych SQLite + SQLDelight; docelowo synchronizacja
online przez Supabase.

## M1.3 — lokalny zapis

- Ciemny motyw **Atrament i mosiądz**, adaptacyjny interfejs.
- Dodawanie książek, wydań i dowolnej liczby egzemplarzy.
- Szczegóły wszystkich wydań i wybór głównej okładki.
- Trwały zapis w SQLite na obu platformach.
- Wyszukiwanie po tytule, autorze i ISBN (formularz ISBN w M1.4).
- Usuwanie książki z potwierdzeniem.

**Uwaga:** każda instalacja przechowuje aktualnie swoją bazę lokalnie.
**Android i Windows NIE synchronizują jeszcze danych.**
Zdjęcia okładek nie są jeszcze ładowane; interfejs wyświetla stylizowane
okładki zastępcze.

Szczegóły implementacji: [docs/M1_3_SQLDELIGHT.md](docs/M1_3_SQLDELIGHT.md).

## Moduły

- \`shared\` — modele, UI, repozytorium SQLDelight.
- \`androidApp\` — aplikacja Android.
- \`desktopApp\` — aplikacja JVM/Windows.

## Uruchomienie

~~~powershell
.\gradlew.bat :desktopApp:run
.\gradlew.bat :androidApp:assembleDebug
.\gradlew.bat :shared:jvmTest
~~~

Kolejny moduł: rozbudowa edytora (ISBN, okładki i metadane), potem
konto oraz synchronizacja Supabase.
