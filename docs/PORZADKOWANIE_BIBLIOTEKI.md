# Porządkowanie biblioteki

Nowa zakładka **Porządkowanie** na komputerze i Androidzie ma dwa widoki:

- **Brakujące dane**: sprawdza autora, ISBN, wydawnictwo, rok, okładkę i numer tomu, jeśli książka jest częścią serii. Kliknięcie pozycji otwiera jej edycję.
- **Duplikaty**: pokazuje powtarzające się ISBN (łącznie z odpowiednimi ISBN-10/13) i identyczne tytuły tego samego autora. Wyniki to ostrzeżenia, nie automatyczne łączenie.

W formularzu dodawania/edycji można wpisywać własne gatunki i tagi oddzielone przecinkami. W katalogu dostępne są filtry po tych danych oraz wyszukiwanie tekstowe.
Liczba etykiet i ich długość mają rozsądne ograniczenia dla szybkości i bezpieczeństwa.

**Trwałość danych:** gatunki i tagi są zapisane w tabeli `book_labels` przez migrację 7. Migrowanie istniejącej bazy nie usuwa książek.
Nowe etykiety są uwzględniane w kopiach zapasowych i synchronizacji LAN. Książki bez etykiet zachowują dotychczasowe hashe synchronizacji. Dobrze zaktualizować aplikację na obydwu urządzeniach przed aktywną wymianą książek z nowymi etykietami.

**Optymalizacja i bezpieczne porządki:** usunięto nieużywaną grafikę startową Compose, ikony z pierwotnego szablonu Androida i przykładowe klasy Greeting/Platform oraz testy szablonu. Pozostały obecne ikony Biblioteki, kod aplikacji, testy rzeczywistych funkcji, zasoby okładek, pełna historia migracji i dokumentacja.

Nie usuwano danych użytkownika, historii wypożyczeń ani plików zapisanych okładek. Porządkowanie zasobów usuwa wyłącznie potwierdzone pozostałości szablonu.
