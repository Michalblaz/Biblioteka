# M9/M11 — masowe skanowanie, Biblioteka Narodowa i widoki kolekcji

## Masowe skanowanie
W katalogu wybierz „Skanuj wiele ISBN”. Na telefonie naciskaj „Skanuj
następny” po każdej książce; na Windows wprowadzaj kody czytnikiem USB
lub ręcznie. Kody tworzą kolejkę maks. 70 propozycji. Aplikacja wykrywa
ISBN już istniejące w bibliotece lub kolejce; po pobraniu danych pozwala
odznaczyć pozycję, usunąć ją albo wybrać inne znalezione wydanie.
Przycisk „Dodaj N” zapisuje wybrane książki.

Podczas dodawania wybierane są pełne dane wydania wraz z okładką.
Katalogi publiczne nie mają wszystkich rekordów, więc nierozpoznane
numery warto dodać ręcznie przez standardowy formularz.
Dla większej kontroli i niestandardowych okładek korzystaj z pojedynczego
dodawania — masowy tryb używa okładki preferowanej przez źródło.

## Biblioteka Narodowa
Dodatkowe wyszukiwanie API data.bn.org.pl w rekordach bibliograficznych
z filtrem isbnIssn. Parser czyta pola MARC21: 020 ISBN, 100/700 autor,
245 tytuł i podtytuł, 260/264 wydawca i rok, 008 język.
Rekord jest pokazywany WYŁĄCZNIE, gdy jego ISBN-10 albo ISBN-13
odpowiada wyszukiwanemu wydaniu. Dzięki temu polskie źródło może
wypełnić luki z Open Library / Google Books. To nie daje gwarancji
kompletności ani posiadania okładki. Są to katalogi zewnętrzne.

## Wirtualny regał
Własne półki i pozostałe książki jako poziome szeregi okładek, z
możliwością otwierania szczegółów. Wydania i serie są układane
w naturalnej kolejności tomów, jeśli numer jest dostępny.

## Statystyki
Liczba tytułów, fizycznych egzemplarzy, wydań, przeczytanych i aktualnie
czytanych książek, wypożyczonych, pozycji na liście życzeń, autorów i serii
oraz ranking najczęściej występujących autorów. Brak statystyk z podziałem
na rok, ponieważ aktualna baza nie przechowuje dat zakończenia czytania.

## Ograniczenia
Masowy import wykonuje kolejne zapisy, nie jest jedną transakcją:
jeśli wybrany rekord zawiedzie, inne mogą już zostać zapisane.
Warto wykonać kopię ZIP przed masowym katalogowaniem.
Wiele rekordów z Biblioteki Narodowej nie posiada okładki i opisów.
