# model/

Tu trafia wytrenowany model, którego używa aplikacja. Pliki generuje sekcja 11 notebooka `notebooks/TrashCam_trening.ipynb`.

| Plik | Zawartość |
|---|---|
| `waste_classifier.tflite` | model w formacie TFLite (wariant wybrany w sekcji 11) |
| `labels.txt` | nazwy klas, jedna w wierszu, **w kolejności wyjść modelu** |
| `bin_mapping.json` | klasa → frakcja i kolor pojemnika albo informacja, że odpad nie trafia do kosza (baterie, tekstylia) |
| `model_info.json` | parametry wejścia, wybrane przetwarzanie wstępne, konfiguracja modelu |

## Umowa z aplikacją

Aplikacja musi przygotować obraz **dokładnie tak jak w treningu**, inaczej wyniki na telefonie będą gorsze niż w notebooku.

1. Wziąć klatkę z kamery i obrócić ją do pozycji pionowej.
2. Zrobić to samo przetwarzanie wstępne co w treningu (pole `preprocessing` w `model_info.json`):
   - `stretch`: rozciągnąć do 224 x 224,
   - `pad`: zachować proporcje i dołożyć czarne pasy do 224 x 224,
   - `crop`: wyciąć środkowy kwadrat i zmniejszyć do 224 x 224.
3. Podać tensor `float32` o kształcie `[1, 224, 224, 3]`, kolejność kanałów RGB, wartości **0-255** (bez dzielenia przez 255: normalizacja jest wbudowana w model).
4. Odczytać 10 prawdopodobieństw (tyle, ile wierszy w `labels.txt`) i przypisać je klasom w kolejności z tego pliku.

Gdy model zostanie wytrenowany ponownie, podmieniamy **wszystkie cztery pliki naraz**.
