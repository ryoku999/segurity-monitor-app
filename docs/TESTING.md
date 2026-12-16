# Verificación del piloto

## Pruebas automatizadas

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

Los resultados unitarios aparecen en `app/build/reports/tests/testDebugUnitTest/index.html` y el reporte de lint en `app/build/reports/lint-results-debug.html`. Para ejecutar la instrumentación, conecta un dispositivo autorizado por ADB y déjalo desbloqueado con la pantalla encendida. Ejecuta `.\gradlew.bat :app:connectedDebugAndroidTest`.

## Pruebas físicas con SIM

Usa dos teléfonos propios y datos ficticios. Confirma en la aplicación de mensajería del emisor que cada envío utiliza SMS tradicional. Si la conversación está configurada para RCS, cambia a SMS antes de empezar. Algunos casos requieren otro número propio temporalmente deshabilitado o ausente de la lista.

| Paso | Resultado esperado |
| --- | --- |
| 1. Instala el APK con Run o `:app:installDebug` y ábrelo. | Aparecen Inicio, Eventos y Configuración con datos iniciales vacíos en una instalación nueva. |
| 2. Solicita **Recibir SMS** en Configuración. | El indicador refleja lo que concede Android. Si queda denegado o bloqueado, consulta los ajustes de la app y la política del instalador. |
| 3. Registra y habilita el número de la SIM emisora. | El número se muestra normalizado y el total habilitado en Inicio aumenta. |
| 4. Envía un ejemplo admitido como SMS tradicional. | El mensaje llega a la app de mensajería habitual y aparece en Security Monitor con la sucursal y la prioridad esperadas. |
| 5. Observa Inicio mientras llega otro SMS. | Se actualizan el total del día, el último SMS y el listado reciente. |
| 6. Busca el evento en Database Inspector. | El SMS original, la clasificación, el código y los tiempos se conservan en SQLite. |
| 7. Envía otro SMS con la app minimizada. | El registro aparece al regresar a la app si Android entregó el broadcast. |
| 8. Repite con la pantalla apagada. | Tras desbloquear, comprueba si Android entregó el mensaje y si figura en el historial. |
| 9. Envía varios SMS seguidos y un SMS largo que viaje en partes. | Cada mensaje independiente aparece una vez. El multipartes conserva el texto completo. |
| 10. Apaga Wi-Fi y datos móviles, dejando la SIM registrada en la red. | El SMS tradicional puede llegar y el historial local sigue disponible. |
| 11. Envía un SMS de seguridad desde un número no autorizado o deshabilitado. | Aparece solo en mensajería, sin registro en Security Monitor. |
| 12. Envía `Hola, mensaje personal` y un código ficticio de verificación desde el número autorizado. | Ninguno aparece en Security Monitor. |
| 13. Envía un evento desconocido con el prefijo de seguridad. | Aparece con estado pendiente de revisión, incluido el original. Marcarlo como revisado actualiza el historial. |
| 14. Cierra y abre la app. | Los remitentes, las preferencias y los eventos permanecen. |
| 15. Reinicia y desbloquea el teléfono, luego envía un SMS. | Comprueba que se conserva el historial y si se recibe el nuevo SMS en ese equipo. |
| 16. Detén la app desde Ajustes y envía un SMS antes de volver a abrirla. | Registra lo observado. Android puede impedir la entrega durante la detención forzada. Abre la app y vuelve a intentar con otro SMS. |
| 17. Revoca `RECEIVE_SMS` y envía otro SMS. | La app indica el cambio al volver a primer plano y no incorpora el mensaje recibido sin permiso. |

Desde Configuración también puedes ejecutar la demostración local del APK debug. Selecciona un remitente habilitado, escribe un ejemplo, revisa la vista previa y guarda. Comprueba que se identifique como **Simulado** y que por sí solo no figure como recepción real.
