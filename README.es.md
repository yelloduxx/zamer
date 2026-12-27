# Zamer

[![Descargar APK](https://img.shields.io/github/v/release/yelloduxx/zamer?style=for-the-badge&logo=android&logoColor=3DDC84&label=Descargar%20APK&labelColor=172B2A&color=14765A)](https://github.com/yelloduxx/zamer/releases/latest/download/zamer.apk) · [Notas de la versión](https://github.com/yelloduxx/zamer/releases/latest)

<table>
  <tr>
    <td><a href="README.md">English</a></td>
    <td><a href="README.ru.md">Русский</a></td>
    <td><strong>Español</strong></td>
    <td><a href="README.de.md">Deutsch</a></td>
    <td><a href="README.zh-CN.md">简体中文</a></td>
  </tr>
</table>

Zamer es una aplicación de código abierto para Android compatible con los medidores láser de HOTO y Xiaomi. Recibe las mediciones por Bluetooth, calcula áreas, volúmenes y alturas y permite dibujar planos. Funciona sin conexión a internet, sin Mi Home y sin cuenta de Xiaomi.

## Instalación

Descarga el archivo `.apk` de la sección **Assets** de la [última versión](https://github.com/yelloduxx/zamer/releases/latest) y ábrelo en el teléfono. Para conservar las mediciones y los croquis, instala la actualización sobre la versión oficial anterior.

## Funciones

- Elige entre Longitud, Área, Volumen y Altura con los botones o desliza el dedo hacia la izquierda o la derecha.
- Cada medición se asigna al siguiente lado. Toca un lado para volver a medirlo.
- Cada modo conserva las medidas de sus lados incluso al reiniciar la aplicación.
- Los resultados se guardan en el historial. Puedes darles un nombre, como «Suelo de la cocina», y buscarlos por ese nombre.
- El registro guarda todas las mediciones individuales. Toca una reciente para asignarla a un lado.
- Elige metros, centímetros o pies. Los centímetros se muestran con un decimal para conservar la precisión de un milímetro. Puedes elegir el tema claro, oscuro o del sistema y usar los colores de Material You.

## Cómo medir la altura de una pared

Selecciona **Altura** para ver la guía animada. Si eliges **No volver a mostrar**, puedes abrirla de nuevo tocando **ⓘ** en la esquina superior derecha de la tarjeta de medición.

1. Elige el borde trasero como referencia. Apoya el medidor en el suelo, apunta a ras del suelo a la base de la pared y pulsa el botón de medición.
2. Sin mover la esquina trasera, inclina el medidor hacia arriba. Apunta al borde superior de la pared, justo encima del primer punto, y vuelve a pulsar el botón.

La altura es aproximada. Según la forma del medidor, el punto de apoyo puede cambiar al inclinarlo.

## Croquis y exportación

- Dibuja un plano en la cuadrícula o añade medidas y notas a una foto. Si borras el contenido de un croquis por error, toca **Deshacer** para recuperarlo. También podrás deshacer los pasos anteriores.
- Toca una línea para asignarle la siguiente medición. Arrastra la línea seleccionada para moverla. Al arrastrar uno de los dos círculos, una lupa te permite colocar el extremo con precisión. Toca dos veces la línea para introducir la longitud o toca un espacio vacío para quitar la selección.
- Toca un rectángulo. Arrastra una esquina para girarlo sobre su centro o arrastra el interior para moverlo.
- Un anillo verde indica que los extremos se unirán al levantar el dedo. La unión se mantiene al cambiar una medida. Para iniciar otra línea desde un extremo seleccionado, toca primero un espacio vacío.
- En el engranaje puedes elegir metros, centímetros o pies y configurar por separado la alineación, la unión de extremos, la lupa y la escala. Con la escala activa, las nuevas medidas cambian el tamaño de las figuras. Se activa por defecto en los planos y es opcional en las fotos. En una foto, la primera medida define la escala y la perspectiva puede afectar a las proporciones.
- Guarda el croquis en la galería o compártelo como imagen PNG.
- Para abrir un plano en FreeCAD u otro programa de CAD, elige **Exportar → Compartir DXF (CAD)**. El archivo DXF R12 usa milímetros a escala 1:1 y separa las cotas y las notas en capas distintas.
- Consulta la capa `UNMEASURED` para ver las líneas sin medir y `MISMATCH` para las que difieren de la medida real en más de 2 mm. Los croquis sobre fotos no se pueden exportar a DXF porque las fotos no tienen una escala fija.

## Requisitos

- Android 12 o posterior con Bluetooth LE.
- Un medidor HOTO QWCJY001 o Xiaomi MJJGCJYD001QW. No se han probado otros modelos de estas marcas.

**Xiaomi MJJGCJYD001QW** — cambia el punto de referencia en el propio medidor. Cambiar las unidades en Zamer no afecta a la pantalla del dispositivo.

## Vinculación

1. Enciende el medidor.
2. Abre Zamer y concede el permiso de Bluetooth. La aplicación no solicita acceso a la ubicación.
3. Selecciona el medidor en la lista.

El medidor solo admite una aplicación vinculada a la vez. Si lo vinculas con otra, Zamer mostrará «Vuelve a vincular». Toca **Vincular** para volver a conectarlo sin perder el historial.

## Compilación

Necesitas JDK 17 y el SDK de Android (compile SDK 36).

```bash
./gradlew testDebugUnitTest assembleDebug
```

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Estructura del proyecto

| Ruta | Contenido |
|---|---|
| `app/src/main/java/dev/bezh/zamer/ble/` | Detección de dispositivos, conexión GATT, autenticación de Xiaomi y AES-CCM |
| `app/src/main/java/dev/bezh/zamer/domain/` | Modos, cálculos y formato de números |
| `app/src/main/java/dev/bezh/zamer/data/` | Ajustes, vinculación e historial en DataStore |
| `app/src/main/java/dev/bezh/zamer/ui/` | Pantallas de Compose con Material 3 Expressive |
| [`docs/PROTOCOL.md`](docs/PROTOCOL.md) | Protocolo Bluetooth del medidor |

Las pruebas unitarias verifican las operaciones criptográficas con vectores de referencia y reproducen un inicio de sesión grabado y mediciones reales. El token de vinculación usado en las pruebas ya no es válido en ningún dispositivo.

## Agradecimientos

Gracias a [@aManuel2500](https://github.com/aManuel2500) por añadir la compatibilidad con el medidor Xiaomi, la opción de deshacer el borrado de un croquis y la exportación a DXF, así como por las pruebas y la documentación.

## Aviso legal

Zamer es un proyecto independiente. HOTO y Xiaomi no lo desarrollan, avalan ni ofrecen soporte para él. «HOTO», «Xiaomi» y «Mi» son marcas de sus respectivos propietarios.

## Licencia

Zamer se distribuye bajo la [licencia Apache 2.0](LICENSE).
