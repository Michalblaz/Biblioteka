# M8 — kopie bezpieczeństwa

W Ustawieniach wybierz **Eksportuj ZIP**, aby zachować książki, autorów,
wydania, egzemplarze, historię wypożyczeń, kolekcje, statusy czytania,
serie i lokalne zdjęcia okładek.

Wybierz **Przywróć z ZIP**, wskaż plik i potwierdź import. Import
jest zachowawczy: dodaje brakujące książki i zdjęcia, rozbieżne
istniejące rekordy raportuje jako konflikty; nie usuwa wpisów,
których nie ma w kopii. Nie jest to destrukcyjne zastąpienie bazy SQLite.

Sformatowano archiwum ZIP w wersji 1 z manifest.json,
catalog/collections.json, catalog/books/NNNN.json oraz
covers/UUID.img. Każda część katalogu ma ograniczony rozmiar
i zawiera stabilne identyfikatory książek, wydań i kolekcji.

Bezpieczeństwo:
- Kopia **nie zawiera** sekretów parowania LAN ani haseł.
- ZIP **nie jest szyfrowany**; zawiera również dane osób wypożyczających
  książki. Przechowuj go w zaufanym miejscu.
- Import wymaga potwierdzenia i sprawdza manifest, liczbę plików,
  nazwy, sumaryczny rozmiar po dekompresji oraz każdy powiązany
  identyfikator okładki. Archiwum typu zip bomb jest odrzucane.
- Operacje używają wyboru pliku Windows/Android i nie wymagają
  dostępu do całego dysku.
- Eksport maksymalnie 240 MB ZIP i 8 MB na jedną okładkę; bieżący format
  katalogu obsługuje do 4000 książek. Bardzo duże katalogi wymagają
  kolejnego formatu kopii.
- Plik kopii nie jest automatycznie zapisywany w chmurze ani
  wysyłany na serwer.
- Do odzyskania całej kolekcji zaimportuj ZIP do świeżej biblioteki.
  Aktualizując istniejącą bibliotekę, zapisz osobno aktualny ZIP.

Testy: odzyskiwanie nowej bazy razem z historią wypożyczeń i okładką,
idempotentne powtórzenie importu, blokowanie niebezpiecznego archiwum,
ochrona rozbieżnej istniejącej książki.
