# app/

Aplikacja TrashCam na Androida: podgląd z kamery i klasyfikacja odpadu na żywo.

| Element | Technologia |
|---|---|
| język | Kotlin |
| kamera | CameraX 1.3 (`Preview` + `ImageAnalysis`, klatki RGBA) |
| model | LiteRT 1.4 (dawniej TensorFlow Lite), klasa `org.tensorflow.lite.Interpreter` |
| minimalny Android | 7.0 (API 24) |

## Uruchomienie

1. **Model:** uruchom notebook do końca sekcji 11 i wrzuć 4 pliki (`waste_classifier.tflite`, `labels.txt`, `bin_mapping.json`, `model_info.json`) do folderu [`../model/`](../model/). Aplikacja czyta je prosto stamtąd, nie trzeba ich nigdzie kopiować.
2. **Android Studio:** *File → Open* i wybierz folder `app/` z repozytorium (ten, w którym jest ten plik). Poczekaj, aż Gradle pobierze zależności.
3. **Telefon:** włącz debugowanie USB (*Ustawienia → Informacje o telefonie → 7 razy „Numer kompilacji”*, potem *Opcje programisty → Debugowanie USB*), podłącz telefon kablem i wybierz go na liście urządzeń.
4. Kliknij **Run ▶**. Przy pierwszym uruchomieniu zezwól na dostęp do aparatu.

Bez plików modelu aplikacja się uruchomi, ale pokaże komunikat o ich braku.

## Co pokazuje ekran

- podgląd z kamery z **ramką**: fragment obrazu, który trafia do modelu (przy przetwarzaniu `crop` środkowy kwadrat, przy `stretch` i `pad` cała klatka),
- **klasę** i **pojemnik** w jego kolorze; poniżej 50% pewności napis „Niepewne: przybliż przedmiot”,
- **pewność** i dwie kolejne najbardziej prawdopodobne klasy,
- **czas działania modelu** [ms], czas obróbki całej klatki [ms] i **FPS**: wartości do testów i GreenAI (sekcja 12 notebooka).

Wynik na ekranie jest uśredniany z ostatnich klatek (średnia wykładnicza, waga bieżącej klatki 0,4), żeby napis nie migał. Sam model działa na każdej klatce osobno.

## Zgodność z treningiem

Aplikacja robi z klatką to samo, co notebook ze zdjęciami (umowa w [`../model/README.md`](../model/README.md)):

1. ustawia klatkę poziomo, bo wszystkie zdjęcia TrashNet są poziome,
2. stosuje przetwarzanie wstępne zapisane w `model_info.json` (`stretch` / `pad` / `crop`) do rozmiaru wejścia modelu,
3. podaje piksele RGB jako `float32` 0-255 (normalizacja jest w modelu),
4. czyta prawdopodobieństwa w kolejności z `labels.txt`, a pojemnik z `bin_mapping.json`.

## Pliki

```
app/
├── settings.gradle.kts, build.gradle.kts, gradle.properties, gradlew, gradle/   konfiguracja Gradle
└── trashcam/
    ├── build.gradle.kts                      zależności; folder ../model/ jako assets
    └── src/main/
        ├── AndroidManifest.xml               uprawnienie do aparatu
        ├── java/io/github/d0m1n1618/trashcam/
        │   ├── MainActivity.kt               kamera, analiza klatek, wyświetlanie wyniku
        │   ├── WasteClassifier.kt            wczytanie modelu, przetwarzanie wstępne, predykcja
        │   └── GuideOverlayView.kt           ramka pokazująca obszar widziany przez model
        └── res/                              układ ekranu, napisy, motyw
```

## Testy i film

Scenariusze testów i lista kontrolna do filmu są w sekcji 12 notebooka. Film nagrywamy wbudowanym nagrywaniem ekranu telefonu, na żywym obrazie z kamery.
