# Przegląd dostępnych zbiorów danych

**Krok na schemacie:** *wybór tematu na podstawie przeglądu dostępnych zbiorów danych*.

**Autor sekcji:** _(uzupełnij)_

## Czego szukaliśmy

Aplikacja ma rozpoznawać pojedynczy odpad z aparatu telefonu i wskazywać pojemnik. Kryteria wyboru zbioru:

| Kryterium | Dlaczego |
|---|---|
| ok. 5-10 klas, które da się przypisać do polskich pojemników | aplikacja ma wskazywać frakcję, a nie tylko materiał |
| kilka tysięcy zdjęć | wystarczy do transfer learningu, a trening w Colabie trwa minuty, więc strojenie i pomiary GreenAI są tanie |
| zdjęcia możliwie podobne do tego, co zobaczy telefon | model uczony na "studyjnych" zdjęciach gorzej działa w kuchni |
| jasna licencja | zbiór cytujemy w dokumentacji i prezentacji |
| pobieranie w Colabie bez zakładania kont | każdy w zespole może uruchomić notebook od zera |
| coś do pokazania w EDA (niezbalansowanie, jakość) | prowadząca pyta wprost o balans, liczbę klas i jakość danych |

## Porównanie kandydatów

| Zbiór | Zdjęcia | Klasy | Skąd zdjęcia | Licencja | Pobieranie |
|---|---|---|---|---|---|
| **RealWaste** (UCI, 2023) | 4 752 | 9: Cardboard, Food Organics, Glass, Metal, Miscellaneous Trash, Paper, Plastic, Textile Trash, Vegetation | prawdziwe odpady z audytu na składowisku (Wollongong, Australia), 524 x 524 px | CC BY 4.0 | bezpośredni plik ZIP z UCI (657 MB), bez konta |
| **TrashNet** (Stanford, 2016) | 2 527 | 6: cardboard, glass, metal, paper, plastic, trash | pojedynczy przedmiot na białym tle, robione w jednych warunkach | MIT | GitHub / Hugging Face, bez konta |
| **Garbage Dataset V2** (Kaggle, 2026) | 13 348 wg artykułu (przegląd podaje 19 762) | 10: metal, glass, biological, paper, battery, trash, cardboard, shoes, clothes, plastic | zdjęcia z telefonów, z internetu i od społeczności; tła domowe | w artykule nie podano licencji zbioru | Kaggle (konto lub klucz API) |
| **Garbage Classification** (Kaggle) | 15 150 | 12: paper, cardboard, biological, metal, plastic, green/brown/white glass, clothes, shoes, battery, trash | głównie zdjęcia z wyszukiwarek internetowych | nie podano | Kaggle (konto lub klucz API) |
| TrashBox (2023) | 17 785 | 7: medical, e-waste, plastic, paper, metal, glass, cardboard | zdjęcia z internetu | nie podano | GitHub |
| Drinking Waste Classification | ok. 9 640 | 4: puszki, szkło, PET, butelki HDPE | jasne tło | CC0 | Kaggle |

Odrzucone od razu: zbiory 2-3 klasowe (np. "organiczne / do recyklingu" z Kaggle) za mało szczegółowe dla pojemników, zbiory do wykrywania obiektów (TACO i podobne), zbiory podwodne i lotnicze.

## Wybór: RealWaste

1. **Ma klasy na wszystkie polskie frakcje, w tym bio.** TrashNet nie ma odpadów biodegradowalnych, a brązowy pojemnik to jedna z pięciu frakcji.
2. **Zdjęcia są prawdziwe, nie studyjne.** Przedmioty są zgniecione, brudne, przemieszane, czyli bliższe temu, co ląduje w koszu, niż czysta butelka na białym tle.
3. **Najprostsze formalności:** licencja CC BY 4.0 (wystarczy cytowanie) i bezpośredni link do pobrania, bez konta na Kaggle.
4. **Rozmiar w sam raz:** ok. 4,7 tys. zdjęć to szybki trening w Colabie, więc kilkadziesiąt treningów do bramek i strojenia jest tanie w CO₂.
5. **Jest o czym pisać w EDA:** klasy od 318 (Textile Trash) do 921 zdjęć (Plastic), czyli prawie trzykrotna różnica, plus klasy podobne do siebie (Food Organics i Vegetation, Paper i Cardboard).
6. **Jest punkt odniesienia z literatury:** autorzy zbioru uzyskali 89,2% accuracy (Inception V3), więc wiemy, czego się spodziewać.

### Liczebność klas

| Klasa | Zdjęcia |
|---|---|
| Plastic | 921 |
| Metal | 790 |
| Paper | 500 |
| Miscellaneous Trash | 495 |
| Cardboard | 461 |
| Vegetation | 436 |
| Glass | 420 |
| Food Organics | 411 |
| Textile Trash | 318 |
| **Razem** | **4 752** |

### Przypisanie klas do pojemników

Model uczy się 9 klas ze zbioru (nie łączymy etykiet, żeby nie tracić informacji), a aplikacja zamienia klasę na pojemnik:

| Klasa RealWaste | Frakcja | Pojemnik |
|---|---|---|
| Paper, Cardboard | Papier | niebieski |
| Glass | Szkło | zielony (kolorowe) / biały (bezbarwne) |
| Metal, Plastic | Metale i tworzywa sztuczne | żółty |
| Food Organics, Vegetation | Bio | brązowy |
| Miscellaneous Trash | Odpady zmieszane | czarny |
| Textile Trash | Tekstylia | PSZOK lub pojemnik na odzież (od 2025 r. nie do zmieszanych) |

Możliwy dodatkowy eksperyment: trening od razu na 6 frakcjach zamiast 9 klas i porównanie wyników bramką decyzyjną.

### Ryzyka i co z nimi robimy

| Ryzyko | Co robimy |
|---|---|
| zdjęcia ze składowiska różnią się od zdjęć z kuchni (tło, czystość przedmiotów) | własny test "z życia": 20-30 zdjęć telefonem na klasę (sekcja 9.1 notebooka); opis w błędnych ścieżkach, jeśli wynik spadnie |
| autorzy piszą, że etykiety opisują materiał i mogą wymagać doprecyzowania | przegląd błędnych predykcji i Grad-CAM (sekcja 10), ręczne sprawdzenie podejrzanych zdjęć w EDA |
| liczby w artykule i na stronie UCI nie są spójne (4 808 / 4 752 / 4 327) | liczymy sami w EDA i podajemy własne liczby |
| możliwe duplikaty | wykrywanie duplikatów i podział danych po grupach podobnych zdjęć (sekcja 3.4 i 4 notebooka) |

## Dlaczego nie TrashNet (pierwotny wybór)

TrashNet był pierwszym kandydatem, bo jest najpopularniejszy i najprostszy. Odrzuciliśmy go, bo:

- **brak klasy bio**, czyli aplikacja nie obsłużyłaby jednego z pięciu pojemników,
- **zdjęcia studyjne** (jeden przedmiot na białym tle), więc wynik na zbiorze byłby wysoki, ale na telefonie znacznie gorszy,
- **wersja z Hugging Face (`garythung/trashnet`) ma dokładnie 2 razy więcej zdjęć niż oryginał** w każdej klasie (np. glass 1 002 zamiast 501, trash 274 zamiast 137, razem 5 054 zamiast 2 527). To wskazuje, że każde zdjęcie występuje dwukrotnie, prawdopodobnie w dwóch rozdzielczościach. Bez usunięcia duplikatów te same zdjęcia trafiłyby do zbioru treningowego i testowego, a wynik byłby zawyżony.

To dobry przykład **błędnej ścieżki projektowej** do dokumentacji.

## Zapasowe źródła danych

- **TrashNet** jako dodatkowy test na innym zbiorze: dla wspólnych klas (paper, cardboard, glass, metal, plastic) sprawdzamy, jak model radzi sobie ze zdjęciami z zupełnie innych warunków.
- **Garbage Dataset V2** jako źródło dodatkowych zdjęć z tłami domowymi, gdyby wynik na zdjęciach z telefonu był za niski (wymaga sprawdzenia licencji).

## Źródła

- Single, S., Iranmanesh, S., Raad, R. (2023). *RealWaste* [Dataset]. UCI Machine Learning Repository. https://doi.org/10.24432/C5SS4G (strona: https://archive.ics.uci.edu/dataset/908/realwaste)
- Single, S. i in., *RealWaste: A Novel Real-Life Data Set for Landfill Waste Classification Using Deep Learning*, preprint: https://www.preprints.org/manuscript/202311.0347
- TrashNet: M. Yang, G. Thung, *Classification of Trash for Recyclability Status*, Stanford CS229 (2016), https://github.com/garythung/trashnet
- Liczebność klas oryginalnego TrashNet (README repozytorium, kopia): https://ost.ecosyste.ms/projects/20264
- Liczebność klas TrashNet na Hugging Face: karta modelu https://huggingface.co/tribber93/my-trash-classification
- *The Garbage Dataset (GD): A Multi-Class Image Benchmark for Automated Waste Segregation*, arXiv:2602.10500, https://arxiv.org/html/2602.10500v1
- Przegląd zbiorów odpadów: https://github.com/AgaMiko/waste-datasets-review
- Tekstylia od 2025 r.: https://www.money.pl/gospodarka/zmiany-dla-polakow-od-2025-r-dotycza-wyrzucania-smieci-gdzie-trafia-tekstylia-7104211516697344a.html
