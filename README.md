# Biblioteka

Katalog książek na Android i Windows (Kotlin Compose Multiplatform),
z lokalną bazą SQLite/SQLDelight i motywem Atrament i mosiądz.

## Aktualne funkcje — M5.3
- Książki, wydania, okładki, egzemplarze, wypożyczenia, serie, półki.
- Lista życzeń, postęp czytania, oceny.
- Import danych po ISBN i skanowanie ISBN na Androidzie.
- Dwukierunkowa synchronizacja LAN: dodawanie książek oraz
  bezpieczne aktualizowanie już istniejących.
- Wyświetlanie konfliktów, gdy dwie strony zmieniły tę samą książkę.
- Przesyłanie pełnych okładek (do 8 MiB każda) jako osobne szyfrowane
  żądania; stabilne referencje cover:UUID.
- Wykrywanie urządzeń, kod QR na Windows, skanowanie Android, ręczne IP.
- Lokalna praca bez chmury i konta, aktualizacja SQLite v4→v5.

Nie ma jeszcze: przesyłania usunięć, przycisków ręcznego wyboru zwycięskiej
wersji w konflikcie, pełnej synchronizacji metadanych kolekcji, trwałego
parowania urządzeń i Bluetooth.

Dokumentacja: [M5.3](docs/M5_3_SYNC_ZMIAN_I_OKLADEK.md),
[M5.2](docs/M5_2_WYKRYWANIE_QR.md), [M5.1](docs/M5_1_LAN.md).

Windows (JDK 21 i Android SDK):

    git checkout main
    git pull origin main
    .\gradlew.bat :desktopApp:run

Android debug:

    .\gradlew.bat :androidApp:assembleDebug
