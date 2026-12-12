# Oceans 0.6.0 — aceptación antes de distribuir

Registrar commit exacto, variante, huella de certificado, dispositivo, Android, fecha y resultado de cada prueba. Marcar solo resultados observados, no revisiones de código.

## Compilación y firma
- [ ] Termina la ejecución anterior 48913638885; ARM64 y Universal aprobados, firma de prueba en curso al registrar. Conservar sus artefactos como evidencia de ese commit, no del HEAD actual.
- [ ] Tras autorización para compilar, ejecutar CI para el HEAD que incluya todos los commits [skip ci].
- [ ] ARM64 y Universal completan las pruebas unitarias y de migración en emulador.
- [ ] APK de prueba con paquete esperado, versionCode 78 y certificado de prueba verificado.
- [ ] Sustituir el keystore expuesto y fijar la huella del nuevo certificado antes de cualquier distribución oficial.

## Android: usar instalaciones y datos de prueba
- [ ] Inicio frío, reapertura, actualización compatible: intro cubre el contenido, gota/sonido y salida correctos.
- [ ] Búsqueda: consulta, historial, filtro local, reproducción, sin conexión y sin resultados.
- [ ] Biblioteca: favoritos, descargas, playlists, crear con/sin portada, filtro y orden.
- [ ] Reproductor: pausa, anterior/siguiente, seek, favoritos, video y retorno a audio.
- [ ] Letras: cuatro estilos, letra sincronizada, simple, ausente; cambiar rápidamente de pista; no mostrar letras antiguas.
- [ ] Tablet horizontal: navegación, panel Ahora suena, letras, dispositivos; teléfono: dock y teclado sin solapamientos.
- [ ] Ajustes y almacenamiento: textos en español, exportación e importación, confirmaciones.
- [ ] Google: acceso, cancelar, volver a Oceans, reiniciar, conservar sesión, cerrar sesión.
- [ ] Exportar ZIP de una beta real y conservarlo fuera de la app; instalar candidato separado, importar, comprobar biblioteca y reiniciar. No desinstalar beta antes de comprobar datos y archivos locales.

## Supabase
- [ ] Proyecto aislado y dos usuarios sintéticos: aplicar migraciones y ejecutar supabase/tests/oceans_integration.sql.
- [ ] Dos instalaciones: verificar sincronización, conflictos, aislamiento y transferencia de canción.
- [x] Migraciones ejecutadas por el propietario tras respaldo actualizado; recuentos, RLS y permisos de funciones comprobados. Pendiente prueba funcional con cuentas sintéticas y restauración completa del respaldo.

## Publicación
- [ ] Equipo aprueba el commit probado, la firma segura y la estrategia de migración.
- [ ] Crear release y actualizar enlaces de descarga solo tras aprobación.
