# Przegląd dostępnych zbiorów danych

**Krok na schemacie:** *wybór tematu na podstawie przeglądu dostępnych zbiorów danych*.

**Autor sekcji:** _(uzupełnij)_

## Wybór w skrócie

Wybraliśmy **TrashNet** (oryginalne archiwum z GitHuba autorów: 2 527 zdjęć, 6 klas). Kryterium było jedno: **najmniej problemów i najprostsza realizacja całego projektu**, od pobrania danych po film z telefonu. TrashNet nie jest najbardziej realistycznym zbiorem, ale ma najmniej rzeczy, które mogą pójść źle, a jego wady da się łatwo obejść i uczciwie opisać.

## Kandydaci

| Zbiór | Zdjęcia | Klasy | Skąd zdjęcia | Pobieranie |
|---|---|---|---|---|
| **TrashNet** (Stanford, 2016) | 2 527 | 6: cardboard, glass, metal, paper, plastic, trash | pojedynczy przedmiot na jasnym tle, jedne warunki, wszystkie 512 x 384 px | plik ZIP z GitHuba (43 MB), bez konta |
| RealWaste (UCI, 2023) | 4 752 | 9: Cardboard, Food Organics, Glass, Metal, Miscellaneous Trash, Paper, Plastic, Textile Trash, Vegetation | odpady ze składowiska (Australia), 524 x 524 px | plik ZIP z UCI (657 MB), bez konta |
| Garbage Dataset V2 (Kaggle, 2026) | 12 259 wg artykułu (liczby w wersjach artykułu się różnią) | 10: battery, biological, cardboard, clothes, glass, metal, paper, plastic, shoes, trash | telefony, internet, zgłoszenia od społeczności; tła domowe; różne rozdzielczości i formaty | Kaggle, token API dla każdej osoby |
| Garbage Classification (Kaggle) | 15 150 | 12 (m.in. 3 rodzaje szkła, baterie, ubrania) | głównie zdjęcia z wyszukiwarek | Kaggle |
| TrashBox (2023) | 17 785 | 7 (m.in. medyczne, elektroodpady) | zdjęcia z internetu | GitHub |
| Drinking Waste Classification | ok. 9 640 | 4: puszki, szkło, PET, HDPE | jasne tło, tylko opakowania po napojach | Kaggle |

Odrzucone od razu: zbiory 2-3 klasowe (np. "organiczne / do recyklingu"), zbiory do wykrywania obiektów (TACO i podobne), zbiory podwodne i lotnicze.

## Porównanie trzech finalistów pod kątem trudności projektu

| Co może sprawić kłopot | TrashNet | RealWaste | Garbage Dataset V2 |
|---|---|---|---|
| pobranie w Colabie | ✅ 43 MB, jeden link | 657 MB | token Kaggle dla każdej osoby w zespole, ok. 1,1 GB przy każdej nowej sesji Colaba |
| czas treningu (w notebooku jest ok. 35 treningów) | ✅ ok. 1,8 tys. zdjęć treningowych | ok. 3,3 tys. | ok. 8,6 tys., czyli kilka razy dłużej i ryzyko wyczerpania darmowego limitu GPU w Colabie |
| jednolitość danych | ✅ jeden format i rozmiar, jedno źródło | jeden rozmiar, jedno źródło | różne formaty, rozdzielczości i źródła, ok. 4% zdjęć oznaczonych przez autorów jako odstające |
| liczba klas | ✅ 6 | 9 (dwie podobne klasy organiczne) | 10 |
| wiarygodność liczb w źródłach | ✅ liczby z README zgadzają się z plikami | artykuł i strona podają różne liczby | kolejne wersje artykułu podają różne liczby |
| czytelność wyjaśnialności (Grad-CAM) | ✅ jeden przedmiot na jasnym tle, łatwo ocenić, czy model patrzy na przedmiot | przedmioty przemieszane, trudniej ocenić | zależnie od zdjęcia |
| porównanie z literaturą | ✅ jeden z najczęściej używanych zbiorów odpadów | jeden artykuł autorów | jeden artykuł autorów |
| podobieństwo do zdjęć z telefonu | ❌ zdjęcia "studyjne" | ❌ zdjęcia ze składowiska | ✅ telefony, tła domowe |
| klasa bio | ❌ brak | ✅ jest | ✅ jest |

TrashNet wygrywa we wszystkim, co wpływa na **wykonalność** projektu. Przegrywa w dwóch punktach: realizmie zdjęć i braku klasy bio. Oba da się obejść (niżej).

## Co sprawdziliśmy na prawdziwych danych

Uruchomiliśmy sekcje 1-5.1 notebooka (pobranie, EDA, czyszczenie, podział, baseline Random Forest) na oryginalnym archiwum TrashNet:

| Sprawdzenie | Wynik |
|---|---|
| liczba plików | 2 527, zgodnie z README autorów |
| uszkodzone pliki | 0 |
| formaty i rozmiary | wszystkie JPEG RGB, wszystkie 512 x 384 px |
| liczebność klas | paper 594, glass 501, plastic 482, metal 410, cardboard 403, trash 137 |
| niezbalansowanie | największa klasa 4,3 razy liczniejsza od najmniejszej |
| identyczne pliki w różnych klasach | **3 pary**: `glass115` = `metal91`, `glass176` = `plastic152`, `glass389` = `plastic332`. Usuwamy wszystkie 6 plików, bo nie wiadomo, która etykieta jest dobra |
| powtórzone ujęcia tego samego przedmiotu | 11 par (głównie gazety i tacki aluminiowe). Nie usuwamy ich, tylko grupujemy, żeby trafiły do jednego zbioru przy podziale |
| zdjęć po czyszczeniu | 2 521 |
| wstępny baseline: Random Forest na samych histogramach kolorów | ok. 76% accuracy, macro-F1 ok. 0,75 na walidacji. Zadanie jest wyraźnie wykonalne, a sieci CNN mają co poprawiać |

### Błędne ścieżki, które już mamy do dokumentacji

1. **Wersja TrashNet z Hugging Face (`garythung/trashnet`) ma każde zdjęcie dwukrotnie.** W każdej klasie jest dokładnie 2 razy więcej zdjęć niż w oryginale (5 054 zamiast 2 527). Bez czyszczenia te same zdjęcia trafiłyby do treningu i testu, a wynik byłby zawyżony. Dlatego pobieramy oryginalne archiwum z GitHuba.
2. **Pierwsza metoda szukania duplikatów skleiła 168 różnych zdjęć w jedną grupę.** Odcisk dHash 8x8 z progiem 5 bitów nie odróżnia zdjęć o jasnym, jednolitym tle. Pomógł większy odcisk (16x16) połączony z porównaniem miniatur kolorów: największa grupa ma teraz 3 zdjęcia i wszystkie to rzeczywiście ten sam przedmiot.
3. **Zmiana wyboru zbioru.** Rozważaliśmy RealWaste (klasa bio, bezpośrednie pobieranie) i Garbage Dataset V2 (zdjęcia z telefonów). Odrzuciliśmy je, gdy kryterium stała się prostota realizacji: wyższy realizm nie rekompensował dłuższego treningu, niejednolitych danych i niespójnych liczb w źródłach.

## Wady TrashNet i jak je obchodzimy

| Wada | Co robimy |
|---|---|
| zdjęcia na jasnym, jednolitym tle | film nagrywamy głównie na jasnym tle (biała kartka A3, jasny blat), a jedno ujęcie na kolorowym tle pokazujemy jako uczciwy test. Augmentacja jasności i kontrastu (sekcja 7) oraz test na własnych zdjęciach (sekcja 9.1) pokażą, ile to kosztuje |
| brak klasy bio | aplikacja obsługuje papier, szkło, metale i tworzywa oraz odpady zmieszane. Brak bio opisujemy jako ograniczenie, a jego dodanie z własnych zdjęć jako możliwe rozszerzenie |
| mała klasa `trash` (137 zdjęć) | wagi klas w treningu, ocena przez macro-F1, kilka ziaren losowości w eksperymentach |
| mały zbiór | transfer learning z wag ImageNet; dla GreenAI to zaleta, bo każdy trening jest tani |

## Przypisanie klas do pojemników

| Klasa TrashNet | Frakcja | Pojemnik |
|---|---|---|
| paper, cardboard | Papier | niebieski |
| glass | Szkło | zielony (kolorowe) / biały (bezbarwne) |
| metal, plastic | Metale i tworzywa sztuczne | żółty |
| trash | Odpady zmieszane | czarny |

## Źródła

- TrashNet: M. Yang, G. Thung, *Classification of Trash for Recyclability Status*, Stanford CS229 (2016), https://github.com/garythung/trashnet (archiwum `data/dataset-resized.zip`); liczebność klas z README (kopia): https://ost.ecosyste.ms/projects/20264
- Liczebność klas TrashNet na Hugging Face: karta modelu https://huggingface.co/tribber93/my-trash-classification
- Single, S., Iranmanesh, S., Raad, R. (2023). *RealWaste* [Dataset]. UCI Machine Learning Repository. https://doi.org/10.24432/C5SS4G
- *The Garbage Dataset (GD): A Multi-Class Image Benchmark for Automated Waste Segregation*, arXiv:2602.10500, https://arxiv.org/abs/2602.10500
- Przegląd zbiorów odpadów: https://github.com/AgaMiko/waste-datasets-review
- Garbage Classification (12 klas), opis: https://gts.ai/dataset-download/garbage-classification-dataset/
