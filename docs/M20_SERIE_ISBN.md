# Serie i wyszukiwanie ISBN

## Serie
Otwórz **Serie książkowe**, wybierz serię i zobacz posiadane oraz brakujące numery tomów.
Liczone są tylko książki, które mają fizyczny posiadany egzemplarz i przypisany numer tomu.
Tom na liście życzeń nie jest traktowany jako posiadany.

Jeśli nie wpisano całkowitej liczby tomów, wykrywane są wyłącznie luki od 1 do
najwyższego numeru znanego z zapisanych pozycji. Aplikacja nie twierdzi, że po
ostatnim posiadanym tomie nic więcej nie istnieje.

Jeżeli wiesz, ile tomów ma seria, wpisz tę liczbę ręcznie. Możesz ją zawsze usunąć
lub poprawić; jest zapamiętywana na urządzeniu w ustawieniach, bez zmian w bazie.
Nawet ręcznie wpisana liczba nie jest oznaczona jako zweryfikowana z zewnętrznego katalogu.

**Szukaj innych tytułów w katalogach** wyszukuje podobne książki w Open Library i
Google Books na żądanie użytkownika. Wyniki są sugestiami — samo dopasowanie tytułu
lub autora nie potwierdza numeru tomu. Nic nie zostaje dopisane do kolekcji automatycznie.

## ISBN
**Znajdź wydania po ISBN** odpytuje:
1. Bibliotekę Narodową (MARC21),
2. Połączone katalogi BN (MARC21),
3. Open Library (wydanie i powiązane polskie warianty),
4. Google Books,
5. wyszukiwanie Open Library jako awaryjny rezultat, gdy brak rekordów dokładnego wydania.

Wyniki pokazują źródło, język i zgodność ISBN. Warianty, które mają inną
identyfikację ISBN, są wyświetlane jako inne wydanie. Użytkownik wybiera ręcznie
wydanie oraz spośród dostępnych okładek. Dopiero po wybraniu uzupełniany jest
formularz. Dane serii są sugerowane tylko wtedy, gdy występują w polu serii
MARC21 490/830 lub jawnym polu Open Library; nie są wyliczane na podstawie tytułu.

Źródła katalogowe nie mają pełnego pokrycia, mogą zawierać błędy lub różnić się
co do wydawcy, daty i języka. Brak wyniku nie jest dowodem, że książka nie istnieje.
Dla polskiej edycji zawsze porównaj okładkę i stronę redakcyjną książki.

Nie dodano sztucznej listy "wszystkich wydanych tomów". Katalogi publiczne nie
oferują jednego wiarygodnego, kompletnego rejestru każdej serii.
