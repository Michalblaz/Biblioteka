# M3 — wypożyczenia i historia egzemplarzy

## Funkcjonalność
- Wypożyczenie **konkretnego posiadanego egzemplarza**, nie samego tytułu.
- Imię/nazwa osoby, data wypożyczenia, opcjonalny termin zwrotu w dniach, notatka.
- Status wypożyczenia, ostrzeżenie po terminie oraz lista aktywnych wypożyczeń.
- Przy oznaczaniu zwrotu system zachowuje zakończony zapis w historii.
- Jeden egzemplarz może być wypożyczony tylko jednej osobie jednocześnie.
- Ten sam egzemplarz może zostać wypożyczony ponownie po zwrocie.
- Sekcja Wypożyczenia w menu Windows i filtr na Androidzie.
- Migracja istniejącej bazy SQLDelight z v2 do v3; bez kasowania książek i okładek.
- Transakcyjna aktualizacja loans i copies.lent_out oraz unikalny indeks częściowy.

## Ważne ograniczenia
- Osoba wypożyczająca to tekst lokalny; nie ma jeszcze kart kontaktów.
- Termin podajemy jako liczbę dni; wpis daty kalendarzowej jest w planie.
- Usunięcie zwróconego egzemplarza lub wydania usuwa powiązaną historię.
- Nie można usunąć aktywnie wypożyczonego egzemplarza, wydania ani książki.
- Stare wpisy z flagą lent_out=1 bez historii pozostają niedostępne do wypożyczenia;
  nie tworzymy fikcyjnej historii ani osoby wypożyczającej.
- Historia jest przechowywana wyłącznie lokalnie, bez synchronizacji chmurowej.

## Ręczny test
1. Uruchom program i otwórz książkę posiadającą co najmniej dwa egzemplarze.
2. Wypożycz pierwszy egzemplarz Annie na 14 dni.
3. Spróbuj wypożyczyć ponownie ten sam egzemplarz — powinien być niedostępny.
4. Oznacz zwrot. Wypożyczenie powinno przejść do historii.
5. Wypożycz ten sam egzemplarz Piotrowi, zamknij i otwórz aplikację.
6. Sprawdź aktywne wypożyczenie oraz poprzedni zwrot.
