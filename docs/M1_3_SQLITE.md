# M1.3 — lokalne przechowywanie książek

## Zrobione

- Biblioteka działa na lokalnej bazie SQLite przez SQLDelight 2.4.0.
- Android: plik prywatny aplikacji o nazwie biblioteka.db.
- Windows: plik %LOCALAPPDATA%/Biblioteka/biblioteka.db
  (poza Windows: ~/.biblioteka/biblioteka.db).
- Book → Edition → Copy: wydania, egzemplarze, autorzy, główna okładka.
- UUID dla rekordów i updated_at pod przyszłą synchronizację.
- Można dodać książkę (z pierwszym wydaniem i egzemplarzem).
- W szczegółach można dodać kolejne wydania i egzemplarze.
- Można wskazać okładkę główną; wybór trafia do SQLite.
- Repozytorium emituje StateFlow aktualizowany przy lokalnych zapisach.
- Test JVM sprawdza odczyt danych po ponownym otwarciu pliku.

## Granice etapu

- Brak Supabase i transferu danych między urządzeniami.
- Brak importu prawdziwych okładek (wciąż placeholdery).
- Pełny edytor metadanych i usuwanie z UI należą do M1.4.
- Wartości ISBN w formularzu są tylko orientacyjnie walidowane.
- Nie importujemy automatycznie danych przykładowych z poprzedniego PR.
  Każda instalacja startuje od pustego, prywatnego katalogu.
- Operacje w repozytorium są serializowane Mutex, a dokładanie wydań
  i egzemplarzy to atomowe operacje SQL, bez nadpisywania starym snapshotem.
- W M1.4 potrzebna obsługa konfliktów operacji i większa walidacja.

## Testy

Windows (z JDK 21 i skonfigurowanym Android SDK):

    .\gradlew.bat :shared:jvmTest :desktopApp:compileKotlin
    .\gradlew.bat :desktopApp:run

Android:

    .\gradlew.bat :androidApp:assembleDebug

Zamknij aplikację, uruchom ją ponownie i zweryfikuj, że wpisane
książki, liczba wydań i egzemplarzy oraz okładka główna pozostały.

## Android SDK

Do automatycznej kompilacji używamy compileSdk/targetSdk 36 zamiast 37,
ponieważ na runnerze GitHub Actions pakiet platformy 37 nie był dostępny.
Minimum Android pozostaje na poziomie SDK 24.
