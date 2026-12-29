# Supabase de desarrollo para Oceans

Usa un proyecto de desarrollo separado de producción. Activa el proveedor Email y la confirmación del correo. En **Authentication → URL Configuration → Redirect URLs** añade `app.oceans.music.next.debug://auth/recovery` para la APK debug. Las plantillas predeterminadas sirven: tras confirmar el correo en el navegador, vuelve a Oceans e inicia sesión. Para recuperar la contraseña, abre el enlace en el dispositivo donde lo pediste. Si usas SMTP propio, puedes incluir `{{ .Token }}` como alternativa en el correo de confirmación.

Aplica `migrations/202612080001_oceans_pass.sql` una vez en el proyecto de desarrollo. La base asigna un número bigint por cuenta confirmada. La secuencia comienza en 1 en un proyecto vacío, no reutiliza números y puede dejar saltos si se revierte una transacción. La app pide el número mediante `oceans_my_pass()` con la sesión del usuario. La función usa el ID de autenticación y limita la respuesta al usuario conectado. La tabla privada contiene el ID y el número de pase.

Configura `OCEANS_SUPABASE_URL` y `OCEANS_SUPABASE_PUBLISHABLE_KEY` como variables de entorno o propiedades de Gradle. Usa la URL HTTPS de tu proyecto y la clave `sb_publishable_…`. Mantén los tokens de administración, la contraseña de la base, las claves privadas y los datos de usuarios fuera del repositorio y del APK. Sin estas dos variables, Horizonte ofrece perfiles y Pase locales. Las funciones de cuenta en la nube se habilitan al configurar ambas variables para la compilación de prueba.

## Google y retorno a Android

Activa Google en **Authentication → Sign In / Providers → Google**. En el cliente OAuth web de Google Cloud, registra como **URI de redirección autorizada** la que muestra el proveedor en Supabase. Para el proyecto de desarrollo de Horizonte (`ffjpprapsjbbcesickea`) es `https://ffjpprapsjbbcesickea.supabase.co/auth/v1/callback`.

En **Authentication → URL Configuration → Redirect URLs**, añade las URLs exactas de las variantes que uses:

| Variante | Retorno de Google | Recuperación |
| --- | --- | --- |
| Oceans Prueba | `app.oceans.music.next.fast://auth/callback` | `app.oceans.music.next.fast://auth/recovery` |
| APK con el paquete de la beta | `app.oceans.music.next.debug://auth/callback` | `app.oceans.music.next.debug://auth/recovery` |
| Release sin sufijo | `app.oceans.music.next://auth/callback` | `app.oceans.music.next://auth/recovery` |

Establece **Site URL** en la URL HTTPS real del proyecto web. Si falta el retorno exacto en **Redirect URLs**, Supabase puede sustituirlo por **Site URL**, incluido `http://localhost:3000` si todavía es el valor de desarrollo. Android envía el retorno correspondiente a su package ID y canjea el código con PKCE en el mismo dispositivo.

## Biblioteca de cuenta

Aplica también `migrations/202612090001_oceans_music_tastes.sql` y `migrations/202612110001_oceans_library_snapshots.sql` en desarrollo. Este cliente conserva la última instantánea confirmada para comparar las ediciones hechas sin red y reintenta al recibir una revisión en conflicto. La primera sincronización combina las colecciones. Cada cuenta puede acceder solo a su instantánea mediante los RPC autenticados. En Cuenta Oceans, pulsa **Sincronizar biblioteca** para confirmar a qué cuenta se vinculan los datos locales. Tras el primer vínculo, Oceans comprueba los cambios al abrir la app y agrupa las ediciones locales durante 2,5 segundos. Mientras la app está en primer plano, vuelve a consultar la cuenta cada 90 segundos. Al cerrar sesión, deja de sincronizar. Otra cuenta no puede subir la biblioteca vinculada. Los archivos de música y las portadas locales requieren una copia local.

Las portadas HTTPS pueden viajar con la biblioteca. Conserva el ZIP y comprueba las portadas locales y las descargas en Android por separado. Si una playlist borrada en remoto contiene archivos o una portada de este dispositivo, Oceans conserva la copia local.

## Traspaso entre equipos

Aplica `migrations/202612110002_oceans_playback_handoff.sql` en el mismo proyecto. Con Oceans en primer plano y la misma cuenta abierta en ambos Android, elige el destino en **Dispositivos → Equipos de tu Cuenta Oceans**. El origen espera que el destino confirme la reproducción de la canción en la posición solicitada antes de pausar. Los archivos locales y la demo siguen en el dispositivo de origen.

```sh
./gradlew :app:assembleArm64FossDebug
```

## Comprobaciones en desarrollo

1. Registra dos correos de prueba y confirma sus códigos en paralelo. Comprueba que obtienen números distintos y que la primera asignación de una base nueva empieza en 1.
2. Vuelve a iniciar sesión y solicita el Pase varias veces. Cada cuenta debe conservar el mismo número.
3. Cambia la contraseña desde el enlace y cierra la app. Comprueba que la sesión se puede restaurar y que el número sigue siendo el mismo.
4. Comprueba que una llamada sin sesión a `oceans_my_pass()` no obtiene datos y que los roles anónimo y autenticado no tienen acceso directo a la tabla.
5. Borra una cuenta desechable de desarrollo desde el panel. Verifica que un registro posterior recibe un número nuevo.

## Actualización de Oceans 1.0.0

En un proyecto que ya tiene las cuatro migraciones de diciembre, comprueba primero el esquema y conserva una copia de seguridad. Aplica las migraciones pendientes en orden: `202612190001_oceans_horizonte_b2.sql` (Together y Connect) y `20261229015157_oceans_three_artist_taste.sql` (sincronización con tres artistas y tres géneros). No vuelvas a ejecutar las migraciones antiguas sobre tablas existentes. La segunda actualización conserva las preferencias previas y los mismos permisos. Actualiza el servidor antes de distribuir la APK 1.0.0 para que pueda sincronizar selecciones de tres artistas.
