# Przegląd dostępnych zbiorów danych

**Krok na schemacie:** *wybór tematu na podstawie przeglądu dostępnych zbiorów danych*.

**Autor sekcji:** _(uzupełnij)_

## Wybór w skrócie

Wybraliśmy **TrashNet** (oryginalne archiwum z GitHuba autorów: 2 527 zdjęć, 6 klas). Kryterium było jedno: **najmniej problemów i najprostsza realizacja całego projektu**, od pobrania danych po film z telefonu. Nie zbieramy własnych zdjęć: model uczymy i oceniamy wyłącznie na TrashNet, a działanie w realnych warunkach sprawdzamy testami aplikacji i filmem. TrashNet nie jest najbardziej realistycznym zbiorem, ale ma najmniej rzeczy, które mogą pójść źle, a jego wady da się łatwo obejść i uczciwie opisać.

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
| pobranie w Colabie | ✅ 43 MB, jeden link | 657 MB | ręczne pobranie zipa z Kaggle (ok. 1,1 GB lub więcej) i wgranie na Google Drive |
| czas treningu (w notebooku jest ok. 50 treningów: kandydaci, 3 bramki po 5 powtórzeń, strojenie) | ✅ ok. 1,8 tys. zdjęć treningowych | ok. 3,3 tys. | ok. 8,6 tys., czyli kilka razy dłużej i ryzyko wyczerpania darmowego limitu GPU w Colabie |
| jednolitość danych | ✅ jeden format i rozmiar, jedno źródło | jeden rozmiar, jedno źródło | różne formaty, rozdzielczości i źródła, ok. 4% zdjęć oznaczonych przez autorów jako odstające |
| liczba klas | ✅ 6 | 9 (dwie podobne klasy organiczne) | 10, w tym klasy wymagające osobnej obsługi w aplikacji (baterie, ubrania, buty) |
| wiarygodność liczb w źródłach | ✅ liczby z README zgadzają się z plikami | artykuł i strona podają różne liczby | kolejne wersje artykułu podają różne liczby |
| czytelność wyjaśnialności (Grad-CAM) | ✅ jeden przedmiot na jasnym tle, łatwo ocenić, czy model patrzy na przedmiot | przedmioty przemieszane, trudniej ocenić | zależnie od zdjęcia |
| porównanie z literaturą | ✅ jeden z najczęściej używanych zbiorów odpadów | jeden artykuł autorów | jeden artykuł autorów |
| podobieństwo do zdjęć z telefonu | ❌ zdjęcia "studyjne" | ❌ zdjęcia ze składowiska | ✅ telefony, tła domowe |
| klasa bio | ❌ brak | ✅ jest | ✅ jest |

TrashNet wygrywa we wszystkim, co wpływa na **wykonalność** projektu. Przegrywa w dwóch punktach: realizmie zdjęć i braku klasy bio. Oba da się obejść (niżej).

## Zgodność z wytycznymi projektu

Każde wymaganie prowadzącej sprawdziliśmy pod kątem tego, czy TrashNet daje na nie dobrą odpowiedź:

| Wymaganie | Co daje TrashNet | Ocena |
|---|---|---|
| dane: pliki graficzne | 2 527 zdjęć JPEG | ✅ |
| EDA: balans | największa klasa 4,3 razy liczniejsza od najmniejszej (paper 594, trash 137): jest o czym pisać i po co stosować wagi klas | ✅ |
| EDA: liczba klas | 6 klas, przypisanych do 4 pojemników | ✅ |
| EDA: jakość danych | konkretne znaleziska: 3 pary identycznych plików w różnych klasach (błędy etykiet), 11 par powtórzonych ujęć tego samego przedmiotu, jedno tło i jedne warunki (mała różnorodność) | ✅ |
| przetwarzanie wstępne: jak wpłynęło na wynik | zdjęcia mają proporcje 4:3, a sieć przyjmuje kwadrat: rozciąganie zniekształca przedmiot o 1/3, pasy zabierają miejsce, wycinanie ucina 1/4 szerokości. Jest realna różnica do zmierzenia (sekcja 6). Wynik "bez istotnego wpływu" też jest poprawną odpowiedzią | ✅ |
| augmentacja: jak wpłynęła | mały i jednolity zbiór to sytuacja, w której augmentacja ma najwięcej do zrobienia. Efekt mierzymy na zbiorze walidacyjnym (bramka 2), a w realnych warunkach sprawdzamy go testami aplikacji na telefonie (sekcja 12) | ✅ |
| strojenie: jak wpłynęło | trening trwa minuty, więc Optuna i weryfikacja na 5 powtórzeniach mieszczą się w jednej sesji Colaba | ✅ |
| bramki "czy wyniki i GreenAI się poprawiły" | tani trening pozwala na 5 powtórzeń każdego wariantu, więc decyzje bramek są pewniejsze mimo małego zbioru walidacyjnego (ok. 360 zdjęć) | ✅ |
| GreenAI w porównaniu do samochodu | tanie treningi pozwalają porównać 5 kandydatów (od Random Forest po EfficientNet) i pokazać, ile CO₂ kosztuje każdy etap | ✅ |
| xAI na przykładzie | jeden przedmiot na jasnym tle: na mapie Grad-CAM od razu widać, czy model patrzy na przedmiot, czy na tło | ✅ |
| wdrożenie na smartfon | 6 klas, mały model MobileNetV3 w TFLite | ✅ |
| film w czasie zbliżonym do rzeczywistego | **największe ryzyko:** zdjęcia studyjne, a kamera widzi kuchnię. Plan: nagrywamy na jasnym tle (biała kartka A3, jasny blat), jedno ujęcie na kolorowym tle jako uczciwy test. Jeśli testy aplikacji (sekcja 12) wypadną bardzo słabo, plan B: mocniejsza augmentacja jasności, kontrastu i kadrowania (wariant `strong`), a w dokumentacji opis jako błędna ścieżka i poprawka | ⚠️ ryzyko z planem |
| błędne ścieżki w dokumentacji | trzy gotowe już teraz (niżej) | ✅ |

**Decyzja ostateczna: TrashNet.** Garbage Dataset V2 lepiej pasuje do filmu, bo ma zdjęcia z telefonów na domowych tłach. Jest jednak wyraźnie bardziej rozbudowany: 10 klas zamiast 6, w tym baterie, ubrania i buty, które wymagają osobnej obsługi w aplikacji ("nie do kosza"). Do tego kilka razy dłuższe treningi i niejednolite dane z różnych źródeł. **Świadomie akceptujemy, że na obrazie z kamery model wytrenowany na TrashNet będzie działał gorzej niż na zbiorze testowym**, w zamian za znacznie prostszą realizację. Ten spadek pokażemy i opiszemy w testach aplikacji (sekcja 12) i we wnioskach.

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
| zdjęcia na jasnym, jednolitym tle | film nagrywamy głównie na jasnym tle (biała kartka A3, jasny blat), a jedno ujęcie na kolorowym tle pokazujemy jako uczciwy test. Augmentacja jasności i kontrastu (sekcja 7) oraz testy aplikacji na telefonie (sekcja 12) pokażą, ile to kosztuje |
| brak klasy bio | aplikacja obsługuje papier, szkło, metale i tworzywa oraz odpady zmieszane. Brak bio opisujemy jako ograniczenie, a jego dodanie (np. z RealWaste) jako możliwe rozszerzenie |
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
