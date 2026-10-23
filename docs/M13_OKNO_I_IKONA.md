# M13 — pełny ekran, ikona nr 3 i ulepszona animacja

## Windows
- Domyślnie uruchamiany jest rzeczywisty pełny ekran (bez ramki i paska zadań).
- Ustawienia → Tryb wyświetlania na komputerze: Pełny ekran / Okno.
- Zmiana działa bez restartu i zostaje zapisana w lokalnych preferencjach.
- F11 chwilowo przełącza pełny ekran/okno; Esc zamyka tryb pełnoekranowy.
- Tryb okna startuje od rozmiaru 1100 × 740 dp, który można skalować.
- Ikona nr 3 jest użyta w oknie/pasku zadań. Pakiet MSI ma własną ikonę ICO.
- W trybie pełnoekranowym zamkniesz program przez Alt+F4 lub systemowe menu.
- Jeśli F11 zostanie użyty jako skrót tymczasowy, nie zmienia zapisanej opcji w Ustawieniach.

## Android
- Ikona nr 3 jest użyta w launcherze. Android 8+ pobiera wersję adaptacyjną,
  a starsze urządzenia używają grafiki JPG.
- Może być konieczne ponowne uruchomienie launchera lub reinstalacja aplikacji,
  jeśli telefon buforuje starą ikonę.

## Animacja
- Nadal widzimy otwieranie książki, lot pięciu motyli, delikatną poświatę.
- Wektorowy prototyp książki płynnie przechodzi w szczegółową ilustrację nr 3,
  a motyle otrzymały wielotonowe wypełnienie skrzydeł.
- Brak nazwy biblioteki oznacza brak napisu; zmiana nazwy jak dotąd w Ustawieniach.
- Animację nadal można całkowicie wyłączyć.
- To ekran Compose; poprzedzać go może krótki systemowy splash Androida.

## Testy
Windows: uruchom `gradlew.bat :desktopApp:run` — domyślnie fullscreen,
następnie przełącz na Okno, uruchom ponownie i sprawdź preferencję.
Przetestuj F11, Escape i Alt+F4.
Android: uruchom `gradlew.bat :androidApp:assembleDebug` i sprawdź ikonę na ekranie.
Sprawdź obie wersje animacji: z własną nazwą i bez nazwy.

## Źródło grafiki
Wykorzystano wybraną propozycję nr 3 z wcześniejszej planszy 8 ikon:
otwarta książka oraz fioletowe motylki na ciemnym niebie.
