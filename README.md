# TrashCam

**Mobilny asystent segregacji odpadów.** Kierujesz aparat telefonu na odpad (butelkę, puszkę, karton...), a aplikacja na żywo pokazuje, czym jest i do którego pojemnika go wrzucić.

Projekt zaliczeniowy z przedmiotu *Wdrażanie technik uczenia maszynowego* (WTUM).

| | |
|---|---|
| **Zadanie** | klasyfikacja obrazu, 10 klas: `battery`, `biological`, `cardboard`, `clothes`, `glass`, `metal`, `paper`, `plastic`, `shoes`, `trash` |
| **Dane** | [Garbage Dataset V2](https://arxiv.org/abs/2602.10500) z Kaggle (`sumn2u/garbage-classification-v2`) + własne zdjęcia z telefonu. Uzasadnienie wyboru: [`docs/przeglad_zbiorow_danych.md`](docs/przeglad_zbiorow_danych.md) |
| **Model** | transfer learning (MobileNetV3 / EfficientNet), eksport do TFLite |
| **Aplikacja** | Android (Kotlin, CameraX, LiteRT), klasyfikacja obrazu z kamery w czasie rzeczywistym |
| **GreenAI** | CodeCarbon (emisja CO₂ treningu w przeliczeniu na jazdę samochodem), rozmiar i czas predykcji modelu |
| **xAI** | Grad-CAM, LIME |

## Proces projektu

![Schemat realizacji projektu](docs/schemat_procesu.png)

Notebook realizuje schemat krok po kroku. Każdy romb („czy wyniki i wskaźniki GreenAI się poprawiły?”) to bramka decyzyjna w kodzie: porównuje nowy model z poprzednim i zapisuje decyzję. Odrzucone warianty opisujemy w dokumentacji jako błędne ścieżki.

## Struktura repozytorium

```
TrashCam/
├── notebooks/   notebook z całym procesem ML (EDA → baseline → bramki → xAI → TFLite)
├── model/       wytrenowany model dla aplikacji (.tflite, etykiety, mapowanie na pojemniki)
├── app/         aplikacja na Androida (projekt Android Studio)
└── docs/        schemat procesu, zrzuty ekranu, dokumentacja i prezentacja (PDF)
```

Zbiór danych **nie trafia do repozytorium** (jest za duży). Notebook pobiera go sam z Kaggle.

## Jak uruchomić

### Trening (Google Colab)

1. Otwórz [`notebooks/TrashCam_trening.ipynb`](notebooks/TrashCam_trening.ipynb) w Google Colab (*Plik → Otwórz notatnik → GitHub*; przy prywatnym repozytorium zaznacz „Uwzględnij repozytoria prywatne”).
2. *Środowisko wykonawcze → Zmień typ → GPU T4*.
3. Jednorazowo: utwórz token API na Kaggle (*Settings → API*) i dodaj go w Colabie w **Secrets** (ikona klucza) jako `KAGGLE_API_TOKEN` z włączonym *Notebook access*. Każdy w zespole używa własnego tokenu. **Nie wklejaj tokenu do kodu.**
4. Uruchom komórki po kolei. Własne zdjęcia z telefonu wgraj do `data/moje_zdjecia/<klasa>/`.
5. Pliki z sekcji 11 (`waste_classifier.tflite`, `labels.txt`, `bin_mapping.json`, `model_info.json`) wrzuć do folderu [`model/`](model/).

### Aplikacja

Opis w [`app/README.md`](app/README.md).

## Podział zadań

| Obszar | Sekcje notebooka | Osoba |
|---|---|---|
| Dane: przegląd, EDA, podział, przetwarzanie wstępne, augmentacja | 2-4, 6, 7 | _(uzupełnij)_ |
| Model baseline, strojenie parametrów, ostateczny model | 5, 8, 9 | _(uzupełnij)_ |
| GreenAI, wyjaśnialność (xAI) | 5-8, 10, 13 | _(uzupełnij)_ |
| Wdrożenie, aplikacja mobilna, testy, film | 11, 12, `app/` | _(uzupełnij)_ |
| Dokumentacja, prezentacja | `docs/` | _(uzupełnij)_ |

## Jak pracujemy z repozytorium

- Każdy pracuje na **własnej gałęzi** (np. `eda`, `aplikacja`) i wysyła zmiany przez **pull request** do `main`.
- **Notebooki:** przed commitem wyczyść wyniki komórek (*Edytuj → Wyczyść wszystkie dane wyjściowe*), chyba że to wersja do oddania. Nie edytujcie tego samego notebooka równolegle na dwóch gałęziach, bo konflikty w `.ipynb` trudno rozwiązać.
- Do repozytorium nie wrzucamy danych, haseł ani tokenów.

## Harmonogram

| Tydzień | Cel |
|---|---|
| 1 | wprowadzenie, wybór tematu |
| 2 | dane, EDA, podział; zbieranie własnych zdjęć telefonem |
| 3 | baseline, przetwarzanie wstępne, augmentacja; start aplikacji |
| 4 | strojenie, ostateczny model, test na własnych zdjęciach |
| 5 | xAI, eksport TFLite, model w aplikacji |
| 6 | testy aplikacji, film, dokumentacja, próba prezentacji |
| 7 | prezentacje (10 min, każdy mówi o swojej części) |
| 8 | zaliczenie + dokumentacja (PDF na Teams przed zajęciami) |
