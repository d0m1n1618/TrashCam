# TrashCam - aplikacja na Androida

Aplikacja rozpoznaje rodzaj odpadu na obrazie z kamery telefonu. Korzysta z modelu waste_classifier.onnx wytrenowanego w notebooku TrashCam_trening.ipynb. Na środku podglądu jest kwadrat i model ocenia tylko to, co jest w środku kwadratu, więc przedmiot trzeba ustawić tak, żeby go wypełniał.

Na ekranie widać klasę odpadu, pewność w procentach, kolor pojemnika, czas predykcji w ms i liczbę analizowanych klatek na sekundę. Jeśli pewność jest niższa niż 70%, aplikacja pokazuje "Nie rozpoznano". Rozpoznany przedmiot wraca do "Nie rozpoznano" dopiero, gdy pewność spadnie poniżej 65%, żeby napis nie migał przy wartościach w okolicach progu.

Użyte technologie: Kotlin, CameraX 1.6, ONNX Runtime 1.27, Android Gradle Plugin 9.3, Gradle 9.5. Aplikacja działa na Androidzie 8.0 i nowszym.


## Wymagania

- Android Studio, najlepiej aktualna wersja stabilna
- telefon z Androidem 8.0 lub nowszym i kabel USB (albo emulator, opis niżej)
- internet przy pierwszym otwarciu projektu, bo Gradle pobiera biblioteki


## Uruchomienie

1. Sklonuj repozytorium:

```
git clone https://github.com/d0m1n1618/TrashCam.git
```

2. Pliki modelu (waste_classifier.onnx, labels.txt, bin_mapping.json, model_info.json) są już w folderze model/ w głównym katalogu repozytorium. Gradle sam dodaje je do aplikacji przy budowaniu, więc nic nie trzeba kopiować. Po ponownym treningu wystarczy podmienić te pliki na nowe z sekcji 11 notebooka.

3. W Android Studio wybierz File -> Open i wskaż folder app/ (ten, w którym jest plik settings.gradle.kts), a nie cały folder TrashCam. Pierwsza synchronizacja Gradle trwa kilka minut. Jeśli Studio zaproponuje doinstalowanie Android SDK 37, trzeba się zgodzić.

4. Na telefonie włącz opcje programisty: Ustawienia -> Informacje o telefonie i 7 razy kliknij w Numer kompilacji (u niektórych producentów jest to w Informacje o oprogramowaniu). Potem w Opcjach programisty włącz Debugowanie USB.

5. Podłącz telefon kablem i potwierdź na telefonie zgodę na debugowanie. Telefon pojawi się na liście urządzeń u góry okna Studio. Wybierz go i kliknij Run (zielony trójkąt).

6. Przy pierwszym uruchomieniu aplikacja zapyta o dostęp do aparatu, trzeba go zezwolić. Potem wystarczy skierować kamerę na przedmiot tak, żeby był w kwadracie.

Jeśli zamiast instalacji przez kabel potrzebny jest plik APK, można go zbudować przez Build -> Generate App Bundles or APKs -> Generate APKs. Plik pojawi się w app/build/outputs/apk/debug/app-debug.apk (licząc od folderu app/) i można go przesłać na telefon (trzeba zezwolić na instalację z nieznanych źródeł).


## Budowanie z terminala

Też działa, ale Studio i tak warto otworzyć raz wcześniej, bo tworzy plik local.properties ze ścieżką do Android SDK. Bez niego trzeba ustawić zmienną ANDROID_HOME. Potrzebna jest też Java 17 lub nowsza.

```
cd app
./gradlew assembleDebug     # buduje APK
./gradlew installDebug      # buduje i instaluje na podłączonym telefonie
./gradlew test              # testy jednostkowe
```

Na Windowsie zamiast ./gradlew używa się gradlew.bat.


## Emulator

Aplikację da się uruchomić na emulatorze, ale tylna kamera emulatora pokazuje wirtualny pokój. Można w nim powiesić własne zdjęcie, np. z TrashNet: w Extended controls (przycisk "..." obok emulatora) -> Camera -> Virtual scene images dodać obraz na ścianę (Wall) albo stół (Table). Obrazy są w jadalni, za drzwiami za początkową pozycją kamery. Kamerą porusza się trzymając Shift (W i S do przodu i do tyłu, myszką obrót). Jeśli zakładki Camera nie ma, trzeba uruchomić emulator w osobnym oknie zamiast w panelu Android Studio.

Druga opcja to kamera laptopa: w Device Manager przy urządzeniu wirtualnym kliknąć ołówek, wejść w ustawienia zaawansowane i ustawić tylną kamerę na webcam0.

Czasy predykcji na emulatorze zależą od komputera, więc do pomiarów trzeba używać prawdziwego telefonu.


## Testy

Testy jednostkowe są w app/src/test. Sprawdzają skalowanie obrazu (porównanie z Pillow), wyznaczanie kwadratu i uśrednianie wyniku. Uruchamia się je w Studio (prawy przycisk na app/src/test -> Run Tests) albo przez ./gradlew test.


## Jak aplikacja przygotowuje obraz dla modelu

Kroki są takie same jak w sekcji 11 notebooka, inaczej model dostawałby inne dane niż przy treningu:

1. klatka z kamery w RGBA (ok. 640 x 480), tylko ta część, która jest widoczna na ekranie
2. wycięcie kwadratu ze środka i obrót do pionu (core/RoiMath.kt)
3. skalowanie do 224 x 224 tak samo jak PIL.Image.resize z BILINEAR w treningu (core/PilBilinearResizer.kt)
4. wejście modelu: float32 [1, 224, 224, 3], RGB, wartości 0-255 (normalizacja jest w samym modelu)
5. wyjście: prawdopodobieństwa klas w kolejności z labels.txt, pojemnik z bin_mapping.json

Wynik jest dodatkowo uśredniany w czasie (stała czasowa 0,6 s), żeby pewność nie skakała przy drobnych ruchach ręki.


## Pliki

Kod aplikacji jest w app/src/main/java/pl/trashcam/.

- app/build.gradle.kts - konfiguracja i dołączanie plików z ../model/
- gradle/libs.versions.toml - wersje bibliotek
- MainActivity.kt - ekran, uprawnienie do aparatu, CameraX, wyświetlanie wyniku, próg pewności
- ui/FocusSquareView.kt - rysowanie kwadratu i przyciemnienia wokół niego
- camera/FrameAnalyzer.kt - analiza klatki: wycięcie, skalowanie, model, uśrednianie
- ml/WasteClassifier.kt, ml/ModelLabels.kt - ONNX Runtime oraz wczytanie labels.txt i bin_mapping.json
- core/ - kod bez zależności od Androida (skalowanie, geometria kwadratu, próg, kolory pojemników)


## Parametry, które można zmieniać

- SQUARE_SIDE_FRACTION w core/RoiMath.kt, domyślnie 0.8 - bok kwadratu jako część krótszego boku podglądu
- CONFIDENCE_THRESHOLD w MainActivity.kt, domyślnie 0.7 - od tej pewności pokazywana jest klasa
- CONFIDENCE_HYSTERESIS w MainActivity.kt, domyślnie 0.05 - o ile pewność musi spaść poniżej progu, żeby wrócić do "Nie rozpoznano"
- PROB_TIME_CONSTANT_SEC w camera/FrameAnalyzer.kt, domyślnie 0.6 - uśrednianie w czasie, większa wartość daje stabilniejszy, ale wolniejszy wynik


## Najczęstsze problemy

- "incompatible version of the Android Gradle plugin" przy otwieraniu projektu - trzeba zaktualizować Android Studio albo obniżyć agp w gradle/libs.versions.toml (razem z wersją Gradle w gradle/wrapper/gradle-wrapper.properties)
- komunikat "Brak plików modelu" w aplikacji - w folderze model/ brakuje plików z notebooka, trzeba je tam wrzucić i zbudować aplikację jeszcze raz
- błąd z "IR version" przy wczytywaniu modelu - model został zapisany nowszą wersją ONNX, trzeba podnieść onnxruntime w gradle/libs.versions.toml
- czarny podgląd - aplikacja nie ma dostępu do aparatu, można go włączyć w Ustawienia -> Aplikacje -> TrashCam -> Uprawnienia
