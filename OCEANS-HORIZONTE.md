# Oceans 1.0.0 · Horizonte

Esta hoja de ruta recoge lo acordado para Android y el estado conocido de Oceans Prueba 1.0.0 B1.

## Compilación de Android en la rama `1.0.0`

Cada desarrollador puede guardar `OCEANS_SUPABASE_URL` y `OCEANS_SUPABASE_PUBLISHABLE_KEY` en su propio `local.properties`, excluido de Git. Usa la URL HTTPS y la clave publicable del mismo proyecto. No hace falta compartir contraseñas ni claves de administración.

Gradle elige la primera fuente que contenga alguna de las dos variables y exige el par completo. El orden es entorno, propiedades de Gradle y archivo local.

- `./gradlew :app:verifyOceansDistribution` comprueba la presencia y el formato de ambos valores sin contactar al servidor.
- Fast y Release ejecutan esta comprobación antes de empaquetar. Para una prueba local intencionada sin estas variables, usa Debug o añade `-Poceans.allowLocalPackage=true` a la compilación.
- Antes de publicar, confirma el acceso real en el APK instalado y prueba la actualización sobre el paquete anterior con la misma firma. El control de configuración no comprueba esos dos pasos.

## 1. Oceans Cloud

- Acceso real con Google y correo más contraseña desde Supabase.
- Elegir una foto durante la configuración del perfil. Mostrarla en el Pase Oceans junto al identificador único.
- Combinar favoritos, playlists e historial local y remoto. Recuperar la biblioteca en otro teléfono y comprobar borrados, reintentos y aislamiento por cuenta.
- Preparar el proyecto `ffjpprapsjbbcesickea` con las migraciones de Pase, gustos, biblioteca y transferencia. Verificar los enlaces de OAuth y el regreso a la app.

**B1.** Foto de perfil y Pase local incluidos. La conexión al proyecto nuevo y las pruebas con cuentas reales siguen pendientes.

## 2. Oceans Connect

- Elegir otro dispositivo de la misma cuenta y continuar la canción desde la misma posición.
- Controlar el reproductor de la tablet desde el teléfono y ver qué equipos están conectados.
- Acompañar la transferencia con una animación y audio estéreo, con opción de silenciar y respeto por el movimiento reducido.
- Mantener identificables la transferencia, el control remoto y la salida de audio local.

**B1.** Hay base para transferencias por cuenta en el código. Falta verificarla con dos equipos y el servidor nuevo.

## 3. Oceans Intelligence 2.0

- Mix diario, sugerencias adaptadas a la hora y tus hábitos, descubrimiento semanal y radio que responde a guardados y saltos repetidos.
- Mantener versiones slowed y sped up en Buscar y excluirlas por defecto de la radio automática.
- Reconocer canciones por micrófono con permiso explícito. Mostrar un resumen mensual animado de escuchas.
- Buscar desde la primera letra, tolerar títulos incompletos y errores, ofrecer más coincidencias y mostrar una animación suave mientras llegan resultados. Mantener la búsqueda local y sin conexión.

**B1.** Incluye el mix diario, el descubrimiento semanal, el resumen mensual y la entrada al reconocimiento por micrófono. Falta comprobar el reconocimiento con música real y medir la relevancia de las recomendaciones.

## 4. Personalización avanzada

- Temas con personalidad propia que cambien la composición del reproductor. Añadir fondos con shaders, un editor, combinaciones compartidas por QR, iconos alternativos y widgets interactivos.
- Centro visual para teléfono y tablet con ruleta, vistas previas y clic estéreo opcional. Aplicar transiciones de color y comparar Clásico, Karaoke, Cine y Ola.
- Conservar Marea, Cristal, Surco, Abisal, Frecuencia y Compacto como opciones del minirreproductor.
- Ecualizador visual que reaccione al audio. Mantener opciones de batería y de movimiento reducido.

**B1.** Incluye códigos QR para compartir combinaciones, accesos a widgets y ajustes de bandas. Quedan el editor completo, los shaders y la validación de los iconos, widgets y visualizador en dispositivos físicos.

## 5. Oceans Flow 2.0

- Océano 3D interactivo con islas musicales, ciclo día y noche, clima según el ambiente musical y reflejos de las portadas.
- Vista ligera para equipos modestos. Detener animaciones fuera de pantalla.
- Intro distintiva con efecto de llenado de agua y montaje de Inicio por bloques. Mantener disponible una experiencia de Inicio sencilla.

**B1.** La escena Flow existente es la base. Queda desarrollar y verificar la experiencia 3D completa.

## 6. Oceans Together

- Perfiles musicales, seguir amigos y mostrar compatibilidad musical.
- Playlists colaborativas y salas de escucha compartida con control de acceso.
- Compartir canciones con tarjetas animadas.

**B1.** Pendiente.

## 7. Experiencia de audio

- Crossfade inteligente, ecualizador paramétrico y normalización de volumen.
- Perfiles de sonido por audífonos, reproducción sin pausas y temporizador para dormir.
- Mantener canción, posición y cola al navegar, rotar o cambiar de tema.

**B1.** Incluye controles de ganancia, frecuencia y factor Q. Falta verificar la continuidad, la normalización y el comportamiento de los perfiles y efectos en equipos reales.

## 8. Calidad y actualizaciones

- Aviso de actualización dentro de Oceans, betas accesibles para todos, descarga con progreso real, verificación de paquete y firma, instalador de Android y reintentos con autorización del usuario.
- Medir batería y memoria, comprobar recuperación ante errores y revisar accesibilidad y fluidez en teléfono y tablet. Probar 60 y 120 Hz cuando el dispositivo lo permita.
- Verificar la migración de cada APK distribuido antes de anunciar compatibilidad o activar una actualización obligatoria. Comprobar favoritos, playlists, orden, portadas y descargas locales.
- Tras validar la versión oficial, agregar los APK y el código exacto al README y a la página de descargas. Conservar el historial y la sección de escritorio.

**Verificado en B1.** El APK universal se instaló encima de Oceans Prueba 0.9.0 en Android 15 con el mismo paquete y firma. Se conservaron la playlist de prueba, su descripción, su portada, el orden de sus dos pistas y el favorito. Esta prueba corresponde al paquete `.fast`. La migración de la beta histórica y las pruebas completas en dispositivos físicos siguen pendientes.
