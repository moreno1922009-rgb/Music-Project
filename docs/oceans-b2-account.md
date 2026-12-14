# Cuenta de prueba de Oceans 0.8.0 B2

La variante de prueba usa el paquete `app.oceans.music.next.fast`, código 82. Para esta beta, Gradle deja vacías la URL y la clave de Supabase incluso si las variables existen en el entorno. El cliente anterior comprueba la configuración antes de enviar una solicitud. Los callbacks externos, la sincronización de gustos y biblioteca y el traspaso de sesión están desactivados durante la demostración.

## Probar el flujo

1. Abre Ajustes → Cuenta y Pase Oceans. En el primer inicio también puedes seguir como invitado.
2. Elige «Continuar con Google» para simular el acceso con Marina. Este botón abre un perfil ficticio local. No comprueba una cuenta de Google.
3. Cierra la sesión. Para probar el otro método elige «Crear cuenta», usa un correo de prueba y una contraseña de al menos ocho caracteres. El registro inicia la sesión en este dispositivo. La verificación de correo y la recuperación por enlace requieren el servicio remoto.
4. Anota el número del pase, cierra la sesión y prueba una clave errónea. Vuelve a entrar con los datos válidos y comprueba el mismo número en Mi perfil. Reinicia la aplicación para comprobar la restauración.
5. La cuenta activa separa gustos y búsquedas recientes. Canciones, historial de escucha, favoritos, playlists y descargas pertenecen al dispositivo y son visibles para los demás perfiles. El cambio de perfil no borra ni copia esos datos.

## Contrato para el equipo de integración

Los archivos están en `app/src/main/kotlin/com/mochyy/mochymusic/account`.

- `OceansIdentityProvider` expone restauración, acceso o registro por correo, Google y cierre. La implementación recibe los datos de entrada y devuelve una identidad válida. Un error esperado se traduce a `AccountProblem`, con un mensaje apto para mostrarse en pantalla. La restauración sin sesión devuelve null.
- `OceansIdentity` exige un identificador opaco no vacío, un nombre visible y un número de pase positivo. La interfaz muestra el número. El UUID sirve para las claves de preferencias. En B2 ambos son estables por instalación. El número local es correlativo y puede repetirse en otro dispositivo.
- `DeviceIdentityProvider` guarda el estado en DataStore, separado de la biblioteca y de la sesión remota anterior. El correo normalizado identifica el registro local. La contraseña se verifica con PBKDF2 y una sal distinta por perfil. El registro y la selección de perfil se escriben juntos. Usa datos ficticios.
- `OceansAccountViewModel` centraliza los estados de espera, error y sesión. La implementación local se elige cuando el backend está sin configurar. Para el servicio futuro hay que implementar el contrato con el proveedor de identidad, conservar PKCE y la validación del callback de la variante, y resolver el perfil y su pase en el servidor antes de publicar la identidad. Las operaciones remotas anteriores de `OceansSupabase` y el tratamiento de códigos en el ViewModel quedan como referencia para ese adaptador.
- La renovación, el guardado cifrado del token y la revocación pertenecen al adaptador remoto. El pase se asignará una sola vez por usuario en el servidor con restricción de unicidad. Nunca emplear el número local o el UUID de prueba para autorizar solicitudes. La vinculación de la biblioteca requiere consentimiento explícito y una prueba de migración independiente.

Para habilitar el backend en una versión posterior hay que cambiar la selección del proveedor y la configuración de compilación, probar los callbacks en Android y verificar aislamiento de cuentas, restauración y reintentos antes de habilitar los observadores de sincronización.

## Pruebas automatizadas

- `OceansIdentityTest` comprueba la normalización del correo, el hash por perfil y los campos obligatorios.
- `OceansLocalProfileTest` prueba el proveedor en Android. Verifica la estabilidad de los dos pases, el rechazo de una contraseña incorrecta y de registros duplicados, la restauración de sesión y el cierre. Ejecutar con el argumento de instrumentación `disposable=yes` únicamente en un emulador de pruebas sin sesión activa. Deja dos perfiles de prueba en el dispositivo y termina sin sesión.
- `AudioLabDspTest`, `OceanSearchIndexTest` y `OceansLibrarySnapshotTest` cubren parte de la lógica de audio, búsqueda y combinación de bibliotecas. La prueba de combinación usa datos en memoria.
