# Przegląd dostępnych zbiorów danych

**Krok na schemacie:** *wybór tematu na podstawie przeglądu dostępnych zbiorów danych*.

**Autor sekcji:** _(uzupełnij)_

## Czego szukaliśmy

Aplikacja ma rozpoznawać pojedynczy odpad z aparatu telefonu i wskazywać pojemnik. Kryteria wyboru zbioru:

| Kryterium | Dlaczego |
|---|---|
| zdjęcia możliwie podobne do tego, co zobaczy telefon | model uczony na "studyjnych" zdjęciach gorzej działa w kuchni, a ocenę weryfikuje film z działania na żywo |
| ok. 5-10 klas, które da się przypisać do polskich pojemników | aplikacja ma wskazywać frakcję, a nie tylko materiał |
| kilka do kilkunastu tysięcy zdjęć | wystarczy do transfer learningu, a trening w Colabie trwa minuty, więc strojenie i pomiary GreenAI są tanie |
| pobieranie w Colabie | każdy w zespole może uruchomić notebook od zera (konto Kaggle jest w porządku) |
| coś do pokazania w EDA (niezbalansowanie, jakość) | prowadząca pyta wprost o balans, liczbę klas i jakość danych |

## Porównanie kandydatów

| Zbiór | Zdjęcia | Klasy | Skąd zdjęcia | Pobieranie |
|---|---|---|---|---|
| **Garbage Dataset (GD) V2** (Kaggle, artykuł 2026) | 12 259 po oczyszczeniu (wg artykułu) | 10: battery, biological, cardboard, clothes, glass, metal, paper, plastic, shoes, trash | zdjęcia z telefonów (m.in. aplikacja DWaste), z internetu i od społeczności; tła domowe | Kaggle (konto) |
| RealWaste (UCI, 2023) | 4 752 | 9: Cardboard, Food Organics, Glass, Metal, Miscellaneous Trash, Paper, Plastic, Textile Trash, Vegetation | prawdziwe odpady z audytu na składowisku (Australia), 524 x 524 px | bezpośredni ZIP z UCI |
| TrashNet (Stanford, 2016) | 2 527 | 6: cardboard, glass, metal, paper, plastic, trash | pojedynczy przedmiot na białym tle, jedne warunki | GitHub / Hugging Face |
| Garbage Classification (Kaggle) | 15 150 | 12: paper, cardboard, biological, metal, plastic, green/brown/white glass, clothes, shoes, battery, trash | głównie zdjęcia z wyszukiwarek internetowych | Kaggle (konto) |
| TrashBox (2023) | 17 785 | 7: medical, e-waste, plastic, paper, metal, glass, cardboard | zdjęcia z internetu | GitHub |
| Drinking Waste Classification | ok. 9 640 | 4: puszki, szkło, PET, butelki HDPE | jasne tło | Kaggle |

Odrzucone od razu: zbiory 2-3 klasowe (np. "organiczne / do recyklingu") za mało szczegółowe dla pojemników, zbiory do wykrywania obiektów (TACO i podobne), zbiory podwodne i lotnicze.

## Wybór: Garbage Dataset V2

1. **Zdjęcia najbardziej podobne do użycia aplikacji.** Duża część to zdjęcia z telefonów na domowych tłach: w próbce 500 zdjęć autorzy policzyli podłogi w domu (35%), ziemię na zewnątrz (28%) i stoły lub blaty (22%). Na filmie pokażemy aparatowi właśnie butelkę na stole czy puszkę na podłodze.
2. **Najwięcej danych spośród sensownych kandydatów** (ok. 12 tys. zdjęć), więc model lepiej uogólnia, a trening nadal mieści się w Colabie.
3. **Klasy pokrywają wszystkie pojemniki**, w tym bio, oraz odpady, które **nie trafiają do kosza** (baterie, tekstylia). Aplikacja może więc też ostrzec "nie wyrzucaj tego".
4. **Autorzy już wyczyścili zbiór:** usunęli dokładny duplikat i ok. 1 360 prawie-duplikatów, zdjęcia ze znakami wodnymi, przezroczyste i nie-RGB.
5. **Gotowy punkt odniesienia, także dla GreenAI.** Autorzy mierzyli emisję tym samym narzędziem co my (CodeCarbon). Ich najlepszy model, EfficientNetV2-S, osiągnął ok. 96% accuracy, a MobileNet tylko ok. 67-70%, bez wyjaśnienia dlaczego. Porównanie naszej MobileNetV3 z tymi wynikami to dobry wątek na prezentację.

### Liczebność klas

Według artykułu (wersja oczyszczona, 12 259 zdjęć). **Wersja na Kaggle może się różnić**, bo kolejne wersje artykułu podają różne liczby (20 212, 18 114, 13 348, 12 259), więc liczymy sami w EDA.

| Klasa | Zdjęcia |
|---|---|
| clothes | 1 892 |
| glass | 1 736 |
| plastic | 1 597 |
| shoes | 1 449 |
| cardboard | 1 411 |
| paper | 1 336 |
| metal | 930 |
| battery | 756 |
| biological | 699 |
| trash | 453 |
| **Razem** | **12 259** |

Największa klasa jest ok. 4 razy liczniejsza od najmniejszej, więc w treningu używamy wag klas i oceniamy macro-F1.

### Przypisanie klas do pojemników

Model uczy się 10 klas ze zbioru, a aplikacja zamienia klasę na pojemnik:

| Klasa | Frakcja | Gdzie wyrzucić |
|---|---|---|
| paper, cardboard | Papier | niebieski |
| glass | Szkło | zielony (kolorowe) / biały (bezbarwne) |
| metal, plastic | Metale i tworzywa sztuczne | żółty |
| biological | Bio | brązowy |
| trash | Odpady zmieszane | czarny |
| battery | Zużyte baterie | **nie do kosza:** pojemnik na baterie w sklepie lub PSZOK |
| clothes, shoes | Tekstylia | **nie do kosza:** PSZOK lub pojemnik na odzież (od 2025 r. nie do zmieszanych) |

### Ryzyka i co z nimi robimy

| Ryzyko | Co robimy |
|---|---|
| ubrania, buty i baterie (ok. 1/3 zbioru) łatwo rozpoznać, co zawyża accuracy | raportujemy macro-F1 i wyniki dla każdej klasy; szczególnie patrzymy na papier, karton i plastik |
| zdjęcia z różnych źródeł (telefony, internet), różne rozdzielczości i formaty | ujednolicenie formatów (sekcja 3.0 notebooka), porównanie sposobów zmiany rozmiaru (sekcja 6) |
| autorzy oznaczyli ok. 4% zdjęć jako odstające, ale ich nie usunęli | przegląd błędnych predykcji i Grad-CAM (sekcja 10); podejrzane zdjęcia opisujemy w EDA |
| liczby w kolejnych wersjach artykułu nie są spójne | liczymy sami w EDA i podajemy własne liczby |
| możliwe pozostałe duplikaty | wykrywanie duplikatów i podział danych po grupach podobnych zdjęć (sekcje 3.4 i 4) |
| zbiór ma też wersje *Standardized_256/384* (z gotowymi czarnymi pasami) | bierzemy wersję **Original**, żeby samodzielnie porównać przetwarzanie wstępne |
| zdjęcia są cudze, z cudzych domów | własny test "z życia": 20-30 zdjęć telefonem na klasę (sekcja 9.1) |

## Dlaczego nie pozostałe

- **RealWaste:** jasna licencja i bezpośrednie pobieranie, ale zdjęcia pochodzą ze składowiska (odpady brudne, zgniecione, przemieszane), więc wyglądają inaczej niż to, co użytkownik pokaże aparatem w domu. Zbiór jest też 2,5 raza mniejszy. Był naszym pierwszym wyborem, dopóki nie uznaliśmy, że konto Kaggle nie jest przeszkodą.
- **TrashNet:** brak klasy bio, zdjęcia studyjne (jeden przedmiot na białym tle), a **wersja z Hugging Face (`garythung/trashnet`) ma dokładnie 2 razy więcej zdjęć niż oryginał w każdej klasie** (np. glass 1 002 zamiast 501, trash 274 zamiast 137, razem 5 054 zamiast 2 527). Każde zdjęcie występuje więc najpewniej dwukrotnie, a bez usunięcia duplikatów te same zdjęcia trafiłyby do treningu i testu, zawyżając wynik. To była pierwotna ścieżka w notebooku, dobra do opisania jako **błędna ścieżka projektowa**.
- **Garbage Classification (12 klas):** głównie zdjęcia z wyszukiwarek, czyli dużo zdjęć "katalogowych". GD V2 ma podobne klasy, a więcej zdjęć z telefonów i jest już wyczyszczony.
- **TrashBox, Drinking Waste:** zdjęcia z internetu lub na jasnym tle, a w Drinking Waste tylko opakowania po napojach.

## Opcjonalnie: test na innym zbiorze

Jeśli zostanie czas, warto sprawdzić model na zdjęciach z **RealWaste** dla klas wspólnych (cardboard, glass, metal, paper, plastic, a także Food Organics jako biological). To pokaże, jak model radzi sobie z zupełnie innymi warunkami zdjęć.

## Źródła

- *The Garbage Dataset (GD): A Multi-Class Image Benchmark for Automated Waste Segregation*, arXiv:2602.10500, https://arxiv.org/abs/2602.10500 (zbiór: Kaggle `sumn2u/garbage-classification-v2`)
- Single, S., Iranmanesh, S., Raad, R. (2023). *RealWaste* [Dataset]. UCI Machine Learning Repository. https://doi.org/10.24432/C5SS4G
- TrashNet: M. Yang, G. Thung, *Classification of Trash for Recyclability Status*, Stanford CS229 (2016), https://github.com/garythung/trashnet; liczebność klas oryginału (kopia README): https://ost.ecosyste.ms/projects/20264
- Liczebność klas TrashNet na Hugging Face: karta modelu https://huggingface.co/tribber93/my-trash-classification
- Przegląd zbiorów odpadów: https://github.com/AgaMiko/waste-datasets-review
- Garbage Classification (12 klas), opis: https://gts.ai/dataset-download/garbage-classification-dataset/
- Tekstylia od 2025 r.: https://www.money.pl/gospodarka/zmiany-dla-polakow-od-2025-r-dotycza-wyrzucania-smieci-gdzie-trafia-tekstylia-7104211516697344a.html
