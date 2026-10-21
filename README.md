# Biblioteka

Katalog książek na Android i Windows (Kotlin Compose Multiplatform)
z lokalną bazą SQLite/SQLDelight. Motyw Atrament i mosiądz.

## M5.2 — wykrywanie urządzeń i parowanie QR
- Katalog książek, wydania, okładki, egzemplarze i wypożyczenia.
- Lista życzeń, czytanie, oceny, serie i kolekcje.
- Import danych z Open Library po ISBN; skaner kodów na Androidzie.
- **Dwukierunkowa wymiana nowych książek i półek przez prywatny LAN.**
- Na Windows uruchamiany na żądanie serwer i kod sesji.
- Telefon może automatycznie wyszukać komputer w sieci przez UDP broadcast.
- Komputer pokazuje kod QR z adresem i losowym kluczem sesji; Android skanuje go aparatem (Google Play Services).
- Zapis ostatniego adresu IP lokalnie (bez przechowywania klucza).
- Ręczne wpisanie IP i kodu wciąż działa, nawet przy zablokowanym wyszukiwaniu.
- Szyfrowanie treści AES-128-GCM; brak Supabase i serwera zewnętrznego.

Ograniczenia: automatyczne wykrywanie wymaga zezwolenia na UDP port 18766 i może być blokowane przez router/zaporę; bez Bluetooth, bez synchronizacji
edycji istniejących rekordów, usuwania i lokalnych plików okładek.
Więcej: docs/M5_2_WYKRYWANIE_QR.md oraz docs/M5_1_LAN.md.

Windows (JDK 21, Android SDK, Gradle):

    git checkout main
    git pull origin main
    .\gradlew.bat :desktopApp:run

Android APK:

    .\gradlew.bat :androidApp:assembleDebug
