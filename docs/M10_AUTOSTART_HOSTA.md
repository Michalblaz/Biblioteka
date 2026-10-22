# M10 — automatyczne uruchamianie serwera Biblioteki na Windows

W Ustawieniach Windows dostępna jest opcja
**Automatycznie uruchamiaj serwer LAN na Windowsie**.

- Domyślnie wyłączona; bez zgody użytkownika aplikacja nie otwiera portu.
- Po włączeniu serwer startuje razem z otwartą Biblioteką na Windowsie.
- Nie trzeba utrzymywać otwartego okna Synchronizacja LAN.
- Zamknięcie aplikacji wyłącza serwer.
- Połączenia nadal muszą używać sparowanego klucza telefonu albo
  jednorazowego klucza sesji udostępnionego w interfejsie.
- W oknie Synchronizacja LAN można nadal obejrzeć kod QR, IP i
  zarządzać zaufanymi telefonami.
- Na Androidzie opcja uruchamiania serwera jest ukryta.
- Funkcję można w każdej chwili wyłączyć bez utraty parowania.
- Zmiana jest przechowywana w lokalnych Ustawieniach (bez migracji SQLite).

**Bezpieczeństwo**: serwer uruchamiaj tylko w zaufanej sieci prywatnej.
Nie przekierowuj TCP 18765 ani UDP 18766 na publiczny Internet.
Automatyczne uruchamianie działa tylko podczas pracy aplikacji,
nie jako usługa Windows i nie w stanie zamkniętym.

Automatyczna synchronizacja telefonu z komputerem jest nadal
oddzielną, opcjonalną funkcją (domyślnie wyłączoną).
W testach weryfikujemy zachowanie ustawienia po serializacji
oraz wcześniejsze testy startu i zamykania serwera LAN.
