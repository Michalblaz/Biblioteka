# Biblioteka

## Instalacja bez Android Studio
Gotowe pliki Windows (instalator EXE/MSI lub wersja przenośna ZIP) i Android APK
można pobrać w **[GitHub Actions — Instalatory](https://github.com/Michalblaz/Biblioteka/actions/workflows/packages.yml)**.
Pełna instrukcja i informacje o bezpiecznych aktualizacjach:
[Instalacja bez debugowania](docs/INSTALACJA_BEZ_DEBUGOWANIA.md).


## M13 — ikona nr 3 i tryb okna
- Windows: domyślny pełny ekran, wybór Okno/Pełny ekran w Ustawieniach, F11/Esc.
- Ikona książki z motylami (nr 3) w launcherze Androida, oknie Windows i MSI.
- Bogatsze wizualnie otwieranie książki z przejściem w malowaną ilustrację.
- Instrukcja: docs/M13_OKNO_I_IKONA.md.

## M12 — animacja startowa i własna nazwa biblioteki
- Fioletowa książka otwierana w Compose oraz motyle wylatujące ze stron (Android i Windows).
- Opcjonalna nazwa biblioteki ustawiana lokalnie w Ustawieniach; bez nazwy nie wyświetla się napis.
- Przełącznik animacji startowej, domyślnie włączony.
- Instrukcja: docs/M12_ANIMACJA_STARTOWA.md.

## M10 — uruchamianie serwera z Windows
Opcjonalny automatyczny serwer LAN, kiedy Biblioteka jest otwarta,
bez konieczności pozostawiania okna synchronizacji.
Instrukcja: docs/M10_AUTOSTART_HOSTA.md.


## M9 + M11 — masowe ISBN, wirtualny regał i statystyki
- Kolejka masowego skanowania i zatwierdzania książek.
- Trzeci katalog danych: Biblioteka Narodowa z dokładnym filtrem ISBN i MARC.
- Wirtualne półki okładek oraz panel statystyk.
- Instrukcja: docs/M9_MASOWY_SKAN_REGAL.md.


## M8 — kopie zapasowe
Eksport oraz scalający import ZIP z katalogiem i okładkami w Ustawieniach.
Instrukcja: docs/M8_KOPIA_ZAPASOWA.md.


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
