# Oceans para Android

Oceans es un reproductor nativo en Kotlin, Jetpack Compose y Media3. El catálogo de Audius se consulta sin cuenta ni clave. La reproducción usa el endpoint de streaming y excluye pistas que el catálogo marca como restringidas. La demo «Pulso azul» incluye audio instrumental y letras LRC dentro de la aplicación.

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
