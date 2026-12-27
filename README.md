# Tunel (NeoForge 1.21.1)

Stan przodem do gory, na poziomie, na ktorym ma byc podloga tunelu.

| Komenda | Co robi |
|---|---|
| `/tunel 5 5` | szerokosc i wysokosc, mod sam mierzy dlugosc |
| `/tunel 5 5 80` | to samo, ale dlugosc podajesz sam |
| `/tunel start` | kopie |
| `/tunel start droga` | kopie i kladzie droge z gladkiego kamienia |
| `/tunel stop` | przerywa, urobek trafia do beczki |
| `/tunel cofnij` | przywraca gore (tylko ostatni tunel, do restartu serwera) |

Ustawienia: `config/tunel-common.toml`.

## Budowanie pliku .jar
- GitHub: wrzuc wszystkie pliki do repozytorium (razem z folderem `.github`), wejdz w Actions, otworz ostatni Build i pobierz `tunel-mod`.
- Komputer z Java 21: `gradlew.bat build` (Windows) albo `sh gradlew build`. Plik bedzie w `build/libs`.
