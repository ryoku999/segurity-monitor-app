# Formatos SMS del piloto

Envía como SMS tradicional desde un remitente habilitado. El encabezado esperado es `Sistema de Seguridad MM/DD/YY HH:mm`, seguido de área, tipo de evento y descripción opcional. Se toleran diferencias de mayúsculas, tildes, espacios y saltos de línea. Los años de dos cifras se interpretan entre 2000 y 2099. La zona inicial es `America/Lima`. La interfaz muestra `dd/MM/yyyy` y horas de 24 horas. Una fecha u hora inválida permanece sin un instante de origen confirmado.

| Texto después de `Sistema de Seguridad` | Resultado |
| --- | --- |
| `12/16/26 10:00 OFICINA Armado Por OPERADOR PRUEBA` | Armado, informativo |
| `12/16/26 10:01 BOVEDA Desarmado Por ENCARGADO PRUEBA` | Desarmado, informativo |
| `12/16/26 10:02 OFICINA Alarma de Robo SENSOR DEMO` | Alarma de robo, crítico |
| `12/16/26 10:03 OFICINA Robo Verificado` | Robo verificado, crítico |
| `12/16/26 10:04 OFICINA Alarma de Pánico PRUEBA` | Pánico, crítico |
| `12/16/26 10:05 SUCURSAL DEMO Prueba periodica con problema` | Prueba periódica con problema, alto |
| `12/16/26 10:06 Area Sistem Problema comunicador alternativo Comuni Alter.` | Fallo de comunicación, alto |
| `12/16/26 10:07 Area Sistem Rein probl comunic altern Comuni Alter.` | Restablecimiento de comunicación, informativo |
| `12/16/26 10:08 OFICINA Rest. Alarma de Robo SENSOR DEMO` | Restablecimiento de robo, medio |
| `12/16/26 10:09 OFICINA Desarmado Después de Alarma ENCARGADO` | Desarmado después de alarma, alto |
| `12/16/26 10:10 OFICINA Alarma de Intrusión SENSOR PRUEBA` | Intrusión, crítico |
| `12/16/26 10:11 OFICINA Evento desconocido de prueba` | Desconocido, pendiente de revisión |

El estado **Procesado** indica que el parser reconoció la estructura y pudo interpretar la fecha y la hora. **Parcial** indica que faltó interpretar parte del mensaje. **No reconocido** indica que el tipo quedó sin identificar. La prioridad es una clasificación para el piloto. Revisar un mensaje o recibir un restablecimiento no confirma ni cierra un incidente real.
