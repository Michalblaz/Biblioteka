# M5.4 — synchronizacja usunięć i ręczne rozwiązywanie konfliktów

## Co działa
- Usunięta lokalnie książka zapisuje trwały znacznik w SQLite.
- Znaczniki są wymieniane dwukierunkowo w zaszyfrowanych pakietach LAN.
- Druga aplikacja usuwa książkę tylko wtedy, gdy jej kopia odpowiada
  wersji, której usunięcie uzgodniono; w przeciwnym razie zgłasza konflikt.
- Zapobiegamy ponownemu importowi usuniętych wcześniej książek.
- Aktywne wypożyczenia blokują propagację usunięcia, podobnie jak lokalne usunięcie.
- Konflikty przechowywane są w SQLite, dzięki czemu nie giną po zamknięciu aplikacji.
- W oknie Synchronizacja LAN wyświetlane są obie strony konfliktu, również
  wtedy, gdy jedna z książek została usunięta.
- **Zachowaj moją**: zapisujemy warunkową decyzję do wysłania w kolejnej sesji.
  Drugie urządzenie ją zastosuje wyłącznie, jeśli jego wersja nie zmieniła
  się od chwili wykrycia konfliktu. W przeciwnym razie odmówi nadpisania.
- **Użyj zdalnej**: świadomie zastępujemy książkę zapamiętaną wersją drugiego
  urządzenia, z potwierdzeniem w interfejsie.
- Protokół synchronizacji to v2; **obie aplikacje muszą być zaktualizowane**.
- Migracja SQLite v5 → v6 zachowuje dotychczasową bibliotekę.

## Ograniczenia i bezpieczeństwo
- Konflikty są rozstrzygane na poziomie całej książki, razem z wydaniami,
  egzemplarzami, statusem, wypożyczeniami i przynależnością do półek.
- To nie jest scalanie pojedynczych pól.
- Wybór wersji zdalnej może usunąć lokalne zmiany i historię książki;
  aplikacja pokazuje ostrzeżenie. Warto wykonać kopię bazy przed pierwszym
  połączeniem urządzeń.
- Nie synchronizujemy jeszcze edycji nazw/opisów już istniejących kolekcji.
- Trwałe parowanie bez powtarzania kodu QR pozostaje następnym etapem.
- Bluetooth usunięto z planu zgodnie z decyzją użytkownika.
- Porty TCP 18765 i UDP 18766 służą tylko do prywatnej sieci LAN.

## Test ręczny
1. Dodaj książkę na komputerze i zsynchronizuj ją z telefonem.
2. Usuń ją na telefonie. Synchronizuj — komputer powinien ją usunąć.
3. Zmień inną książkę na komputerze, a na telefonie usuń ją.
4. Po synchronizacji powinien pojawić się konflikt usunięcie/edycja.
5. W oknie LAN wybierz lokalną lub zdalną wersję i potwierdź.
6. Po decyzji „Zachowaj moją” ponownie synchronizuj; jeśli drugie
   urządzenie zdążyło się zmienić, aplikacja nie może go nadpisać.
7. Sprawdź, że po restarcie niezakończone konflikty nadal są widoczne.

## Testy automatyczne
- Zgodna propagacja usunięcia, brak przypadkowego odtworzenia.
- Usunięcie kontra lokalna edycja, trwałość konfliktu.
- Warunkowa zgoda na wybraną wersję oraz odmowa po nowszej edycji.
- Ochrona aktywnie wypożyczonego egzemplarza.
- Dotychczasowe testy okładek, SQLite, Windows i Androida.
