# Modelo de datos (v2) – Reserva de canchas con pago de cuotas

> Se visualiza en GitHub, en VS Code (extensión "Markdown Preview Mermaid Support") o pegando el código en https://mermaid.live

## Diagrama entidad-relación

```mermaid
erDiagram
    TIPO_USUARIO ||--o{ USUARIO : clasifica
    USUARIO ||--o{ MATRICULA : tiene
    SEMESTRE ||--o{ MATRICULA : agrupa
    TIPO_CANCHA ||--o{ CANCHA : define
    CANCHA ||--o{ RESERVA : "es reservada en"
    USUARIO ||--o{ RESERVA : organiza
    RESERVA ||--|{ CUOTA : "se divide en"
    USUARIO ||--o{ CUOTA : participa
    CUOTA ||--o| PAGO : "se paga con"
    MEDIO_PAGO ||--o{ PAGO : "se usa en"
    USUARIO ||--o{ PAGO : realiza
    USUARIO ||--o{ NOTIFICACION : recibe
    RESERVA ||--o{ NOTIFICACION : genera
    USUARIO ||--o{ CONTACTO : agrega
    USUARIO ||--o{ CONTACTO : "es contacto de"
    RESERVA ||--o{ RESENA : recibe
    USUARIO ||--o{ RESENA : escribe

    TIPO_USUARIO {
        smallint id_tipo_usuario PK
        varchar nombre UK
        varchar descripcion
    }
    USUARIO {
        bigint id_usuario PK
        smallint id_tipo_usuario FK
        varchar codigo_institucional UK
        varchar nombres
        varchar apellidos
        varchar email UK
        varchar password_hash
        varchar telefono
        boolean activo
        boolean es_demo
        timestamp fecha_registro
    }
    SEMESTRE {
        smallint id_semestre PK
        varchar codigo UK
        date fecha_inicio
        date fecha_fin
    }
    MATRICULA {
        bigint id_matricula PK
        bigint id_usuario FK
        smallint id_semestre FK
        date fecha_matricula
        varchar estado
    }
    TIPO_CANCHA {
        smallint id_tipo_cancha PK
        varchar nombre UK
        varchar descripcion
        numeric tarifa_hora
        smallint min_participantes
        smallint max_participantes
    }
    CANCHA {
        integer id_cancha PK
        smallint id_tipo_cancha FK
        varchar nombre UK
        varchar ubicacion
        varchar estado
    }
    RESERVA {
        bigint id_reserva PK
        bigint id_usuario FK "organizador"
        integer id_cancha FK
        date fecha
        time hora_inicio
        time hora_fin
        numeric tarifa_hora_aplicada
        numeric monto_total
        varchar estado
        timestamp enviada_en
        timestamp vence_en
        boolean aviso_enviado
        varchar motivo_cancelacion
        timestamp fecha_creacion
    }
    CUOTA {
        bigint id_cuota PK
        bigint id_reserva FK
        bigint id_usuario FK
        boolean es_organizador
        numeric monto
        varchar estado
        timestamp fecha_creacion
    }
    MEDIO_PAGO {
        smallint id_medio_pago PK
        varchar nombre UK
        varchar descripcion
        boolean activo
    }
    PAGO {
        bigint id_pago PK
        bigint id_cuota FK "UK"
        bigint id_usuario_pagador FK
        smallint id_medio_pago FK
        varchar numero_operacion
        numeric monto
        timestamp fecha_pago
    }
    NOTIFICACION {
        bigint id_notificacion PK
        bigint id_usuario FK
        bigint id_reserva FK
        varchar tipo
        varchar mensaje
        boolean leida
        timestamp fecha
    }
    CONTACTO {
        bigint id_usuario PK, FK
        bigint id_contacto PK, FK
        date ultima_vez
    }
    RESENA {
        bigint id_resena PK
        bigint id_reserva FK
        bigint id_usuario FK
        smallint puntuacion
        varchar comentario
        timestamp fecha
    }
```
    
## Ciclo de vida de la reserva

`PENDIENTE_PAGO` se muestra en la web como **"Por cancelar"** (en Perú, *cancelar* = pagar): significa pago pendiente, **no** reserva anulada.

```mermaid
stateDiagram-v2
    [*] --> BORRADOR : organizador elige cancha y horario (≥ 24 h de anticipación)
    BORRADOR --> PENDIENTE_PAGO : envía cuotas (20 h para pagar)
    BORRADOR --> EXPIRADA : 30 min sin enviar
    PENDIENTE_PAGO --> CONFIRMADA : pagan todas las cuotas
    PENDIENTE_PAGO --> CANCELADA : vence el plazo o cancela el organizador
    CONFIRMADA --> FINALIZADA : termina la hora reservada
    CONFIRMADA --> CANCELADA : cancela el organizador
    FINALIZADA --> [*] : reseñas de 1 a 5 estrellas
```

## Funciones de la base de datos que usa la aplicación

| Función | Para qué |
|---|---|
| `fn_enviar_cuotas(id_reserva)` | Valida mín/máx, calcula cuotas, abre el plazo y notifica |
| `fn_pagar_restante(id_reserva, id_organizador, id_medio_pago, nro_operacion)` | El organizador paga lo que falta |
| `fn_cancelar_reserva(id_reserva, 'CANCELADA', motivo)` | Cancela; pagos hechos quedan en `REEMBOLSO_PENDIENTE` |
| `fn_actualizar_estados_reservas()` | Expira, avisa (4 h antes del límite) y finaliza; se ejecuta cada minuto |

Las vistas `vw_cuota_detalle`, `vw_resumen_pagos`, `vw_reserva_detalle` y `vw_cancha_calificacion` alimentan los reportes.
