# M8 — kopie zapasowe Biblioteki

W Ustawieniach wybierz Eksportuj ZIP, żeby zapisać książki, wydania, egzemplarze,
wypożyczenia, kolekcje i wszystkie dostępne lokalne okładki tych wydań.
Importuj ZIP wyświetla podgląd ilości książek i prosi o potwierdzenie.

Import scala dane: nie zastępuje automatycznie odmiennie zmienionych książek.
Do pełnego odtworzenia najlepiej użyć pustej bazy. Nie jest to cofanie historii
ani bezwarunkowe przywracanie całego stanu. Sekrety sparowanych telefonów,
osobiste motywy, tło i ikona użytkownika nie są kopiowane.
Archiwum nie jest szyfrowane — chroń je przed obcymi.

Limit: 160 MB ZIP, 230 MB po dekompresji, 8 MB na okładkę, 3 MB na JSON.
Odrzucamy nieznane nazwy, ścieżki wyjścia z katalogu, duplikaty oraz
archiwa nadmiernie duże. Nie nadpisujemy obecnych lokalnych okładek.

Testy: pełny eksport/import z wypożyczeniem i okładką,
ponowny import bez duplikowania oraz odrzucanie niebezpiecznych wpisów.
