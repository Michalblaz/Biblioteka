# Biblioteka

Katalog książek na Android i Windows (Kotlin Compose Multiplatform)
z lokalną bazą SQLite/SQLDelight. Motyw Atrament i mosiądz.

## M5.1 — pierwsza synchronizacja LAN
- Katalog książek, wydania, okładki, egzemplarze i wypożyczenia.
- Lista życzeń, czytanie, oceny, serie i kolekcje.
- Import danych z Open Library po ISBN; skaner kodów na Androidzie.
- **Dwukierunkowa wymiana nowych książek i półek przez prywatny LAN.**
- Na Windows uruchamiany na żądanie serwer i kod sesji.
- Android wpisuje adres IP i kod.
- Szyfrowanie treści AES-128-GCM; brak Supabase i serwera zewnętrznego.

Ograniczenia: bez Bluetooth i automatycznego wykrywania, bez synchronizacji
edycji istniejących rekordów, usuwania i lokalnych plików okładek.
Więcej: docs/M5_1_LAN.md.

Windows (JDK 21, Android SDK, Gradle):

    git checkout main
    git pull origin main
    .\gradlew.bat :desktopApp:run

Android APK:

    .\gradlew.bat :androidApp:assembleDebug
