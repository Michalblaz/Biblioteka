# M1.5 — zdjęcia okładek i katalog ISBN

## Co działa
- Dodawanie fotografii / pliku okładki przy tworzeniu i edycji książki
  albo dowolnego wydania. Dane są kopiowane do prywatnego katalogu aplikacji.
- Wybór okładki głównej spośród wydań działa jak wcześniej; pozostałe
  okładki są dostępne w szczegółach. Lista kart pokazuje zdjęcia.
- Dane sugerowane na podstawie ISBN przez Open Library Search API:
  tytuł, autorzy, wydawnictwo, rok pierwszej publikacji oraz okładka,
  o ile takie informacje występują w katalogu.
- Android: skaner EAN-13 przez Google Code Scanner i Usługi Google Play.
  Nie wymaga osobnego uprawnienia CAMERA dla aplikacji.
- Windows: ręczny ISBN lub skaner USB zachowujący się jak klawiatura.
- Pobrane z Internetu zdjęcia są kopiowane lokalnie przy zapisywaniu
  (gdy pobranie się powiedzie), więc działają też bez internetu.
- Ręcznie wybrane zdjęcia są kopiowane natychmiast; limit 8 MB.

## Ograniczenia
- Wyszukiwanie wymaga internetu; brak rekordu ISBN nie blokuje ręcznego dodania.
- Open Library udostępnia dane z różnych wydań i *rok pierwszej publikacji*,
  więc użytkownik musi sprawdzić rok i wydawcę.
- Katalog może nie mieć okładki albo zwrócić inną okładkę.
- Gdy pobranie okładki się nie powiedzie, zapisana zdalna referencja
  może wymagać dostępu do Internetu, dopóki obraz nie zostanie pobrany.
- Skaner aparatu wymaga Androida z Usługami Google Play i może doinstalować
  moduł skanowania przy pierwszym użyciu.
- Skany książek to EAN-13 (978/979); inne kody nie są ISBN.
- Zdjęcia nie trafiają do bazy SQLite jako BLOB — w bazie jest ścieżka
  cover:<UUID> do prywatnego pliku. Pliki nie są jeszcze automatycznie
  usuwane po usunięciu rekordu (sprzątanie nieużywanych zdjęć później).
- Przy użyciu starszych danych biblioteka zachowuje okładki zastępcze.

## Gdzie znajdują się zdjęcia?
- Windows: %LOCALAPPDATA%\Biblioteka\covers\*.img
- Android: filesDir/covers/*.img (prywatna pamięć aplikacji).

## Scenariusz testowy
1. Dodaj książkę z ISBN i kliknij „Pobierz dane po ISBN”.
2. Sprawdź i popraw uzyskane dane i ręcznie podmień okładkę.
3. Dodaj drugie wydanie z własną okładką, wybierz je jako główne.
4. Uruchom program ponownie — obie okładki i preferencja powinny pozostać.
5. Na Androidzie użyj przycisku skanowania aparatem i sprawdź populację ISBN.
