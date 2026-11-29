# app/ - aplikacja TrashCam na Androida

Aplikacja ocenia rodzaj odpadu **na żywym obrazie z kamery** modelem `waste_classifier.onnx` z notebooka (sekcja 11). Na środku podglądu jest **stały kwadrat**, jak w czytniku kodów QR: model ocenia tylko to, co jest w środku kwadratu.

Ekran pokazuje: podgląd z kamery z kwadratem, klasę (albo „Nie rozpoznano” poniżej 70% pewności), pewność [%], kolor pojemnika i frakcję, czas predykcji modelu [ms] i liczbę analizowanych klatek na sekundę.

| Element | Technologia |
|---|---|
| język | Kotlin |
| kamera | CameraX 1.6 (`Preview` + `ImageAnalysis`, klatki RGBA_8888 ok. 640 x 480) |
| model | ONNX Runtime 1.27 dla Androida, plik `waste_classifier.onnx` z folderu [`../model/`](../model/) |
| budowanie | Android Gradle Plugin 9.3, Gradle 9.5, compileSdk 37, minSdk 26 (Android 8.0) |

## Kwadrat

Model z notebooka jest **klasyfikatorem**: ocenia cały obraz, który dostanie, a nie wskazuje, gdzie jest przedmiot. Dlatego aplikacja nie podaje mu całej klatki, tylko **wycinek w kwadracie**. Zdjęcia TrashNet to jeden przedmiot na jasnym tle, wypełniający większość kadru, a kwadrat robi z klatki z kamery właśnie taki kadr: wystarczy ustawić telefon tak, żeby przedmiot był w kwadracie.

- Kwadrat stoi na środku podglądu, a jego bok to 80% krótszego boku podglądu (`SQUARE_SIDE_FRACTION` w `core/RoiMath.kt`).
- Wszystko poza kwadratem jest przyciemnione: jasny fragment to dokładnie to, co trafia do modelu. Nakładka i analiza klatki wyznaczają kwadrat tą samą funkcją, a kamera jest związana z `ViewPort` podglądu, więc kwadrat na ekranie i wycinek z klatki się pokrywają.
- Rogi kwadratu mają kolor pojemnika z ostatniej predykcji.
- Wynik jest uśredniany w czasie (stała czasowa 0,6 s, czyli nowa wartość ustala się w ok. 2 s), więc pewność nie skacze przy drobnych ruchach ręki.
- Klasa pokazuje się od **70%** pewności. Poniżej jest „Nie rozpoznano”, a kwadrat i pole koloru są szare. Rozpoznany przedmiot wraca do „Nie rozpoznano” dopiero poniżej 65% (histereza), więc przy pewności ok. 70% napis nie przeskakuje.

## Uruchomienie

1. **Pliki modelu.** Skopiuj 4 pliki z sekcji 11 notebooka (`waste_classifier.onnx`, `labels.txt`, `bin_mapping.json`, `model_info.json`) do folderu `model/` w repozytorium, obok folderu `app/`. W Colabie notebook pobiera je na komputer, a kopia zapasowa jest na Dysku Google w `TrashCam_ckpt/model/`. Gradle sam dołączy je do aplikacji. Można też wrzucić je do `app/app/src/main/assets/` (ta kopia ma wtedy pierwszeństwo).
2. **Android Studio** (aktualna wersja stabilna, Quail lub nowsza): *File -> Open* i wybierz folder **`app/`** (ten z plikiem `settings.gradle.kts`). Pierwsza synchronizacja pobiera Gradle 9.5, wtyczkę Androida i biblioteki, a Studio może zaproponować doinstalowanie Android SDK 37.
3. Na telefonie włącz **debugowanie USB** (*Ustawienia -> Informacje o telefonie -> 7 x Numer kompilacji*, potem *Opcje programisty -> Debugowanie USB*), podłącz go kablem i kliknij **Run**. Plik APK do przesłania na telefon: *Build -> Generate App Bundles or APKs -> Generate APKs*, wynik w `app/app/build/outputs/apk/debug/app-debug.apk`.
4. Przy pierwszym uruchomieniu zezwól na dostęp do aparatu.

## Test na emulatorze

Domyślna tylna kamera emulatora pokazuje wirtualny pokój. Własne zdjęcie (np. z TrashNet) można w nim powiesić: *Extended controls* (przycisk "..." przy emulatorze) -> *Camera* -> *Virtual scene images* -> *Add image* na ścianie (*Wall*) albo stole (*Table*). Obrazy wiszą w jadalni, za drzwiami za początkowym położeniem kamery; kamerą porusza się, trzymając Shift (W / S do przodu i do tyłu, ruch myszą obraca), aż zdjęcie znajdzie się w kwadracie. Jeśli zakładki *Camera* nie ma, uruchom emulator w osobnym oknie, a nie w panelu Android Studio. Można też podłączyć kamerę laptopa: w ustawieniach urządzenia wirtualnego (*Device Manager* -> ołówek -> ustawienia zaawansowane) ustaw tylną kamerę na `webcam0`.

Czasy predykcji z emulatora zależą od komputera, więc pomiary do sekcji 12 rób na prawdziwym telefonie.

## Przetwarzanie klatki (umowa z notebookiem)

Kod robi dokładnie to, co opisuje „Umowa z aplikacją” w sekcji 11 notebooka:

1. klatka z kamery (RGBA, ok. 640 x 480, proporcje 4:3 jak zdjęcia TrashNet) -> tylko część widoczna na ekranie,
2. wycięcie kwadratu ze środka i obrót do orientacji pionowej (`core/RoiMath.kt`),
3. skalowanie do 224 x 224 **tym samym algorytmem co `PIL.Image.resize(..., Image.BILINEAR)`** w treningu (`core/PilBilinearResizer.kt`, port kodu Pillow; test jednostkowy porównuje wynik z Pillow bit w bit, także dla rozmiaru 512 x 384 z TrashNet),
4. wejście modelu: float32 `[1, 224, 224, 3]`, kanały RGB, wartości 0-255 bez dzielenia (normalizacja ImageNet jest w modelu),
5. wyjście: prawdopodobieństwa w kolejności z `labels.txt`, pojemnik z `bin_mapping.json`.

Uwaga: w treningu zdjęcia 4:3 były **rozciągane** do kwadratu (`stretch`), więc przedmioty były lekko ściśnięte w poziomie. Kwadrat z aplikacji ma już proporcje 1:1, więc nie jest zniekształcany. W notebooku `stretch`, `pad` i `crop` dały wyniki w granicach szumu (sekcja 6.1), więc różnica nie powinna mieć znaczenia, ale warto o niej wspomnieć przy testach.

## Struktura

| Plik | Co robi |
|---|---|
| `app/build.gradle.kts`, `gradle/libs.versions.toml` | konfiguracja, wersje bibliotek, dołączanie plików z `../model/` |
| `MainActivity.kt` | ekran, uprawnienie do kamery, CameraX, panel wyniku, próg pewności |
| `ui/FocusSquareView.kt` | rysowanie kwadratu (przyciemnienie, rogi w kolorze pojemnika) |
| `camera/FrameAnalyzer.kt` | analiza klatki: wycięcie kwadratu, skalowanie, model, uśrednianie |
| `ml/WasteClassifier.kt`, `ml/ModelLabels.kt` | ONNX Runtime oraz `labels.txt` i `bin_mapping.json` |
| `core/` | logika bez Androida: skalowanie jak w PIL, geometria kwadratu, uśrednianie wyniku, próg pewności, kolory pojemników |
| `app/src/test/` | testy jednostkowe skalowania, geometrii kwadratu i stabilizacji (nie trafiają do aplikacji) |

Testy uruchamia się w Android Studio (prawy przycisk na `app/src/test` -> *Run Tests*) albo poleceniem `./gradlew test` w folderze `app/`.

## Ustawienia do eksperymentów

| Stała | Domyślnie | Znaczenie |
|---|---|---|
| `SQUARE_SIDE_FRACTION` (`core/RoiMath.kt`) | 0.8 | bok kwadratu jako ułamek krótszego boku podglądu |
| `CONFIDENCE_THRESHOLD` (`MainActivity.kt`) | 0.7 | od tej pewności aplikacja pokazuje klasę, poniżej „Nie rozpoznano” |
| `CONFIDENCE_HYSTERESIS` (`MainActivity.kt`) | 0.05 | rozpoznany przedmiot wraca do „Nie rozpoznano” poniżej progu minus tyle |
| `PROB_TIME_CONSTANT_SEC` (`camera/FrameAnalyzer.kt`) | 0.6 | uśrednianie wyniku w czasie; więcej = stabilniej, ale wolniej |

## Gdy coś nie działa

| Objaw | Co zrobić |
|---|---|
| Studio: „incompatible version of the Android Gradle plugin” | zaktualizuj Android Studio albo obniż `agp` w `gradle/libs.versions.toml` (razem z wersją Gradle w `gradle/wrapper/gradle-wrapper.properties`) |
| komunikat „Brak plików modelu” | pliki z sekcji 11 nie trafiły do `model/` ani do `app/src/main/assets/`; skopiuj je i zbuduj ponownie |
| komunikat „Nie udało się wczytać modelu … IR version” | model zapisano nowszą wersją ONNX: podnieś `onnxruntime` w `gradle/libs.versions.toml` |
| czarny podgląd | brak uprawnienia do aparatu: *Ustawienia -> Aplikacje -> TrashCam -> Uprawnienia* |
