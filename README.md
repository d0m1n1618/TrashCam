# TrashCam

**Mobilny asystent segregacji odpadów.**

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

## Struktura repozytorium

| Ścieżka | Zawartość |
|---|---|
| `TrashCam_trening.ipynb` | dane, EDA, trening, bramki decyzyjne, ewaluacja, xAI, eksport do ONNX, GreenAI |
| `model/` | model `waste_classifier.onnx` oraz `labels.txt`, `bin_mapping.json`, `model_info.json` |
| `app/` | aplikacja na Androida (opis i uruchomienie w `app/README.md`) |
| `docs/` | schemat realizacji projektu |
