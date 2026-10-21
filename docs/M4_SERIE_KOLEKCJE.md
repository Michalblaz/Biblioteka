# M4 — serie książkowe i własne kolekcje

## Serie
- W formularzu książki ustaw nazwę serii i opcjonalnie numer tomu (liczba 0–10000).
- Dotychczasowa nazwa serii jest zachowana przy migracji; numer dla starych książek pozostaje nieokreślony.
- Zakładka „Serie książkowe” grupuje i porządkuje książki alfabetycznie oraz według numeru tomu.
- W szczegółach można przejść do pozostałych książek tej samej serii.

## Kolekcje / własne półki
- Zakładka „Kolekcje i półki”: dodawanie, zmiana nazwy/opisu i usuwanie półek.
- Ten sam tytuł można przypisać do wielu półek bez powielania książki.
- W szczegółach książki jest edytor przynależności do półek.
- Usunięcie półki usuwa tylko powiązania; książki, egzemplarze, okładki, lista życzeń i historia wypożyczeń pozostają.

## Zapis i aktualizacja
- SQLDelight tworzy nowe tabele collections i collection_books oraz dodaje series_order do books.
- Migracja z wersji 3 do 4 bez usuwania dotychczasowych książek.
- Zmiana kolejności tomu w formularzu edycji książki nie przepisuje wydań ani egzemplarzy.
- Własne półki są lokalne; synchronizacja między Windows i Android jest planowana osobno.

## Test
1. Dodaj 3 książki z tą samą nazwą serii, przypisz im tomy 3, 1, 2.
2. Otwórz „Serie” — kolejność powinna być 1, 2, 3.
3. Utwórz półki „Fantasy” i „Ulubione”.
4. Przypisz jedną książkę do obydwu półek, sprawdź filtrowanie.
5. Zmień nazwę jednej półki i uruchom aplikację ponownie.
6. Usuń jedną półkę; książka powinna pozostać w katalogu i drugiej półce.
