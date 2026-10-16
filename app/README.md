# app/

Aplikacja TrashCam na Androida. Tu będzie projekt Android Studio.

## Plan

| Element | Technologia |
|---|---|
| język | Kotlin |
| kamera | CameraX (`Preview` + `ImageAnalysis`, klatki w formacie RGBA_8888) |
| model | LiteRT (dawniej TensorFlow Lite), plik z folderu [`../model/`](../model/) skopiowany do `app/src/main/assets/` |
| ekran | podgląd z kamery, klasa, pewność [%], kolor pojemnika, czas predykcji [ms], FPS |

Model musi dostawać obraz przygotowany według umowy z [`../model/README.md`](../model/README.md).

## Wymagania

- Android Studio (aktualna wersja stabilna),
- telefon z Androidem z włączonym **debugowaniem USB** (*Ustawienia → Informacje o telefonie → 7 x Numer kompilacji*, potem *Opcje programisty → Debugowanie USB*).

## Testy i film

Scenariusze testów i lista kontrolna do filmu są w sekcji 12 notebooka. Film nagrywamy wbudowanym nagrywaniem ekranu telefonu, na **żywym obrazie z kamery** (nagranie analizowane offline obniża ocenę do max. 4.0).
