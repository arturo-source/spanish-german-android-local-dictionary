# Diccionario ES·DE

Diccionario español ↔ alemán para Android, **sin conexión**, sin anuncios, sin permisos y sin recoger datos.
Está hecho en Kotlin y pensado para que todo sea instantáneo.

**[Descargar el APK](https://github.com/arturo-source/spanish-german-android-local-dictionary/releases/latest)** (Android 8 o posterior)

| Búsqueda | Sustantivo | Verbo | Ejemplos | Historial |
|---|---|---|---|---|
| ![Búsqueda](docs/screenshots/search.png) | ![Sustantivo](docs/screenshots/noun.png) | ![Verbo](docs/screenshots/verb.png) | ![Ejemplos](docs/screenshots/examples.png) | ![Historial](docs/screenshots/history.png) |

## Qué hace

- **Un solo buscador** para los dos idiomas. No hace falta elegir dirección, ni escribir tildes o diéresis: `madchen` y
  `maedchen` encuentran *Mädchen*.
- **Encuentra formas conjugadas y declinadas**: `fuimos` → *ir*, `gegangen` → *gehen*, `Häuser` → *Haus*, `fährt ab` →
  *abfahren*. También sugiere palabras parecidas si hay una errata.
- **Verbos**: todas las conjugaciones, simples y compuestas, con *vosotros* (y *vos* donde cambia).
- **Busca también dentro de las frases**: `tengo hambre` muestra cómo se dice en contexto.
- **Resto de palabras**: traducciones, acepciones, sinónimos, antónimos, expresiones, plural, declinación de sustantivos
  y adjetivos.
- **Pronunciación** (AFI; en español, la de España), **género** (masculino, femenino, neutro) y **categoría gramatical**.
- **Colores por género** en los sustantivos de los dos idiomas: masculino azul, femenino rojo, neutro verde. Siempre con su
  artículo, también en los casos especiales: *el agua* (en rojo, porque es femenino), *las gafas*.
- **Interfaz en español y en alemán**, según el idioma del móvil. Desde Android 13 también se puede elegir solo para esta
  app en los ajustes del sistema.
- **Frases de ejemplo** reales con su traducción.
- **Español de España primero**: *Kartoffel* → *patata*, *Handy* → *móvil*. Las variantes americanas aparecen marcadas
  con «Am.».
- **Historial** y **palabras guardadas**.
- **Repaso de las palabras guardadas** con repetición espaciada: lo que ya sabes vuelve a salir a los 1, 3, 7, 16, 35 y 90
  días; lo que fallas, en la misma sesión.
- Selecciona texto en cualquier app y elige «Diccionario ES·DE» en el menú.
- **Tema** claro, oscuro o el del sistema, con los colores de tu fondo de pantalla (Android 12) o los de la app.

## Datos

| | |
|---|---|
| Entradas | 188.359 (94.446 en español y 93.913 en alemán) |
| Verbos con conjugación completa | 28.386 |
| Entradas con pronunciación | 127.877 |
| Pares de frases de ejemplo | 43.101 |

Ningún diccionario libre español-alemán es suficiente por sí solo, así que la base combina varias fuentes:

| Fuente | Qué aporta | Licencia |
|---|---|---|
| [Wikcionario](https://es.wiktionary.org), [Wiktionary alemán](https://de.wiktionary.org) e [inglés](https://en.wiktionary.org), extraídos con [Wiktextract](https://kaikki.org) | Definiciones, traducciones, sinónimos, pronunciación, conjugaciones y declinaciones | [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/deed.es) |
| [WikDict](https://www.wikdict.com) | Traducciones adicionales | [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/deed.es) |
| [Tatoeba](https://tatoeba.org) | Frases de ejemplo (cada una muestra su autor) | [CC BY 2.0 FR](https://creativecommons.org/licenses/by/2.0/fr/) |

Cada traducción recibe una puntuación según cuántas fuentes la confirman y cuántas veces aparece de verdad en las
frases traducidas de Tatoeba. Así salen primero las habituales y se descarta casi todo el ruido.

El género de los sustantivos españoles se contrasta entre las fuentes, porque el Wikcionario tiene cientos equivocados
(«valentía» figura como masculino). Las excepciones, revisadas a mano, están en `tools/dictionary/genders.py`.

Son datos hechos por voluntarios: puede haber errores y huecos. Unas 14.500 entradas de verbos solo tienen definición y
conjugación, sin traducción.

## Por qué va rápido

- **Los identificadores van ordenados por utilidad.** La palabra más útil tiene el id 1. «Las 40 mejores» son las 40
  primeras filas del índice, así que ninguna búsqueda ordena resultados.
- **FTS5** con índices de prefijo de 1 a 3 letras para las palabras, y otro índice FTS5 para las formas flexionadas. Con
  `detail=none` y sin copia del contenido, el segundo ocupa unos 10 MB.
- **SQLite propio** (`androidx.sqlite` bundled): FTS5 no está garantizado en el SQLite del sistema.
- **Una ficha es una lectura.** Todo lo que muestra está en un único registro binario: 277 bytes de media, frente a 440
  en JSON y 364 en CBOR, y se decodifica casi el doble de rápido que JSON.
- **Solo se guardan los tiempos simples.** Los compuestos («habría ido», «wäre gegangen») se generan al vuelo.
- **Sin espera al teclear.** Una búsqueda tarda menos que un fotograma, así que no hay retardo artificial.
- Sentencias precompiladas, fichero mapeado en memoria, consultas fuera del hilo de la interfaz, R8 y *baseline profile*.

Medido con `PerformanceTest` en un servidor x86 (un móvil tardará más, pero sobra margen):

| Operación | Mediana |
|---|---|
| Buscar mientras se escribe | 0,06–0,12 ms |
| Forma conjugada (`gegangen`) | 0,02 ms |
| Errata (`schmeterlinng`) | 3,3 ms |
| Leer una ficha completa | 0,01 ms |

La primera vez que se abre, la app descomprime la base (85 MB). Después de eso arranca directamente.

## Estructura

```
core/              Kotlin puro: búsqueda, formato binario, tablas verbales, historial. Se prueba sin emulador.
app/               Interfaz: Jetpack Compose y Material 3 (colores del sistema, tema claro y oscuro).
tools/dictionary/  Scripts de Python que generan la base de datos.
```

## Desarrollo

```sh
./gradlew :core:test                            # tests, contra la base real
python3 -m unittest discover -s tools/dictionary  # calidad del diccionario
./gradlew :app:assembleRelease                  # APK
./gradlew :app:connectedDebugAndroidTest        # tests de la interfaz, con un dispositivo conectado
```

**CI** (`.github/workflows/ci.yml`): en cada push y PR pasa los tests y el lint, compila el APK y prueba la app en un
emulador, incluida la versión de release minificada.

### Regenerar el diccionario

La base ya viene en el repositorio. Para actualizarla (unos 5 GB de descargas y pocos minutos, solo con Python 3):

```sh
tools/dictionary/fetch.sh data/raw
python3 tools/dictionary/extract.py data/raw data/work
python3 tools/dictionary/build.py data/raw data/work data/dictionary.db
gzip -9 -n -c data/dictionary.db > app/src/main/assets/dictionary.bin
```

### Publicar una versión

1. Una sola vez: crea la clave de firma y guárdala en *Settings → Secrets and variables → Actions*. **Haz una copia**: sin
   ella, Android no dejará actualizar la app instalada.
   ```sh
   keytool -genkeypair -keystore release.keystore -alias esde -keyalg RSA -keysize 4096 -validity 10000
   base64 -w0 release.keystore   # -> SIGNING_KEYSTORE_BASE64
   ```
   Los otros dos secretos son `SIGNING_PASSWORD` y `SIGNING_ALIAS` (`esde`).
2. Cambia `app.version` en `gradle.properties`.
3. En *Actions → Release*, pulsa **Run workflow**. Compila, firma y publica el APK. También se lanza al subir un tag:
   `git tag v1.0.0 && git push origin v1.0.0`.

## Licencia

- **Código**: [MIT](LICENSE).
- **Base de datos** (`app/src/main/assets/dictionary.bin`): [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/deed.es),
  por ser una obra derivada de las fuentes anteriores. Las frases de ejemplo son CC BY 2.0 FR.
