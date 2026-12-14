# Oceans para Android

Oceans es un reproductor nativo en Kotlin, Jetpack Compose y Media3. El catálogo de Audius se consulta sin cuenta ni clave. La reproducción usa el endpoint de streaming y excluye pistas que el catálogo marca como restringidas. La demo «Pulso azul» incluye audio instrumental y letras LRC dentro de la aplicación.

## Oceans para Linux Mint XFCE

**Oceans Desktop 0.1.0** ejecuta la edición de escritorio directamente en Linux con GTK y GStreamer. Incluye búsqueda y reproducción de Audius y la demo «Pulso azul».

- [Descargar instalador .deb](https://raw.githubusercontent.com/moreno1922009-rgb/Music-Project/refs/heads/downloads/desktop/v0.1.0/oceans-desktop_0.1.0_all.deb)
- [Código fuente e instrucciones](https://github.com/moreno1922009-rgb/Music-Project/tree/oceans/desktop/v0.1.0)

```sh
sudo apt install ./oceans-desktop_0.1.0_all.deb
```

Abre Oceans desde **Multimedia** después de instalar.

## Descargas de Oceans para Android

**Si usas la beta 0.5.0, conserva la aplicación instalada.** En Ajustes → Almacenamiento → Exportar datos de usuario, guarda el ZIP fuera de la app. Conserva esa copia hasta comprobar tus canciones, favoritos y playlists en la nueva versión. Si Android pide desinstalar, cancela la instalación.

**Última versión de prueba · Oceans Prueba 0.8.0** para Android 7 o posterior. Elige ARM64 para equipos como la Redmi Pad Pro o universal si tienes dudas. Instala solo una de las dos.

Se instala aparte de la beta 0.5.0 y funciona en modo invitado, sin inicio de sesión ni sincronización. Tu biblioteca sigue en la beta. La migración desde el APK distribuido aún está pendiente de verificación.

Oceans Prueba 0.8.0 se basa en [Mochy Music de realidkroo](https://github.com/realidkroo/mochy-music) y se distribuye bajo [GPL-3.0](https://github.com/moreno1922009-rgb/Music-Project/blob/bd3b937c3cc7effbec46278489b0a13944f779f9/LICENSE).

| Versión | APK | Cambios y código correspondiente |
| --- | --- | --- |
| **v0.8.0 · Oceans Prueba** | [APK ARM64](https://raw.githubusercontent.com/moreno1922009-rgb/Music-Project/refs/heads/downloads/v0.8.0-prueba/Oceans-Prueba-v0.8.0-arm64.apk) · [APK universal](https://raw.githubusercontent.com/moreno1922009-rgb/Music-Project/refs/heads/downloads/v0.8.0-prueba/Oceans-Prueba-v0.8.0-universal.apk) | Inicio con portadas deslizables, Biblioteca con filtros y orden A–Z, reproductor adaptable y mejoras de búsqueda y animaciones. [Código compilado](https://github.com/moreno1922009-rgb/Music-Project/tree/bd3b937c3cc7effbec46278489b0a13944f779f9) |
| **v0.6.0 beta** | [Descargar APK firmadas (ARM64 y universal)](https://github.com/moreno1922009-rgb/Music-Project/actions/runs/49002071502/artifacts/16630698107) | Mejoras de migración, respaldo y restauración de biblioteca, letras, introducción e interfaz adaptable. Backend Supabase habilitado y firma estable verificada. Compilación beta para pruebas; ZIP temporal de Actions (requiere iniciar sesión). [Código compilado](https://github.com/moreno1922009-rgb/Music-Project/tree/96068691c2764b007903bab74fcff8be2e1d59d7) |
| **v0.5.0 beta** | Sin descarga verificada | La beta distribuida puede mostrar la versión interna 0.4.0-beta.2. [Código](https://github.com/moreno1922009-rgb/Music-Project/tree/5f45cff08408c9b54a458dba22d98988de0f3af6) |
| **v0.4.0 beta.1** | [APK ARM64](https://raw.githubusercontent.com/moreno1922009-rgb/Music-Project/refs/heads/downloads/v0.4.0-beta.1/Oceans-v0.4.0-beta.1-arm64-debug.apk) · [APK universal](https://raw.githubusercontent.com/moreno1922009-rgb/Music-Project/refs/heads/downloads/v0.4.0-beta.1/Oceans-v0.4.0-beta.1-universal-debug.apk) | Corrección de renderizado al abrir en tablet. ARM64 para Redmi Pad Pro. [Código](https://github.com/moreno1922009-rgb/Music-Project/tree/refs/tags/v0.4.0-beta.1) |
| **v0.4.0 beta** | [Descargar APK universal](https://raw.githubusercontent.com/moreno1922009-rgb/Music-Project/refs/heads/downloads/v0.4.0-beta/Oceans-v0.4.0-beta-universal-debug.apk) | Teléfonos, tablets y Google TV. Incluye recomendaciones, paletas y Cuenta Oceans. [Código](https://github.com/moreno1922009-rgb/Music-Project/tree/refs/tags/v0.4.0-beta) |
| **v0.3.0** | [Descargar APK ARM64](https://raw.githubusercontent.com/moreno1922009-rgb/Music-Project/refs/heads/downloads/v0.3.0/Oceans-v0.3.0-arm64-debug.apk) | Nueva barra adaptable con progreso interactivo. [Código](https://github.com/moreno1922009-rgb/Music-Project/tree/v0.3.0) |
| **v0.2.0 · Detalles de interfaz** | [Descargar APK ARM64](https://raw.githubusercontent.com/moreno1922009-rgb/Music-Project/refs/heads/downloads/v0.2.0-interface-details/Oceans-v0.2.0-interfaz-detalles-arm64-debug.apk) | Revisión del rediseño. [Código](https://github.com/moreno1922009-rgb/Music-Project/tree/ded598b1ef0379d46fec61bac30984258234a9e4) |
| **v0.2.0 · Tablet** | [Descargar APK ARM64](https://raw.githubusercontent.com/moreno1922009-rgb/Music-Project/refs/heads/downloads/v0.2.0/Oceans-v0.2.0-arm64-debug.apk) | Primera compilación de v0.2.0 con interfaz para tablet. [Código](https://github.com/moreno1922009-rgb/Music-Project/tree/8852726fdd633c19025099097c53f4492b1b0c3a) |
| **v0.1.1** | [Descargar APK](https://raw.githubusercontent.com/moreno1922009-rgb/Music-Project/refs/heads/downloads/v0.1.1/Oceans-0.1.1-debug.apk) | Búsqueda en Audius con filtros y mejoras a la cola. [Notas de versión](https://github.com/moreno1922009-rgb/Music-Project/releases/tag/v0.1.1) |
| **v0.1.0** | [Descargar APK](https://github.com/moreno1922009-rgb/Music-Project/releases/download/v0.1.0/Oceans-debug.apk) | Primera compilación: modo invitado, Audius y demo sin conexión. [Notas de versión](https://github.com/moreno1922009-rgb/Music-Project/releases/tag/v0.1.0) |

Las compilaciones v0.1.x requieren Android 8 o posterior. Las APK ARM64 v0.2.x y v0.3.0 y las APK v0.4.0 beta y beta.1 requieren Android 7 o posterior. Las compilaciones de prueba no siempre comparten paquete o firma. Si Android pide desinstalar una versión anterior, ten en cuenta que desinstalar borra los datos locales de esa app.

## Código de la versión inicial

La documentación de compilación y licencia de abajo corresponde a `main`. Para cada APK de la serie v0.2.0 en adelante, usa el enlace a su código en la tabla.

## Compilación

Requiere JDK 17, Gradle 8.10.2 y Android SDK 35. Define `ANDROID_HOME` con la ruta del SDK y ejecuta `gradle assembleDebug testDebugUnitTest lintDebug` desde este directorio. Gradle deja el APK en `app/build/outputs/apk/debug/app-debug.apk`.

## Alcance de la primera versión

- Importación de enlaces HTTPS públicos de álbumes y playlists de Audius. Al guardar una importación se conservan las coincidencias en la biblioteca del dispositivo.
- Las letras sincronizadas incluidas pertenecen a la demo. La API usada para el catálogo no suministra letras. En el reproductor expandido puedes cargar y guardar un archivo LRC para la pista actual.
- Para habilitar inicio de sesión, registro y recuperación se necesita un proyecto de autenticación por correo para `app.oceans.music` y la integración cliente correspondiente. La compilación actual ofrece acceso como invitado.
- La imagen del mar procede de la referencia de inicio de sesión. Las pantallas y controles se componen en Android.

[Documentación de Audius](https://docs.audius.co/api/)



## Licencia

El código y la demo original «Pulso azul» se publican bajo la licencia MIT. La imagen lunar `moonlit.jpg` procede de una referencia facilitada para el diseño y queda fuera de la licencia MIT. Las pistas del catálogo se transmiten desde Audius y sus derechos corresponden a sus titulares.
