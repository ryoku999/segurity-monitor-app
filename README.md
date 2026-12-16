# Security Monitor

Central de monitoreo de seguridad. Piloto Android local para registrar y revisar SMS ficticios enviados desde teléfonos propios. La versión inicial es `0.1.0` y requiere Android 8.0 o posterior. No está certificada para seguridad bancaria ni reemplaza los mecanismos de seguridad existentes.

## Compilar en Windows

1. Abre el proyecto en Android Studio. Instala el SDK de Android 37 desde el SDK Manager si todavía no está disponible. El proyecto usa Gradle 9.6.0 y JDK 25. En una instalación compatible puedes utilizar el JDK incluido en Android Studio.
2. Sincroniza Gradle. El Wrapper descarga las herramientas y dependencias en la primera compilación. Una vez instalada, la app funciona sin conexión a Internet.
3. Desde PowerShell, con `JAVA_HOME` apuntando al JDK 25, ejecuta:

   ```powershell
   .\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
   ```

El APK queda en `app/build/outputs/apk/debug/app-debug.apk`. Con el receptor conectado por USB, selecciónalo en Android Studio y pulsa **Run ▶**. Desde la terminal también puedes ejecutar `.\gradlew.bat :app:installDebug`. Android Studio abre la app automáticamente al ejecutar **Run**. Con Gradle, ábrela desde el lanzador después de instalarla.

## Probar con dos teléfonos

1. En el receptor, abre **Configuración → Solicitar permiso** y permite recibir SMS. En algunos equipos Android restringe el permiso según el instalador o la política del dispositivo. Si el diálogo ya no aparece, comprueba el estado desde los ajustes de la aplicación.
2. En **Configuración → Remitentes autorizados**, registra el número del teléfono emisor, su código y el nombre ficticio de la sucursal. Verifica que el remitente esté habilitado. Usa el prefijo internacional si el número no es peruano.
3. Desde la aplicación normal de mensajería del emisor, envía este texto como **SMS tradicional** al receptor:

   ```text
   Sistema de Seguridad 12/16/26 10:03 OFICINA Robo Verificado
   ```

4. Comprueba que el historial muestre **Robo verificado** con prioridad **Crítica**, y que el último SMS en Inicio se actualice. Abre el detalle para ver el mensaje original y marcarlo como revisado.

Usa el [protocolo de pruebas físicas](docs/TESTING.md) para comprobar recepción en segundo plano, rechazo de mensajes y persistencia. El [catálogo de SMS ficticios](docs/SMS_FORMATS.md) cubre todos los tipos iniciales.

## Consultar SQLite

Ejecuta el build debug en un dispositivo con Android 8.0 o posterior. En Android Studio abre **View → Tool Windows → App Inspection → Database Inspector** y selecciona el proceso `com.example.securitymonitor`. Consulta los remitentes o eventos desde sus tablas. Mantén abierta la app si el proceso no aparece.

## Generar un APK release privado

En Android Studio, usa **Build → Generate Signed Bundle / APK → APK**, selecciona el módulo `app`, elige una clave privada y la variante `release`. Guarda el keystore y las contraseñas fuera del repositorio. Una actualización Android requiere la misma clave que firmó la instalación anterior. Planifica la instalación antes de pasar de debug a release si necesitas conservar datos. [Guía de firma de Android](https://developer.android.com/studio/publish/app-signing)

## Implementación y límites

- Kotlin, Compose Material 3, Navigation Compose, ViewModel, Flow, Room sobre SQLite y Preferences DataStore. KSP genera el código de Room. Las versiones están en `gradle/libs.versions.toml`.
- En `app/src/main/java/com/example/securitymonitor` están `domain/` para el parser y los modelos, `data/` para persistencia y preferencias, `core/` para las dependencias, `receiver/` para la entrada SMS y `presentation/` para pantallas y estado de interfaz. Véase la [arquitectura](docs/ARCHITECTURE.md).
- La app procesa únicamente SMS de números autorizados con prefijo **Sistema de Seguridad**. Puede guardar formatos admitidos para revisión, incluso si desconoce el tipo de evento. Los SMS quedan en el almacenamiento privado y se excluyen de las copias de Android.
- Android puede restringir `RECEIVE_SMS`. La recepción depende del equipo, del operador y del estado de la aplicación. Verifica las condiciones de pantalla apagada y reinicio en el dispositivo piloto. [Referencia de permisos de Android](https://developer.android.com/reference/android/Manifest.permission#RECEIVE_SMS)
- Los resultados de la herramienta de demostración de debug se identifican como simulados. El piloto no comprueba la identidad de un sistema físico ni confirma incidentes.

En una integración futura con NestJS y PostgreSQL, modela la procedencia y los tres tiempos por separado, define un identificador de idempotencia estable y agrega un mecanismo de sincronización explícito con reintentos. Antes de transmitir SMS originales, define qué campos necesita el backend, qué usuarios pueden acceder a ellos y por cuánto tiempo se conservan.
