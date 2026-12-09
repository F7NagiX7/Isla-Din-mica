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
3. En Android 13 o superior, si aparece bloqueada: abre **Información de la app**, toca **⋮** y elige **Permitir ajustes restringidos**. Después vuelve al paso 2.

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
├── MainActivity.kt               Pantalla principal (estado, permisos, interruptor)
├── IslaAccessibilityService.kt   Servicio que mantiene la isla en pantalla
├── Ajustes.kt                    Claves y valores por defecto de la configuración
└── isla/
    ├── IslaController.kt         Ventana flotante: crear, colocar, actualizar, quitar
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

### Fase 2: Personalización ⏳
- ⏳ Posición: centro, izquierda, derecha
- ⏳ Ancho, altura, margen superior y radio de esquinas (deslizadores)
- ⏳ Color de fondo (escala de grises) y transparencia
- ⏳ Vista previa en tiempo real dentro de la app y en la isla real
- ⏳ Restablecer valores por defecto

### Fase 3: Editor visual y animaciones ⏳
- ⏳ Editor a pantalla completa: arrastrar la isla (posición manual) y redimensionarla con los dedos
- ⏳ Animaciones suaves de expansión y contracción (tocar = expandir)
- ⏳ Ajustes de animación: velocidad y activar/desactivar

### Fase 4: Batería, temporizador y cronómetro ⏳
- ⏳ Al conectar el cargador: porcentaje y rayo
- ⏳ Aviso de batería baja
- ⏳ Temporizador y cronómetro creados desde la app, visibles en la isla con controles

### Fase 5: Notificaciones ⏳
- ⏳ Permiso de acceso a notificaciones
- ⏳ La isla muestra el icono de la app, el título y el texto de cada notificación
- ⏳ Tocar para abrir la notificación
- ⏳ Lista de apps permitidas

### Fase 6: Música ⏳
- ⏳ Portada, canción y artista de cualquier reproductor (MediaSession)
- ⏳ Controles: anterior, pausa/reproducir, siguiente

### Fase 7: Llamadas ⏳
- ⏳ Llamada entrante: nombre y botones de contestar/colgar
- ⏳ Llamada en curso: duración

### Fase 8: Prioridades y pulido ⏳
- ⏳ Activar/desactivar cada función por separado
- ⏳ Prioridad entre funciones (llamada > temporizador > música > ...)
- ⏳ Ocultar en pantalla completa (juegos, videos)
- ⏳ Optimización final para gama baja
