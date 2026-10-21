# M2 — lista życzeń i postęp czytania

## Funkcje
- Osobne zakładki Moja biblioteka, Lista życzeń, Aktualnie czytam.
- Książki tylko na liście życzeń można dodać bez fizycznego egzemplarza.
- Statusy: nieczytana, czytam, przeczytana, odłożona.
- Postęp w stronach i procentach oraz ocena 0–5.
- Wyszukiwanie po serii, sortowanie tytułu, autora i liczby egzemplarzy.
- Zapis lokalny w SQLite, migracja z v1 do v2.
- Test migracji istniejących książek i zapisu postępu po restarcie.

## Bezpieczne aktualizowanie
Dane dotychczasowej biblioteki zostają zachowane.
Pierwsze uruchomienie aktualizuje schemat bazy bez usuwania wpisów.
Dla starych rekordów status początkowy to nieczytana, a życzenia są wyłączone.

## Następne kroki
System wypożyczeń, serie i kolekcje, Supabase Auth i synchronizacja Android–Windows.
