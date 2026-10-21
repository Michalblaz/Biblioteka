# M1.3 — lokalna baza danych (Android + Windows)

## Co zrobiono

- Dodano SQLDelight 2.4.1: plugin, runtime, coroutines, Android Driver i JDBC Driver.
- SQLite: tabele \`book\`, \`book_author\`, \`edition\`, \`book_copy\`, z relacjami i indeksami.
- Interfejs \`BookRepository\` i implementację \`SqlDelightBookRepository\`.
- Android: dane w prywatnej bazie \`biblioteka.db\` aplikacji.
- Windows: \`%APPDATA%\\Biblioteka\\biblioteka.db\` (fallback: \`~/.biblioteka/biblioteka.db\`).
- Interfejs pokazuje zapisane dane z obserwowanego Flow.
- Można dodać książkę, wydanie, egzemplarz, wybrać główne wydanie i usunąć książkę.
- Walidacja relacji: okładka główna musi należeć do odpowiedniej książki.
- Test JVM otwiera SQLite ponownie i sprawdza, czy dane oraz okładka główna pozostały.

## Stan danych

W M1.2 katalog był demonstracyjny i istniał tylko w pamięci. W M1.3
domyślna biblioteka po instalacji jest **pusta**; wszystkie nowe rekordy są
trwałe lokalnie. Dane demo nie są automatycznie kopiowane do bazy.

Wybór "głównej okładki" zapisuje \`book.primary_edition_id\`. Prawdziwe
obrazy okładek wciąż czekają na integrację — aktualnie widać placeholdery
odpowiednie dla wydań.

Nowe wydanie powstaje bez egzemplarza. Można potem dodać do niego
dowolną liczbę egzemplarzy w szczegółach. Dodanie nowej książki tworzy
wydanie domyślne i 1 egzemplarz.

**Nie ma jeszcze synchronizacji.** Każde urządzenie posiada własne dane;
wspólna biblioteka pojawi się po wdrożeniu Supabase. Nie należy mylić
lokalnej trwałości z synchronizacją między urządzeniami.

## Uruchomienie i testy na Windows

~~~powershell
.\gradlew.bat :desktopApp:run
.\gradlew.bat :shared:jvmTest
.\gradlew.bat :androidApp:assembleDebug
~~~

Test ręczny:
1. Dodaj książkę z autorem.
2. Otwórz szczegóły, dodaj drugie wydanie, wybierz inną oprawę.
3. Dodaj dwa egzemplarze drugiego wydania.
4. Ustaw drugie wydanie jako główne i zamknij aplikację.
5. Otwórz ponownie: liczba wydań, egzemplarzy i wybrana okładka muszą się zgadzać.

## M1.4

Rozbudowa formularza o ISBN, rok, wydawnictwo, URL / zdjęcie okładki,
autorów i edycję istniejących rekordów. Następnie synchronizacja
z prywatnym kontem Supabase oraz mechanizm migracji i konfliktów.

## Weryfikacja

W tej sesji nie uruchomiono pełnego Gradle (niedostępna sieć do
pobrania zależności); wymagany build i testy na komputerze z JDK21 i SDK.
