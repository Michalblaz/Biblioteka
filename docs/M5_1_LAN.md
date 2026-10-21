# M5.1 — lokalna wymiana danych LAN Android ⇄ Windows

Pierwszy działający etap nie wymaga Supabase, kont ani Bluetooth.
Windows: wybierz Synchronizacja LAN, naciśnij Uruchom na komputerze.
Android: wybierz Synchronizacja LAN, wpisz IP komputera i kod tej sesji,
naciśnij Wymień nowe książki i półki.

Transferowane informacje: tytuły, autorzy, serie, wydania, egzemplarze,
statusy czytania, wypożyczenia i przynależność do półek.
Dane są przesyłane w dwie strony i importowane wyłącznie jeśli ich
identyfikator nie występuje już w lokalnej bibliotece.
Import działa transakcyjnie i bez duplikatów. Istniejące rekordy
nigdy nie są nadpisywane, także jeśli edytowano je na drugim urządzeniu.

## Ochrona połączenia
- Windows uruchamia serwer tylko na żądanie w otwartym oknie synchronizacji.
- Port TCP 18765, losowy 128-bitowy kod sesji, szyfrowanie AES-128-GCM.
- Telefon łączy się tylko z prywatnym IPv4 (10.x, 172.16–31.x, 192.168.x).
- Kod nie jest wysyłany jawnie, zawartość żądań jest zaszyfrowana.
- HTTP ujawnia metadane transportu; brak jeszcze uwierzytelnionego TLS,
  identyfikacji urządzeń i automatycznego wykrywania.
- W AndroidManifest włączono HTTP na potrzeby transportu LAN.
- Dopuszczaj połączenie w zaporze Windows tylko w sieci prywatnej.
- NIE przekierowuj portu 18765 do publicznego internetu.

## Świadome ograniczenia
- Na razie nowe książki i półki, bez propagacji zmian istniejących,
  usunięć i rozwiązywania konfliktów.
- Lokalne pliki okładek nie są kopiowane między urządzeniami:
  po imporcie takiego wydania pojawi się zastępcza okładka.
- Brak automatycznego wykrywania, trwałego sparowania i Bluetooth.
- Kodu należy użyć ponownie przy uruchomieniu następnej sesji.
- Limit transferu około 3 MB JSON oraz 5 MB zaszyfrowanego żądania.

## Ręczny test
1. Dodaj osobną książkę na Windows i na telefonie.
2. Na komputerze włącz hosta i przepisz IP oraz kod.
3. Na Androidzie kliknij Wymień nowe książki i półki.
4. Obie książki powinny być dostępne na obu urządzeniach.
5. Ponów synchronizację: żadna książka nie powinna się zdublować.
6. Zmień tytuł istniejącej książki na Androidzie: lokalna zmiana
   ma pozostać nietknięta po kolejnym połączeniu.

Kolejny etap: trwałe parowanie, mDNS, synchronizacja modyfikacji,
zdjęć okładek, historii usuwania; następnie opcjonalny transport Bluetooth.
