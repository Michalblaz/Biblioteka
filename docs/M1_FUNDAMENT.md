# Biblioteka — M1: fundament katalogu

## Stan etapu (pierwszy commit)

- [x] Zachowana struktura kreatora: shared, androidApp, desktopApp.
- [x] Wspólny motyw „Atrament i mosiądz”.
- [x] Adaptacyjny widok biblioteki na Androidzie i Windowsie.
- [x] Wyszukiwanie demonstracyjnych książek po tytule, autorze i ISBN.
- [x] Ekran szczegółów i przegląd wielu wydań.
- [x] Zmiana okładki głównej z poziomu szczegółów (na razie w pamięci).
- [x] Model Book -> Edition -> Copy z walidacją i testami.
- [ ] Trwały zapis lokalny w SQLite/SQLDelight.
- [ ] Formularz dodawania/edycji książki i wydania.
- [ ] Wczytywanie prawdziwych okładek (obecnie kolorowe placeholdery).
- [ ] Supabase, konta użytkowników i synchronizacja.

## Kluczowa decyzja

Book opisuje utwór, Edition reprezentuje wydanie (z osobnym ISBN, okładką,
wydawnictwem i oprawą), Copy reprezentuje fizyczny egzemplarz wskazanego
wydania. Zatem jeden Book może mieć dwa Edition, a każde Edition wiele Copy.

primaryEditionId jest wyborem *głównej okładki* w katalogu. Pozostałe okładki
pozostają dostępne w szczegółach. Powiązania są kontrolowane przez
LibraryBook (wymóg poprawnych identyfikatorów wydań).

Docelowo wybór okładki głównej będzie zapisywany w tabeli biblioteki
użytkownika, nie w globalnym opisie książki. Dzięki temu dwie osoby będą
mogły preferować inne okładki tego samego tytułu.

## Zakres demonstracji

Dane przykładowe znajdują się w DemoLibrary.kt. Katalog i wybrana okładka
nie są jeszcze zapisywane na dysku; znikają po ponownym uruchomieniu.
Nie należy traktować demonstracyjnych ISBN jako rzeczywistych.

## Uruchomienie

Windows (w katalogu projektu):

    .\gradlew.bat :desktopApp:run

Android:

    .\gradlew.bat :androidApp:assembleDebug

Testy desktop:

    .\gradlew.bat :shared:jvmTest

## Następny etap

M1.3: wprowadzić SQLDelight wraz z migracjami i lokalnym BookRepository;
następnie podłączyć UI do Flow z repozytorium, zachowując rozdział
Book / Edition / Copy oraz primaryEditionId. Po tym dodać edytor książek.
