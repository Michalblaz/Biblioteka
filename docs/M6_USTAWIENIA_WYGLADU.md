# M6 — motywy i personalizacja Biblioteki

## Ustawienia
Otwórz zakładkę **Ustawienia** w panelu bocznym Windows lub na pasku
nawigacyjnym Android. Na wąskim ekranie jest także przycisk „Wróć do biblioteki”.

### Osiem motywów
- Atrament i mosiądz (oryginalny)
- Ametystowy (fioletowy)
- Neonowy cyber (turkusowy i fioletowy akcent)
- Szmaragdowy
- Nocny granat
- Karmazynowy
- Leśna magia
- Lodowy błękit

Motyw zmienia kolor tła, kart, przycisków, tekstu, ramek oraz tekstów
wyróżniających. Wykorzystuje wspólny MaterialTheme i CompositionLocal, żeby
wszystkie platformy zachowały ten sam zestaw barw.

### Zdjęcie jako tło
- Wybierz własną grafikę (do 8 MB) przez standardowy systemowy wybór pliku.
- Podgląd grafiki oraz suwak przyciemniania od 30 do 95%.
- Można usunąć tło jednym przyciskiem, nie usuwając książek.
- Wybrane zdjęcie jest kopiowane do prywatnego folderu aplikacji i pozostaje
  dostępne bez pierwotnej ścieżki pliku.

### Ikona
- Wybierz własną grafikę, która zastąpi symbol obok tytułu „Biblioteka”.
- Opcjonalnie używaj tej grafiki na **zastępczych okładkach** tych książek,
  które nie mają prawdziwego zdjęcia okładki.
- Można przywrócić standardowy symbol.
- To nie jest dynamiczna zmiana ikony launchera Android ani skrótu Windows.

### Zapisywanie i ograniczenia
- Ustawienia dotyczą danego urządzenia, nie katalogu książek; nie są
  przesyłane przez protokół LAN.
- Android przechowuje ustawienia w prywatnych SharedPreferences, Windows
  w profilu użytkownika (Preferences); obrazy w prywatnym magazynie okładek.
- Nie ma migracji schematu SQLite, żadne książki ani wypożyczenia nie są zmieniane.
- Po odinstalowaniu aplikacji lub wyczyszczeniu danych Androida personalizacja
  może zostać utracona.
- Przycisk przywracania wyglądu nie czyści bazy książek.
- Automatyczna synchronizacja w tle i edycja istniejących półek nadal
  pozostają osobnymi etapami projektu.

### Test ręczny
1. Wybierz „Ametystowy”, zamknij i otwórz aplikację — motyw zostaje.
2. Zmień na „Neonowy cyber”, sprawdź katalog i szczegóły książki.
3. Wybierz zdjęcie na tło i zmień przyciemnienie.
4. Ustaw ikonę i zaznacz opcję zastępczych okładek.
5. Uruchom aplikację ponownie — wszystkie ustawienia zostają.
6. Usuń tło i przywróć standardowy motyw, upewnij się, że katalog
   książek, pożyczki oraz parowanie LAN są nienaruszone.
