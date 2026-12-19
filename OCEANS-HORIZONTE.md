# Oceans 1.0.0 · Horizonte

Esta hoja de ruta recoge lo acordado para Android y el estado conocido de Oceans Prueba 1.0.0 B1.

## Compilación de Android en la rama `1.0.0`

Cada desarrollador puede usar su propio `local.properties`, excluido de Git. Usa la URL HTTPS y la clave publicable del mismo proyecto. Las contraseñas y las claves de administración quedan fuera de la app.

| Variante | URL y clave publicable | Verificación antes de empaquetar |
| --- | --- | --- |
| Debug, Fast y Profileable | `OCEANS_SUPABASE_URL` y `OCEANS_SUPABASE_PUBLISHABLE_KEY` | `./gradlew :app:verifyOceansDistribution` para Fast |
| Release | `OCEANS_PRODUCTION_URL` y `OCEANS_PRODUCTION_PUBLISHABLE_KEY` | `./gradlew :app:verifyOceansProduction` |

Gradle busca cada par en el entorno, las propiedades de Gradle y el archivo local, en ese orden. La primera fuente que defina alguno de los valores debe aportar el par completo. Release nunca hereda los valores de desarrollo. Gradle rechaza la URL de pruebas conocida y que se reutilice la URL o la clave entre los dos entornos configurados.

Las verificaciones funcionan sin red. Comprueban el formato y la separación local de los valores. Para probar sin credenciales, usa Debug o añade `-Poceans.allowLocalPackage=true` únicamente en pruebas locales. Antes de distribuir Release, verifica el proyecto de producción, el acceso público de Google y los enlaces de regreso a Android `app.oceans.music.next://auth/callback` y `app.oceans.music.next://auth/recovery`. Fast y Debug usan sus propios identificadores de aplicación.

### Biblioteca y restauración

Al importar un ZIP, Oceans pausa la sincronización automática de la biblioteca hasta que el usuario confirme la cuenta en **Sincronizar biblioteca** y la combinación se complete. La pausa se conserva al reiniciar. El modo sin conexión también pausa la sincronización de la biblioteca.

El modo sin conexión también pausa la sincronización de gustos. Al recuperar la conexión se pueden enviar los cambios pendientes desde Cuenta o Perfil. Si el usuario desactiva la sincronización del historial, los cambios exclusivos del historial dejan de iniciar una consulta de biblioteca.

### Estimación de actividad

Tras una sincronización correcta, si Connect confirma que solo hay un equipo activo, la biblioteca se consulta cada 270 segundos. Los cambios locales se siguen agrupando durante 2,5 segundos y se procesan sin esperar al siguiente control periódico. La espera mínima entre intentos automáticos es de 10 segundos después de un éxito o de 90 después de un fallo. La sincronización manual sigue disponible en línea.

| Durante una hora en primer plano | Ciclos periódicos de biblioteca | Consultas de presencia de Connect |
| --- | ---: | ---: |
| Un equipo sin cambios | 13 | 400 |
| Con otro equipo activo | 40 | 1.800 |

Estimación por dispositivo con la biblioteca vinculada, sin contar la apertura, el tiempo de red, los cambios locales ni los reintentos. Una sala de Together abierta añade unas 400 consultas por hora en espera o 1.800 durante la escucha. Un ciclo puede incluir varias solicitudes. Las cifras permiten estimar actividad y deben contrastarse con el tráfico medido antes de estimar costes de producción.

En la simulación local, una biblioteca ficticia de 500 canciones y 100 favoritos, sin historial ni listas, ocupó 114.063 bytes de JSON. Si 100 equipos reciben una copia completa por cada comprobación periódica, 13 comprobaciones suponen unos 148 MB en una hora frente a 456 MB con 40. El cálculo excluye la compresión, las cabeceras, Connect, Together y la reproducción de música.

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
