# Biblioteka

Prywatny katalog książek na **Androida i Windows**, Kotlin i Compose Multiplatform.
Docelowo: konto i synchronizacja z Supabase.

## Aktualny stan — M1.5

- Wspólny motyw **Atrament i mosiądz**.
- Lokalna baza SQLite/SQLDelight z książkami, wydaniami i egzemplarzami.
- Dodawanie/edycja/usuwanie książek i osobnych wydań.
- **Prawdziwe okładki:** wybór obrazów z dysku na Windows lub galerii na Androidzie,
  przegląd różnych wydań i wybór głównej okładki.
- **Import po ISBN:** pobieranie sugestii z Open Library i możliwość poprawienia danych.
- **Skanowanie kodu książki:** Android z Usługami Google Play; Windows obsługuje ręczny
  ISBN albo skaner USB wprowadzający cyfry jak klawiatura.
- Okładki z Internetu są lokalnie zapisywane przy dodaniu/edytowaniu, jeżeli
  pobieranie się powiedzie.

**Nadal brakuje:** logowania, synchronizacji urządzeń, kosza i osobnych danych
wypożyczeń; pokrycie polskich ISBN i dostępność prawidłowych okładek jest zmienne.

Dokumentacja: [okładki/ISBN](docs/M1_5_OKLADKI_ISBN.md),
[edycja](docs/M1_4_EDYCJA.md).

## Moduły

- shared — wspólny UI, modele, lokalne repozytorium.
- androidApp — aplikacja na Androida.
- desktopApp — aplikacja Windows/JVM.

## Uruchamianie (Windows, JDK 21)

~~~powershell
.\gradlew.bat :desktopApp:run
.\gradlew.bat :androidApp:assembleDebug
.\gradlew.bat :shared:jvmTest
~~~

Utworzone wcześniej dane w biblioteka.db nie wymagają migracji.
