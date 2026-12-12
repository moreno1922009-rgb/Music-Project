# Continuidad Oceans 0.6.0 — candidato de verificación

Estado: desarrollo, no distribución oficial. No publicar ni activar avisos obligatorios hasta validar con el equipo.

## Revisiones
- Base beta distribuida: 5f45cff08408c9b54a458dba22d98988de0f3af6.
- Trabajo recuperado: 97e0aa1a82ab184f7aec3ddc3e24253a05d382db (22 commits sobre la base).
- Rama de verificación: oceans/v0.6.0. El SHA candidato y los resultados se identifican en Actions de esa rama; no se declara probado este cambio todavía.
- Último registro anterior: https://github.com/moreno1922009-rgb/Music-Project/actions/runs/48892737101. Compilaciones universal y ARM64 completadas, prueba de Android bloqueada por AVD inexistente, firma oficial omitida.

## Compilación
JDK 21, Gradle Wrapper del repositorio, SDK Android 37, NDK 27.0.12077973, CMake 3.22.1. Ver workflow .github/workflows/build.yml para preparación del runner y resolución Hilt.
- Control beta: checkout de la base y `./gradlew :app:assembleUniversalFossDebug`.
- Candidato: `./gradlew :app:assembleUniversalFossDebug :app:assembleArm64FossDebug --no-configuration-cache --console=plain`.
- Prueba de combinación: `./gradlew :app:testArm64FossDebugUnitTest --tests com.mochyy.mochymusic.account.OceansLibrarySnapshotTest`.
- CI compila las dos variantes, comprueba paquete, ABI, versión y huella, y prueba migración con emulador API 34. Los logs se guardan como artefactos.
- Beta: versionName 0.4.0-beta.2, versionCode 77, paquete app.oceans.music.next.debug. Candidato: 0.6.0, 78; debug conserva .debug, release usa app.oceans.music.next, fast usa .fast.

## Backend y OAuth
Configurar variable de repositorio OCEANS_SUPABASE_URL y secreto OCEANS_SUPABASE_PUBLISHABLE_KEY juntos; sin ambos, las compilaciones de prueba operan en modo invitado. No se cambian proyectos, cuentas ni datos remotos desde CI. El propietario debe confirmar el proyecto usado por la beta y autorizar acceso al equipo. Aplicar las migraciones de supabase/migrations solo tras revisar el entorno y respaldarlo. No usar claves de servicio en el cliente.
Verificar Google proveedor, Site URL y redirect allowlist: app.oceans.music.next.debug://auth/callback y app.oceans.music.next://auth/callback (y recovery cuando corresponda); variantes fast solo si se autorizan. Validar inicio, cancelación, retorno, sesión, Pase, dos cuentas y dos instalaciones. Pendiente acceso autorizado y pruebas reales.

## Firma y migración
Huellas públicas reportadas, pendientes de cotejar con los APK reales:
- Beta entregada: f4893c3867bc475f8d8da6e5b4f8e9cd66c9ea964cdd818332d70b0713eea701.
- Beta Actions: 767d97678dc89ff19b95c9eede9d4deaa88389165226b0855a477f44f5db08.
Configurar OCEANS_KEYSTORE_BASE64, STORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD mediante secretos autorizados. Una misma firma CI para beta reconstruida y candidato solo prueba compatibilidad del esquema, no actualización del APK distribuido. Para actualización real comprobar firma, mismo paquete y versionCode superior con APK entregado. Release sin sufijo requiere transferencia desde .debug. Exportar ZIP fuera de la app, instalar por separado, importar y verificar antes de retirar la beta. No desinstalar ni limpiar datos reales durante pruebas. Revisar pistas locales, portadas y descargas por separado. Ver docs/oceans-beta-library-migration.md.
Datos: Room/SQLite, DataStore, archivos locales, preferencias remotas y snapshots de biblioteca; revisar compatibilidad y aislamiento antes de activar sincronización en producción.

## Pruebas pendientes
- CI del candidato, migración instrumentada y restauración tras reinicios.
- APK distribuido auténtico, actualización o transferencia, instalación limpia.
- Google y biblioteca real, estilos Clásico/Karaoke/Cine/Ola, intro en frío, búsqueda, reproducción, biblioteca, playlists, ajustes y minirreproductor en teléfono/tablet; comparar capturas.
- Verificar que ningún aviso de actualización obligue a migrar antes de validar.
- Registrar SHA del APK, huella, evidencia y resultados reales.

## Publicación
Solo con aprobación del equipo y pruebas completas: construir ARM64 y universal firmados desde la revisión validada, verificar certificados, package ID y SHA-256; etiqueta v0.6.0, Release y fila de descargas según esquema existente. Enlazar código y este documento. No alterar main ni ramas anteriores durante verificación.

## Incidencia de verificación posterior
La ejecución 48898432080 compiló ambas variantes y arrancó el emulador. Falló antes de exportar, en OceansMigrationTest.isolated, porque exigía una URL Supabase no vacía. La prueba local debe ejecutarse sin backend: CI fuerza configuración vacía en ambas compilaciones de prueba y el test verifica el aislamiento. Los artefactos guest-debug son exclusivamente para pruebas, no para distribución ni validación de OAuth. La firma oficial y las pruebas con backend autorizado siguen siendo requisitos independientes. Registro: https://github.com/moreno1922009-rgb/Music-Project/actions/runs/48898432080.

La ejecución 48904106275 falló en Universal al resolver el marcador del plugin Protobuf 0.9.6. Se añade resolución directa al módulo com.google.protobuf:protobuf-gradle-plugin sin cambiar versión, en ambos bloques CI. Pendiente verificar nuevo build.

## Ajuste de introducción Oceans
La animación de arranque pasa de 1320 a 2400 ms, impacto a 600 ms (25% del recorrido), marca y texto permanecen visibles hasta la transición final de 320 ms. La capa consume toques mientras cubre la navegación y espera los recursos esenciales con límite de 2500 ms. Se conserva la preferencia de animaciones y el sonido existente. Requiere prueba visual y auditiva en teléfono/tablet; no se declara validada.

## Letras
Se explica en personalización qué ofrece cada estilo y la limitación del karaoke sin tiempos por palabra. Ola elimina la transición de desplazamiento al desactivar animaciones; Cine conserva su línea activa a escala normal. Pendiente prueba visual con LRC por línea, letras por palabra y letras no sincronizadas.

## Adaptación de interfaz
La barra lateral limita el texto largo con elipsis; el dock ancho reduce controles secundarios si el espacio efectivo es inferior a 680 dp, manteniendo título y transporte principal. Se conservan los controles completos en anchos mayores. Pendiente verificar capturas y accesibilidad en teléfono/tablet, rotación y ventanas divididas.

## Firma permanente y resultado de CI
La ejecución https://github.com/moreno1922009-rgb/Music-Project/actions/runs/48905408216 terminó correctamente para ARM64 y universal, incluida la prueba local de transferencia. No valida la firma distribuida ni OAuth. Se requiere la variable pública OCEANS_SIGNING_CERT_SHA256 con la huella de la nueva clave de release, además de los secretos existentes. CI coteja el certificado del almacén y de ambos APK contra esa huella y registra commit, huella y checksums en el artefacto. El paquete estable previsto es app.oceans.music.next, distinto de la beta .debug; conservar la beta instalada hasta verificar la importación real. No publicar automáticamente.

## Verificación de firma de prueba
La configuración de secretos y variables fue completada por el equipo. El certificado actualmente configurado se considera comprometido porque se compartieron el almacén codificado y su contraseña; solo debe usarse para pruebas internas en instalaciones desechables. No distribuir ni adoptar como firma permanente. Sustituir el almacén, contraseñas y huella antes de cualquier entrega oficial. La ejecución 48907686238 falló por HTTP 429 de Maven Central en Universal; se limita el paralelismo de la matriz y se cancela la verificación obsoleta de la misma rama. Se inicia una ejecución nueva para leer la configuración actual. No se modifica Supabase ni se publica una release.

## Interfaz: cambios sin ejecución de CI
Se añade panel tablet Ahora suena con portada real, controles, progreso, dispositivos y acceso a letras; encabezado e icono de búsqueda, acción Nueva playlist visible desde cualquier pestaña de biblioteca, cuadrícula adaptable, formulario con ancho acotado, logo en ajustes y portada mayor en dock. Commit con [skip ci] por petición del equipo para no cancelar la compilación firmada anterior. Estos cambios aún no están compilados ni comparados visualmente en un dispositivo. No se modifican datos ni backend.

## Almacenamiento y transferencia (sin CI)
Se mejora la leyenda para evitar comprimir el texto en teléfono, se aclaran las advertencias de importación y la conservación del ZIP, y se conserva el nombre real de la carpeta de exportación por compatibilidad. Cambios de presentación, no del formato del respaldo. Pendiente verificar en APK. Commit omitido en CI por petición del equipo.

## Cambio rápido de pista
La pantalla de letras descarta resultados de Room cuyo ID no coincide con la pista actual y restablece seguimiento e inmersión al cambiar canción. La sincronización de letras de video también descarta pares de IDs distintos. Pendiente validar salto rápido de canción, letra ausente y reproducción continua en APK. Commit sin CI por petición del equipo.

## Revisión OAuth (sin CI)
Se confirma por revisión estática que el retorno usa APPLICATION_ID y coincide con el filtro del manifiesto para auth/callback y auth/recovery. Un retorno Google sin código o sin verificador elimina el intento pendiente y ofrece un mensaje de reintento. No se modifica la sesión existente, Supabase ni las credenciales. Pendiente validar inicio, cancelación, retorno y persistencia en el APK firmado. Commit con [skip ci].

## Pruebas SQL aisladas
Se añade `supabase/tests/oceans_integration.sql` para ejecutar con psql en un proyecto de pruebas que tenga ambas migraciones y dos usuarios ficticios limpios: `psql -X -v ON_ERROR_STOP=1 -v user_a=UUID_A -v user_b=UUID_B -f supabase/tests/oceans_integration.sql`. Comprueba permisos, revisiones, conflicto, datos inválidos, aislamiento y confirmación de transferencia. La transacción termina en rollback. No ejecutar en producción. El script aún no se ha ejecutado contra PostgreSQL/Supabase; no representa una prueba superada. Commit sin CI.

## Cierre de preparación
Panel tablet muestra hasta tres dispositivos reales de la cuenta cuando existen, con envío y estado; el diálogo de dispositivos sigue disponible. Se añade `PRUEBAS_ACEPTACION_OCEANS.md` con condiciones de aceptación y separación entre código preparado y resultados observados. El entorno de esta revisión no tiene PostgreSQL ni Docker para ejecutar las migraciones de forma aislada. Sin CI nuevo ni cambios en Supabase.

## Registro de despliegue de Supabase y CI — 11 de diciembre de 2026 (Colombia)
El propietario ejecutó ambas migraciones en oceans-dev (producción), después de generar un respaldo actualizado de 411 KB con permisos 600 y comprobar su lectura con pg_restore (código 0; restauración completa no ensayada). Las dos operaciones devolvieron éxito. Según las capturas y la comprobación comunicada por el propietario, se conservaron los recuentos de 14 usuarios, 14 pases y 14 registros de gustos; las tres tablas nuevas tienen RLS y las cinco funciones deniegan EXECUTE a anon y lo conceden a authenticated. No se ejecutó el script de integración aislado. Queda validar datos reales, aislamiento funcional y transferencia desde dos instalaciones de prueba. No volver a aplicar los scripts CREATE ya ejecutados. La ejecución 48913638885 (bf6b68c) completó ARM64, Universal y el chequeo de firma; la tarea de APK firmados de prueba seguía ejecutándose al consultar. Los commits posteriores con [skip ci] no están incluidos en ese APK. Mantener la firma de prueba fuera de distribución, no publicar ni retirar la beta.

## Revisión preventiva final
Revisión estática focalizada de sincronización de biblioteca, combinación de snapshots, sesión OAuth, transferencia y panel tablet. Se añaden verificaciones de identidad de cuenta tras el sondeo y antes de reproducir o confirmar una transferencia; el verificador Google se elimina incluso cuando el intercambio PKCE falla, evitando reutilización de intentos consumidos. Pendiente compilar y probar estos cambios, incluyendo cambio de cuenta durante transferencia y reintento OAuth. No constituye una auditoría exhaustiva de todos los archivos ni una prueba de ejecución. Sin cambios de SQL, firma o publicación.

## Diagnóstico de compilación Release
La ejecución 48913638885 alcanzó BUILD SUCCESSFUL en ambas variantes Release pero el paso posterior de verificación terminó con código 1 sin diagnóstico específico. Lint notificó 28 ExtraTranslation correspondientes a nueve nombres sin recurso base; se añaden sus valores predeterminados. Se refuerza la verificación de APK con diagnóstico explícito de ruta, certificado, paquete y versión, manteniendo la comparación estricta de firma fijada. R8 emitió advertencias de metadatos Kotlin, no un fallo de compilación; no se cambia el toolchain sin prueba de compatibilidad. Pendiente ejecutar CI sobre el nuevo HEAD. No se cambia la clave ni se publica.
