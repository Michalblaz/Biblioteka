# M5.3 — zmiany istniejących książek i okładki przez LAN

## Obsługiwane
- Połączenie przez wykrywanie/QR lub ręczne IP + kod jak w M5.2.
- Synchronizacja nowych książek i własnych kolekcji.
- Aktualizacja tytułu, autorów, opisu, serii, wydań, egzemplarzy, ocen,
  postępu, stanu wypożyczeń i przynależności książki do kolekcji.
- **Bezpieczne scalanie trójstronne**: porównanie lokalnego stanu, stanu
  przesłanego z drugiego urządzenia oraz ostatniego uzgodnionego stanu.
- Uzgodnione wersje są rejestrowane za pomocą SHA-256 w tabeli
  sync_book_baselines (migracja v4→v5); nie przechowuje kopii danych książek.
- Jeżeli lokalna książka nie zmieniła się od ostatniego uzgodnienia,
  dopuszczamy zdalną aktualizację; jeżeli zmieniły ją oba urządzenia,
  **żadna strona nie nadpisuje drugiej**.
- Przy braku punktu wspólnego dwie różne wersje tej samej książki także
  są traktowane jako konflikt (zgodne wersje stają się punktem odniesienia).
- Konflikty są wyświetlane w podsumowaniu synchronizacji razem z tytułami.
  Ręczne rozstrzyganie wersji będzie osobnym ekranem w kolejnym etapie.
- Pliki lokalnych okładek "cover:UUID" przenoszone są w osobnych szyfrowanych
  żądaniach POST /media. Każdy obrazek ma limit 8 MiB, cała wymiana
  metadanych nadal limit 3 MB.
- Nie zmieniamy UUID okładki pomiędzy urządzeniami. Transfer nie zastępuje
  istniejących plików o tym samym UUID. Błędny plik nie uszkadza katalogu.

## Nie jest jeszcze gotowe
- Propagacja usunięć (wymaga trwałych znaczników tombstone).
- Automatyczne rozstrzyganie konfliktów: decyzja należy do użytkownika.
- Dwustronna synchronizacja zmian nazw/opisów już istniejących półek.
- Przywracanie utraconych nośników lokalnych plików ze strony, której
  również ich brakuje.
- Pełne trwałe parowanie bez ponownego kodu.
- Bluetooth jako alternatywny transport.

## Test
1. Synchronizuj książkę na Windows i Androidzie (identyczny stan).
2. Edytuj tylko na Androidzie, np. status czytania. Synchronizuj —
   Windows powinien pobrać zmianę.
3. Edytuj tylko na Windowsie, zsynchronizuj — telefon pobierze zmianę.
4. Edytuj ten sam tytuł na obu urządzeniach między synchronizacjami.
   Żadna edycja nie powinna zostać utracona; podsumowanie pokaże konflikt.
5. Wybierz lokalną okładkę, synchronizuj — obraz powinien pojawić się
   na drugim urządzeniu. Ponów synchronizację bez duplikatów.
6. Zrestartuj obie aplikacje: stan porównania zmian powinien zostać zachowany.

Zasady bezpieczeństwa z dokumentu M5.1 nadal obowiązują:
korzystaj z zaufanej sieci lokalnej, nie wystawiaj TCP 18765 ani UDP 18766
na publiczny internet.
