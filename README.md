# TrashCam

**Mobilny asystent segregacji odpadów.** Kierujesz aparat telefonu na odpad (butelkę, puszkę, karton...), a aplikacja na żywo pokazuje, czym jest i do którego pojemnika go wrzucić.

Projekt zaliczeniowy z przedmiotu *Wdrażanie technik uczenia maszynowego* (WTUM).

| | |
|---|---|
| **Zadanie** | klasyfikacja obrazu, 6 klas: `cardboard`, `glass`, `metal`, `paper`, `plastic`, `trash` |
| **Dane** | [TrashNet](https://github.com/garythung/trashnet) (oryginalne archiwum, 2 527 zdjęć) |
| **Model** | PyTorch, transfer learning (MobileNetV3 / EfficientNet z `torchvision`), eksport do ONNX |
| **Aplikacja** | Android (Kotlin, CameraX, ONNX Runtime), klasyfikacja obrazu z kamery w czasie rzeczywistym |
| **GreenAI** | CodeCarbon (emisja CO₂ treningu w przeliczeniu na jazdę samochodem), rozmiar i czas predykcji modelu |
| **xAI** | Grad-CAM, LIME |

## Proces projektu

![Schemat realizacji projektu](docs/schemat_procesu.png)

Notebook realizuje schemat krok po kroku. Każdy romb („czy wyniki i wskaźniki GreenAI się poprawiły?”) to bramka decyzyjna w kodzie: porównuje nowy model z poprzednim i zapisuje decyzję. Odrzucone warianty opisujemy w dokumentacji jako błędne ścieżki.

## Struktura repozytorium

```
TrashCam/
├── notebooks/   notebook z całym procesem ML (EDA → baseline → bramki → xAI → ONNX)
├── model/       wytrenowany model dla aplikacji (.onnx, etykiety, mapowanie na pojemniki)
├── app/         aplikacja na Androida (projekt Android Studio)
├── docs/        schemat procesu, zrzuty ekranu, dokumentacja i prezentacja (PDF)
└── requirements.txt   biblioteki Pythona (to samo środowisko dla całego zespołu)
```

Zbiór danych **nie trafia do repozytorium**. Notebook pobiera go sam z GitHuba autorów (43 MB, bez konta).

## Jak uruchomić

### Trening lokalnie (Windows, VS Code, karta NVIDIA)

Jednorazowo, w terminalu w folderze repozytorium (PowerShell w VS Code). Potrzebny jest Python 3.10-3.13 (sprawdź: `python --version`).

```powershell
python -m venv .venv
.venv\Scripts\Activate.ps1
python -m pip install --upgrade pip
pip install torch torchvision --index-url https://download.pytorch.org/whl/cu128
pip install -r requirements.txt
python -c "import torch; print(torch.cuda.is_available(), torch.cuda.get_device_name(0))"
```

Ostatnie polecenie powinno wypisać `True` i nazwę karty. Jeśli PowerShell zablokuje aktywację środowiska, wpisz raz `Set-ExecutionPolicy -Scope CurrentUser RemoteSigned`.

Potem w VS Code:
1. Zainstaluj rozszerzenia **Python** i **Jupyter**.
2. Otwórz [`notebooks/TrashCam_trening.ipynb`](notebooks/TrashCam_trening.ipynb), kliknij **Select Kernel** i wybierz środowisko `.venv`.
3. Uruchamiaj komórki po kolei. Zbiór danych pobierze się sam, a pliki modelu z sekcji 11 zapiszą się od razu do folderu [`model/`](model/).

Na Linuksie i macOS: `python3 -m venv .venv`, `source .venv/bin/activate`, a PyTorch zgodnie z [instrukcją PyTorch](https://pytorch.org/get-started/locally/).

### Trening w Google Colab (bez karty NVIDIA)

1. Otwórz notebook w Colabie (*Plik → Otwórz notatnik → GitHub*; przy prywatnym repozytorium zaznacz „Uwzględnij repozytoria prywatne”).
2. *Środowisko wykonawcze → Zmień typ → GPU T4*.
3. Uruchom komórki po kolei. Pierwsza komórka doinstaluje brakujące biblioteki.
4. Pliki z sekcji 11 (`waste_classifier.onnx`, `labels.txt`, `bin_mapping.json`, `model_info.json`) pobiorą się na komputer: wrzuć je do folderu [`model/`](model/).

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
| 2 | dane, EDA, podział; przygotowanie Android Studio i telefonu |
| 3 | baseline, przetwarzanie wstępne, augmentacja; start aplikacji |
| 4 | strojenie, ostateczny model, ewaluacja na zbiorze testowym |
| 5 | xAI, eksport ONNX, model w aplikacji |
| 6 | testy aplikacji, film, dokumentacja, próba prezentacji |
| 7 | prezentacje (10 min, każdy mówi o swojej części) |
| 8 | zaliczenie + dokumentacja (PDF na Teams przed zajęciami) |
