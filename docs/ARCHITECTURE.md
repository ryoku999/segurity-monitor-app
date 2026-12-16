# Arquitectura

`SecurityMonitorApplication` construye el contenedor de dependencias. `MainActivity` muestra la interfaz Compose. La navegación conecta Inicio, Eventos, Configuración, Remitentes y Detalle. El ViewModel publica estado mediante flujos que la interfaz observa según su ciclo de vida.

| Área | Responsabilidad |
| --- | --- |
| `domain` | Modelos y clasificación determinista de mensajes sin depender de Android. |
| `receiver` | Recibir el broadcast SMS de Android y reconstruir el contenido a partir de las partes que entrega la plataforma. |
| `core` | Construir y compartir las dependencias de la aplicación. |
| `data` | Normalizar números, validar el remitente, aplicar la deduplicación y persistir en Room. Preferences DataStore conserva el tema, la zona horaria y el estado de solicitud del permiso. |
| `presentation` | Estado de pantalla, navegación y acciones del operador. |

El receptor exige `BROADCAST_SMS` al emisor del broadcast. La app pide al usuario `RECEIVE_SMS`. La consulta del remitente habilitado y la validación del prefijo determinan qué SMS se admiten. La edición posterior de la sucursal o del remitente no cambia los datos históricos de sus eventos. La deduplicación se limita a reentregas recientes de las mismas partes de un SMS. El texto por sí solo no identifica un evento.

Room conserva la fecha y hora declaradas, el instante de origen interpretado, el timestamp que entrega Android si existe y el instante de captura. Los instantes se almacenan como milisegundos UTC. La clasificación, la prioridad y el estado de revisión son campos independientes. Las simulaciones quedan identificadas en el almacenamiento y en pantalla.

Los esquemas exportados por Room se conservan en `app/schemas`. Cuando cambie el modelo, incrementa la versión de la base, añade y prueba la migración, y revisa el esquema exportado. Los eventos, remitentes y preferencias usan almacenamiento privado y están excluidos de las copias de seguridad configurables.
