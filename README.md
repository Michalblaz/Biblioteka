# Biblioteka

Prywatny katalog książek na Android i Windows w Kotlin / Compose Multiplatform.
Motyw Atrament i mosiądz; offline-first SQLite.

## M5.4 — synchronizacja zmian, usunięć i konflikty
- Katalog książek, wydania, zdjęcia okładek, egzemplarze, wypożyczenia,
  serie, kolekcje, lista życzeń i postęp czytania.
- ISBN przez Open Library i skaner na Androidzie.
- LAN Android ↔ Windows przez Wi-Fi/Ethernet, bez Supabase i konta.
- Wykrywanie komputera w LAN, QR i ręczne połączenie kodem sesji.
- Dwukierunkowe dodawanie i aktualizowanie książek, transfer okładek.
- **Trwałe znaczniki usunięć** bez wskrzeszania usuniętych książek.
- **Ręczne rozwiązywanie konfliktów** z wyborem lokalnej/zdalnej wersji
  i potwierdzeniem operacji; wybór lokalnej jest warunkowo wysyłany.
- Migracje SQLite do v6 bez wymazywania dotychczasowej biblioteki.

Nie synchronizuje jeszcze zmian nazw istniejących półek. Trwałe parowanie
bez kodu QR planowane osobno. Bluetooth nie jest planowany.

Dokumentacja:
- docs/M5_4_KONFLIKTY_USUNIECIA.md
- docs/M5_3_SYNC_ZMIAN_I_OKLADEK.md
- docs/M5_2_WYKRYWANIE_QR.md

Windows (JDK 21 i Android SDK):

    git checkout main
    git pull origin main
    .\gradlew.bat :desktopApp:run

Android debug APK:

    .\gradlew.bat :androidApp:assembleDebug
