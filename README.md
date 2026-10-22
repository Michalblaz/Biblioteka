# Biblioteka

## M8 — kopie bezpieczeństwa
- Zakładka Ustawienia → Kopie bezpieczeństwa: eksport i import ZIP.
- Archiwum zawiera katalog książek, kolekcje, historie wypożyczeń i okładki.
- Import jest niedestrukcyjny, zgłasza konflikty zamiast nadpisywać dane.
- Plik ZIP jest niezaszyfrowany: zabezpiecz go przed osobami trzecimi.
- Dokumentacja: docs/M8_KOPIE_BEZPIECZENSTWA.md


## M7 — lepsze ISBN i automatyczne LAN
- Wybór pasującego wydania i okładki spośród wyników Open Library i Google Books.
- Ochrona przed myleniem polskiego ISBN z angielską edycją.
- Synchronizacja zmian nazw i opisów istniejących półek.
- Opcjonalne automatyczne synchronizowanie ze sparowanym komputerem,
  kiedy Biblioteka jest otwarta, co 5 minut.
- Instrukcja: docs/M7_ISBN_SYNC.md


Prywatny katalog książek na Android i Windows (Kotlin / Compose Multiplatform).
Motyw Atrament i mosiądz; offline-first SQLite.

## Etap M6 — wygląd i ustawienia
- Zakładka Ustawienia w Windows i Android.
- 8 motywów: Atrament i mosiądz, Ametystowy, Neonowy cyber,
  Szmaragdowy, Nocny granat, Karmazynowy, Leśna magia i Lodowy błękit.
- Własne zdjęcie jako tło, podgląd i regulacja przyciemnienia.
- Własna ikona Biblioteki oraz opcja używania jej na zastępczych okładkach.
- Trwały, lokalny zapis motywu i zdjęć bez zmiany SQLite.
- Dokumentacja: docs/M6_USTAWIENIA_WYGLADU.md.

## Etap M5.5 — trwałe parowanie LAN
- Katalog książek, ISBN, serie, kolekcje, okładki, wypożyczenia i postęp czytania.
- Lokalna synchronizacja Android ⇄ Windows przez Wi-Fi/Ethernet, bez Supabase.
- Dodawanie, edycje i usunięcia książek, transmisja okładek oraz konflikty.
- Wykrywanie komputera i kod QR do **pierwszego sparowania**.
- Następne połączenia przez **zapamiętany klucz konkretnego telefonu**.
- Zapisane komputery na Androidzie; lista telefonów i cofanie dostępu Windows.
- Klucze chronione na Windows przez DPAPI, a na Androidzie przez Keystore.
- Możliwość skorzystania z połączenia jednorazowego bez trwałego parowania.

Bez automatycznej synchronizacji w tle: komputer musi uruchomić serwer LAN.
Bluetooth pomijamy. Nie ma jeszcze synchronizacji edycji istniejących półek.

Dokumentacja: docs/M5_5_TRWALE_PAROWANIE.md
Poprzednie etapy: docs/M5_4_KONFLIKTY_USUNIECIA.md

Windows:

    git checkout main
    git pull origin main
    .\gradlew.bat :desktopApp:run

Android:

    .\gradlew.bat :androidApp:assembleDebug
