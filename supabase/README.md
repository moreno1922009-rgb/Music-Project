# Supabase de desarrollo para Oceans

Usa un proyecto de desarrollo separado de producción. Activa el proveedor Email y la confirmación del correo. En **Authentication → URL Configuration → Redirect URLs** añade `app.oceans.music.next.debug://auth/recovery` para la APK debug. Las plantillas predeterminadas sirven: tras confirmar el correo en el navegador, vuelve a Oceans e inicia sesión. Para recuperar la contraseña, abre el enlace en el dispositivo donde lo pediste. Si usas SMTP propio, puedes incluir `{{ .Token }}` como alternativa en el correo de confirmación.

Aplica `migrations/202612080001_oceans_pass.sql` una vez en el proyecto de desarrollo. La base asigna un número bigint por cuenta confirmada. La secuencia comienza en 1 en un proyecto vacío, no reutiliza números y puede dejar saltos si se revierte una transacción. La app pide el número mediante `oceans_my_pass()` con la sesión del usuario. La función usa el ID de autenticación y limita la respuesta al usuario conectado. La tabla privada contiene el ID y el número de pase.

Configura `OCEANS_SUPABASE_URL` y `OCEANS_SUPABASE_PUBLISHABLE_KEY` como variables de entorno o propiedades de Gradle. Usa la URL HTTPS de tu proyecto y la clave `sb_publishable_…`. Mantén los tokens de administración, la contraseña de la base, las claves privadas y los datos de usuarios fuera del repositorio y del APK. Sin estas dos variables, la compilación abre como invitado y no muestra la opción de cuenta.

```sh
./gradlew :app:assembleArm64FossDebug
```

## Comprobaciones en desarrollo

1. Registra dos correos de prueba y confirma sus códigos en paralelo. Comprueba que obtienen números distintos y que la primera asignación de una base nueva empieza en 1.
2. Vuelve a iniciar sesión y solicita el Pase varias veces. Cada cuenta debe conservar el mismo número.
3. Cambia la contraseña desde el enlace y cierra la app. Comprueba que la sesión se puede restaurar y que el número sigue siendo el mismo.
4. Comprueba que una llamada sin sesión a `oceans_my_pass()` no obtiene datos y que los roles anónimo y autenticado no tienen acceso directo a la tabla.
5. Borra una cuenta desechable de desarrollo desde el panel. Verifica que un registro posterior recibe un número nuevo.
