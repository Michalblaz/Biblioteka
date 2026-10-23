# M12 — otwierająca się książka i motyle

## Co zobaczy użytkownik
Po uruchomieniu Androida lub Windows pojawi się krótka animacja 2D:
zamknięta fioletowa książka → rozłożone strony → miękka poświata → pięć motyli.
Animacja jest rysowana natywnie w Compose Multiplatform (Canvas + Animatable),
bez pliku wideo i bez połączenia z internetem.

**Napis jest opcjonalny.** Ustawienia → „Nazwa mojej biblioteki”
pozwala wpisać własną nazwę (do 64 znaków). Tylko wpisana nazwa pojawia się
na koniec animacji. Gdy pole jest puste, nie ma żadnego napisu.
Nazwa zmienia też nagłówek katalogu i podpis biblioteki w pasku bocznym.

## Ustawienia
- **Nazwa mojej biblioteki** — wpisz, zapisz lub usuń opcjonalną nazwę.
- **Pokazuj animację książki i motyli przy uruchamianiu** — włączone domyślnie.
- Wyłączona animacja: aplikacja otwiera katalog bez ekranu powitalnego.
- Nazwa i przełącznik są zapisywane w istniejącej konfiguracji wyglądu danego
  urządzenia, niezależnie od SQLite i synchronizacji LAN.
- Starsze konfiguracje bez pól `libraryName` i `openingAnimation`
  nadal można odczytać — przyjmujemy pustą nazwę i aktywną animację.

## Kod
- `feature/library/LibraryOpeningSplash.kt` — animacja i wektorowa grafika.
- `App.kt` — pokazuje ekran tylko raz na uruchomienie aplikacji.
- `LibraryAppearance.kt` — lokalny zapis nazwy i przełącznika.
- `AppearanceSettingsPanel.kt` — edycja nazwy i przełącznik.
- `LibraryScreen.kt` — opcjonalna nazwa w nagłówkach.

## Test ręczny
1. Otwórz aplikację bez wpisanej nazwy; zobacz książkę i motyle, ale bez nazwy.
2. Ustaw nazwę „Pod Fioletowym Motylem”, zamknij i uruchom ponownie; 
   napis pojawia się pod książką po locie motyli.
3. Usuń nazwę; przy kolejnym uruchomieniu nie wyświetla się napis.
4. Wyłącz animację, ponownie uruchom; przejdź bezpośrednio do katalogu.
5. Uruchom na wąskim ekranie Androida i szerokim oknie Windows.
6. Sprawdź, czy książki, okładki i sparowane urządzenia pozostają bez zmian.

Uwaga: to ekran Compose po uruchomieniu procesu, nie systemowy Android 12+ SplashScreen.
Urządzenie może przez moment wyświetlić systemowe okno startowe przed animacją.
