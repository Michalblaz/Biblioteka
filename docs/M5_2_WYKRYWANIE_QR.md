# M5.2 — automatyczne wykrywanie komputerów i kod QR

## Korzystanie
1. Uruchom Bibliotekę na Windows oraz Androidzie.
2. Windows → Synchronizacja LAN → Uruchom na komputerze.
3. Komputer pokaże listę adresów LAN, kod sesji i kod QR. Jeśli posiada
   kilka interfejsów sieciowych, wybierz odpowiedni adres nad QR.
4. Android → Synchronizacja LAN → **Skanuj kod QR z komputera**.
   Formularz IP i kod sesji zostanie automatycznie uzupełniony.
5. Alternatywnie wybierz **Znajdź komputer w sieci** i dotknij znalezionego
   komputera, aby wypełnić jego adres IP. Kod sesji możesz przepisać ręcznie.
6. Kliknij **Wymień nowe książki i półki**.

## Protokół odnajdywania
- Windows udostępnia UDP 18766 *tylko gdy host LAN jest aktywny*.
- Klient rozgłasza krótki znacznik do 255.255.255.255:18766.
- Komputer odpowiada publiczną nazwą i nadawczym adresem IP.
- **Odpowiedź nigdy nie zawiera tajnego klucza.** Wykrycie urządzenia
  nie jest autoryzacją; nadal trzeba użyć 128-bitowego kodu sesji.
- Wiele sieci firmowych, hotspotów, routerów z izolacją klientów i
  konfiguracji zapory Windows blokuje broadcast. Ręczny IP nadal działa.
- Nie przekierowuj portów 18765 (dane) ani 18766 (wyszukiwanie) do internetu.
- Na Windows firewall może poprosić o osobną zgodę na UDP w sieci prywatnej.

## Kod QR
- W Windows generowany lokalnie przez ZXing Core, bez serwera internetowego.
- Format: biblioteka-lan:v1:<IPv4>:<32-hex-secret>.
- Na Androidzie odczyt przez Google Code Scanner / Google Play services,
  bez własnego podglądu aparatu i bez żądania uprawnienia CAMERA.
- Kod jest jednorazową poświadczeniem tej sesji. Nie publikuj jego zdjęcia.
- Telefon zachowuje co najwyżej ostatni IPv4, **nie przechowuje sekretu**.

## Nadal w planie
- Trwałe parowanie poprzez osobne klucze urządzeń.
- Przesyłanie lokalnych zdjęć okładek, nowych wersji istniejących książek
  i propagacja usunięć z rozstrzyganiem konfliktów.
- Bluetooth Classic jako opcjonalna metoda bez routera.

### Testowane w CI
- Generowanie i parsowanie danych QR; blokowanie publicznych IP.
- UDP: aktywny desktopowy host odpowiada na wyszukiwanie, lecz nie
  udostępnia sekretu.
- Dotychczasowe testy szyfrowania, wymiany nowych książek i baz SQLDelight.
