# M7 — ISBN, kolekcje i automatyczna synchronizacja

## Wiele źródeł metadanych
ISBN jest sprawdzany w Open Library (bezpośrednio konkretne wydanie
/isbn/NUMER.json), Google Books (volumes?q=isbn:NUMER), a następnie
pomocniczo w Open Library Search. Zwracane są tylko wyniki Google Books
z dokładnym numerem ISBN. Alternatywne wydania dzieła z Open Library
pokazujemy wyłącznie dla tego samego numeru lub języka polskiego.

W oknie wyboru można obejrzeć wiele wydań: tytuły, języki, wydawnictwa,
lata i ISBN; wybrać właściwe oraz jego okładkę albo jedną z innych
znalezionych okładek. Żadna propozycja nie trafia do formularza
bez zatwierdzenia. Można też ręcznie uzupełnić brakujące informacje.
Okładki Google i Open Library są pobierane przez HTTPS i podczas zapisu
kopiowane lokalnie (do 8 MB każda). Wyniki mogą być niekompletne lub
niepoprawne — sprawdź ISBN i wydawcę przed zaakceptowaniem.

## Synchronizacja istniejących półek
Edycje nazwy i opisu półki synchronizują się, kiedy tylko jedno
urządzenie zmieniło je od ostatnio uzgodnionej wersji. SHA-256
metadanych półki i zapisana baza porównawcza w SQLite zapobiega
automatycznemu nadpisaniu dwóch rozbieżnych wersji. W tej sytuacji
komunikat synchronizacji zgłasza konflikt, a obie kopie zostają.
Ręczne rozstrzyganie konfliktów półek i usuwanie półek wymagają
kolejnego etapu. Migracja schematu nie usuwa danych.

## Automatyczna synchronizacja LAN
W Ustawieniach włącz automatyczną synchronizację. Kiedy aplikacja
jest otwarta, sprawdza połączenie po uruchomieniu, a następnie co
5 minut, tylko z wcześniej sparowanym komputerem. Najpierw wyszukuje
host po zapamiętanym identyfikatorze, potem próbuje ostatniego IP.
Każde połączenie wymaga indywidualnego klucza sparowanego urządzenia.
Wyświetlany jest ostatni stan próby.

W Windows nadal musisz ręcznie uruchomić udostępnianie LAN.
Nie ma synchronizacji po zamknięciu aplikacji ani pracy w tle.
Funkcja jest domyślnie wyłączona i można ją wyłączyć w dowolnej chwili.
Bluetooth i Supabase nie są potrzebne.

## Testy
- ISBN konkretnego wydania, Google Books, język, źródło, wybór okładek
- Zmiana półek w obie strony i równoczesny konflikt
- Kompilacja Android, desktop i testy JVM, w tym poprzednie etapy
