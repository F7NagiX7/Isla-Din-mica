# Isla Dinámica

App Android de Isla Dinámica, inspirada en la Dynamic Island del iPhone: una isla negra flotante encima de otras apps que muestra información en tiempo real.

Diseño en negro, blanco y gris. Toda la app está en español. Pensada para teléfonos de gama baja.

## Descargar el APK

Cada cambio en `main` compila un APK automáticamente con GitHub Actions:

- **Desde el teléfono:** pestaña **Releases**, versión **«ultima»**, archivo `IslaDinamica-vN.apk`.
- **Desde Actions:** cada ejecución deja el APK como artefacto.

Todas las versiones usan la misma firma, así que cada APK nuevo se instala encima del anterior sin desinstalar.

## Activar la isla

1. Abre la app y toca **Activar en Accesibilidad**.
2. Busca **Isla Dinámica** y actívala.
3. Toca **Permitir acceso a notificaciones** y activa **Isla Dinámica**.
4. En Android 13 o superior, si aparece bloqueada: abre **Información de la app**, toca **⋮** y elige **Permitir ajustes restringidos**. Después vuelve a los pasos 2 y 3.

## Arquitectura

| Decisión | Motivo |
|---|---|
| Kotlin + vistas nativas, sin AndroidX ni Compose | APK pequeño y poco uso de RAM en gama baja |
| Isla dibujada desde un `AccessibilityService` (`TYPE_ACCESSIBILITY_OVERLAY`) | Funciona en Android Go, donde no existe el permiso «mostrar sobre otras apps». Además puede dibujar sobre la barra de estado |
| La isla se dibuja directamente en el `Canvas` | Sin layouts anidados: menos trabajo por fotograma |
| Ventana del tamaño exacto de la isla | Los toques fuera de la isla llegan a la app de abajo |
| Ajustes en `SharedPreferences`, con escucha de cambios | Cada cambio se aplica al instante en la isla (vista previa en vivo) |
| R8 + reducción de recursos en release | APK más ligero |
| minSdk 26 (Android 8.0) | Cubre casi todos los teléfonos actuales |

```
app/src/main/java/com/f7nagix7/isladinamica/
├── MainActivity.kt               Pantalla principal (permisos, modo, notificaciones)
├── PersonalizarActivity.kt       Personalización con vista previa en vivo
├── EditorActivity.kt / EditorView.kt   Editor visual: mover y redimensionar con los dedos
├── IslaAccessibilityService.kt   Servicio que mantiene la isla en pantalla
├── NotificacionesService.kt      Recibe notificaciones y las manda a la isla
├── MusicaMonitor.kt              Lee la música de cualquier reproductor
├── Ajustes.kt                    Claves y valores por defecto de la configuración
└── isla/
    ├── ContenidoIsla.kt          Qué muestra la isla + IslaHub (une servicios y controlador)
    ├── IslaController.kt         Ventana flotante: estados, modos y animaciones
    └── IslaView.kt               Dibujo de la isla
```

## Fases y registro

Estados: ✅ terminado y compilado · 🔄 en curso · ⏳ pendiente

### Fase 1: Base ✅
- ✅ Estructura del proyecto (Gradle, Kotlin, sin dependencias pesadas)
- ✅ GitHub Actions: compila el APK firmado y lo publica en Releases
- ✅ Firma fija para actualizar sin desinstalar
- ✅ Servicio de accesibilidad que dibuja la isla negra encima de todas las apps
- ✅ Pantalla principal en español: estado del servicio, botón de activación, ayuda para ajustes restringidos
- ✅ Interruptor «Mostrar la isla», guardado y aplicado al instante

### Fase 2: Modos y notificaciones ✅
- ✅ Modo **Siempre en pantalla** o **Solo cuando llegue una notificación** (aparece, se muestra y desaparece)
- ✅ Acceso a notificaciones (`NotificationListenerService`) con estado y botón en la pantalla principal
- ✅ La isla se expande con animación y muestra la foto del contacto o el icono de la app, el título y el mensaje
- ✅ Tocar la isla abre la notificación (y la quita si es de las que se borran al abrir)
- ✅ Solo notificaciones que avisan: ignora las silenciosas, las fijas, los resúmenes de grupo y las actualizaciones repetidas
- ✅ Interruptor «Mostrar notificaciones»
- ✅ Botón «Enviar notificación de prueba» (notificación real del sistema)
- ✅ Animación de expandir y contraer (rebote suave al abrir)

### Fase 3: Personalización ✅
- ✅ Pantalla **Personalizar** con vista previa fija arriba (tócala para verla expandida)
- ✅ Posición: izquierda, centro, derecha, y distancia desde arriba
- ✅ Ancho, altura y redondez de esquinas
- ✅ Color (negro, grafito, gris oscuro, gris, blanco); el texto se vuelve oscuro si el fondo es claro
- ✅ Opacidad (30–100 %)
- ✅ Tiempo que la notificación se queda en pantalla (2–10 s)
- ✅ La isla real se queda visible mientras personalizas (aunque el modo sea «solo con notificaciones») y cambia al instante
- ✅ Botones «Probar en la isla real» y «Restablecer valores»
- ✅ **Arreglo de la notificación doble:** la app detecta qué apps muestran ventana emergente (importancia alta) y lleva directo a su ajuste para quitarla. La notificación sigue sonando y saliendo en la isla

### Fase 4: Editor visual, gestos y animaciones ✅
- ✅ **Editor visual** a pantalla completa: arrastras la isla para moverla y los puntos blancos para cambiar ancho y altura. Guardar / Cancelar / Centrar
- ✅ Posición **Manual** (se guarda el centro; al expandirse la isla crece desde ahí)
- ✅ Gestos: deslizar hacia arriba cierra la isla expandida; mantener presionada la isla abre la app
- ✅ Ajustes de animación: velocidad (50–200 %) y rebote activable
- ✅ La isla real se quita mientras el editor está abierto (así no se ve doble)

### Fase 5: Música ✅
- ✅ Lee lo que suena en cualquier reproductor (sesiones multimedia): título, artista y portada
- ✅ Isla **compacta** cuando suena música: portada a la izquierda y onda animada a la derecha
- ✅ Tocar la isla compacta la expande con **anterior, pausa/play y siguiente**
- ✅ Deslizar a los lados cambia de canción; mantener presionada abre el reproductor
- ✅ Al cambiar de canción la isla se expande unos segundos
- ✅ En modo «solo con notificaciones» aparece al empezar o cambiar la canción y se va
- ✅ Tocar fuera de la isla expandida la cierra
- ✅ Portada reducida a 128 px (unos 64 KB); la onda solo se redibuja mientras suena
- ✅ Interruptor «Mostrar música»

### Fase 6: Batería, temporizador y cronómetro ⏳
- ⏳ Al conectar el cargador: rayo y porcentaje; aviso de batería baja
- ⏳ Temporizador y cronómetro con pausa y cancelar desde la isla; alarma exacta con vibración al terminar
- ⏳ Botón de la isla en los ajustes rápidos (mosaico)
- ⏳ Cada evento se activa o desactiva por separado

### Fase 7: Llamadas ⏳
- ⏳ Llamada entrante: foto, nombre y botones de contestar/colgar
- ⏳ Llamada en curso: duración

### Fase 8: Prioridades y pulido ⏳
- ⏳ Activar/desactivar cada función por separado
- ⏳ Si hay dos actividades a la vez (ej. música y temporizador), la segunda pasa a una burbuja junto a la isla
- ⏳ Reglas por app: qué apps muestran notificación y cuáles no
- ⏳ Ocultar en pantalla completa (juegos, videos)
- ⏳ Optimización final para gama baja

### Ideas guardadas para después (del proyecto Arusaky/Dynamic-Island-)
Solo se tomaron ideas de su README; el código es propio.
- Letras sincronizadas en la música (se descarta por ahora: necesita internet y más memoria)
- Eventos cortos: auriculares, Wi-Fi, modo avión, modo de sonido, No molestar
- Descargas con anillo de progreso, linterna, navegación
- Historial de notificaciones
- Si en tu teléfono se nota un tirón al animar: separar la isla en dos ventanas, una de dibujo que no cambia de tamaño y otra invisible que recibe los toques
