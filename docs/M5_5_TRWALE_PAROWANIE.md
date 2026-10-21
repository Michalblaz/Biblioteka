# M5.5 — trwałe parowanie Android ↔ Windows (LAN)

## Pierwsze uruchomienie
1. Uruchom udostępnianie w Bibliotece na Windows, będąc w prywatnej sieci.
2. W aplikacji Android zeskanuj kod QR albo wpisz IP i 32-znakowy kod sesji.
3. Naciśnij **Zaufaj temu komputerowi na stałe**. Potwierdzenie powstanie
   dopiero po poprawnej odpowiedzi komputera.
4. Od tej chwili telefon używa osobnego, losowego identyfikatora i klucza
   128-bit, NIE jednorazowego klucza QR.
5. Kolejny raz uruchom Bibliotekę na Windows, aktywuj udostępnianie,
   a w telefonie wybierz swój zapisany komputer i Synchronizuj.
   Nie trzeba już skanować QR.

## Uprawnienia i przechowywanie
- Każdy telefon posiada własne poświadczenie. Host autoryzuje pojedyncze
  urządzenia przed odszyfrowaniem synchronizacji i transferu okładek.
- Połączenie skanerem QR jest zgodą na utworzenie trwałego sparowania.
  Przechwycony aktywny kod QR pozwala na parowanie — nie udostępniaj go.
- Android chroni zapisane klucze przez systemowy **Android Keystore**:
  zaszyfrowany AES-GCM zapis w prywatnych preferencjach aplikacji.
- Windows chroni zapamiętane klucze przez **DPAPI** powiązany z kontem
  zalogowanego użytkownika (JNA Crypt32).
- Linux w CI używa osobnego awaryjnego zapisu deweloperskiego:
  AES-GCM i plik klucza dostępny tylko dla użytkownika. Nie jest to
  zamiennik Windows DPAPI w produkcji.
- Kody parowania i klucze nie są wysyłane w ogłoszeniach UDP.
  Rekord serwera ogłasza tylko identyfikator hosta (niebędący sekretem)
  i nazwę; telefon dopasowuje je do zaufanego wpisu.
- Przy zmianie IP można wyszukać komputer i wybrać rozpoznany wpis.
  Nowe IP jest zapisywane dopiero po udanej szyfrowanej synchronizacji.
- Windows: **Sparowane telefony → Odbierz dostęp**. Następna próba
  synchronizacji przez zapisany klucz telefonu zostanie odrzucona.
- Android: **Moje sparowane komputery → Zapomnij** usuwa lokalny klucz.
  Aby całkowicie wycofać dostęp, odbierz go także na komputerze.
- Brak limitu czasu dla sparowanego klucza; użytkownik sam cofa dostęp.
  Każdy pojedynczy kod QR jest losowy, zmienia się po zamknięciu okna,
  a ponowne przesłanie tej samej prośby parowania jest blokowane.

## Ograniczenia
- Udostępnianie nadal wymaga ręcznego włączenia na Windows i działającej
  aplikacji. **Automatyczna synchronizacja w tle nie jest jeszcze włączona.**
- Nie dodajemy Supabase ani Bluetooth; synchronizacja działa wyłącznie LAN.
- Kanał przesyła pakiety AES-GCM przez HTTP, nie obsługuje jeszcze
  TLS, sekwencji/numerów wiadomości ani ochrony przed replay wszystkich
  rodzajów żądań. Tylko zaufane prywatne sieci.
- Użytkownik Windows / Android może utracić sparowanie po reinstalacji
  aplikacji, usunięciu kluczy systemowych lub zmianie profilu systemu.
- Dotychczasowa baza książek SQLite nie jest modyfikowana.

## Automatyczne testy
- Pierwsze parowanie losowym kluczem QR, wymiana danych przez klucz sparowany.
- Ponowny start serwera z nowym kluczem QR i ponowne połączenie bez QR.
- Próba z podmienionym kluczem, odebranie dostępu, blokada powtórnego
  żądania parowania, kompatybilność wcześniejszego tymczasowego połączenia.
