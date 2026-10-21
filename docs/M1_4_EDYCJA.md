# M1.4 — edytowanie i usuwanie książek

## Funkcje
- Formularz dodawania zawiera tytuł, autora (wielu autorów oddzielonych średnikiem),
  serię, opis, wydawnictwo, ISBN (10 lub 13 znaków), rok wydania i oprawę.
- Pierwsze wydanie i egzemplarz są tworzone razem z książką.
- W szczegółach książki działa „Edytuj książkę” oraz „Usuń książkę”.
- Edycja książki zmienia wydanie wybrane jako główne; inne wydania pozostają nietknięte.
- Każde wydanie można osobno edytować lub usunąć.
- Egzemplarze można dodawać i usuwać pojedynczo; wypożyczonych obecnie
  egzemplarzy nie można usunąć poprzez operację pojedynczego egzemplarza.
- Usuwanie pokazuje okno potwierdzenia; usunięcie wydania usuwa jego egzemplarze.
- Po usunięciu wydania głównego główną okładką staje się kolejne wydanie.
- Zapis zmian wykonuje transakcje SQLite; brak zmian struktury bazy,
  dotychczasowe lokalne książki zostają zachowane.

## Ograniczenia
- Przy edycji książki wydawnictwo/ISBN dotyczą tylko wydania głównego.
- Okładki nadal są zastępczymi gradientami (faktyczne obrazy w następnym etapie).
- Nie ma jeszcze kosza ani możliwości cofnięcia usunięcia.
- Edycja danych egzemplarza (np. lokalizacji) nie jest jeszcze gotowa.
- ISBN ma kontrolę długości i znaków, bez weryfikacji cyfry kontrolnej.
- Dane nie synchronizują się jeszcze między Androidem i Windows.

## Sprawdzenie
1. Dodaj książkę ze wszystkimi polami, zamknij aplikację i otwórz ponownie.
2. Dodaj drugie wydanie, następnie edytuj tytuł i ISBN pierwszego.
3. Sprawdź, czy drugie wydanie i liczba egzemplarzy się nie zmieniły.
4. Usuń jeden egzemplarz i sprawdź licznik.
5. Usuń wydanie główne i sprawdź wybór innej okładki głównej.
6. Usuń książkę po potwierdzeniu i sprawdź, czy zniknęła z katalogu.
