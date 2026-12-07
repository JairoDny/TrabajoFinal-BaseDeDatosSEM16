-- =====================================================================
-- Sistema de reserva de canchas deportivas CON PAGO DE CUOTAS (v2)
-- Motor: PostgreSQL 14+        Aplicación: Java 21 + Spring Boot (JDBC)
-- =====================================================================
-- Reglas de negocio que controla la base de datos:
--   1. Cada tipo de cancha tiene tarifa por hora y límites de participantes
--      (tabla tipo_cancha). Monto total = tarifa x horas (lo calcula un trigger).
--   2. Un ALUMNO solo puede ORGANIZAR una reserva si tiene matrícula ACTIVA
--      en el semestre vigente. Profesores y administradores no la necesitan.
--   3. Dos reservas vigentes (BORRADOR, PENDIENTE_PAGO, CONFIRMADA) de la
--      misma cancha no pueden cruzarse.
--   4. La reserva se crea con al menos 24 horas de anticipación.
--   5. El organizador es participante. La cuota se reparte en múltiplos de
--      S/ 0.10; el organizador absorbe la diferencia (siempre mínima).
--   6. Tras enviar las cuotas hay 20 horas para pagar (o hasta 1 hora antes
--      del inicio, lo que ocurra primero). Si no se completa, se cancela.
--   7. Cuando la última cuota se paga, la reserva pasa a CONFIRMADA.
--   8. Terminada la hora de la reserva, pasa a FINALIZADA y los participantes
--      que pagaron pueden dejar una reseña (1 a 5 estrellas).
--
-- Ciclo de vida de la reserva:
--   BORRADOR (30 min para armar la lista) -> PENDIENTE_PAGO ("por cancelar",
--   20 h para pagar) -> CONFIRMADA ("reservada") -> FINALIZADA
--   Salidas: CANCELADA (manual o por falta de pago) y EXPIRADA (borrador
--   abandonado). Un pago de una reserva cancelada queda REEMBOLSO_PENDIENTE.
--
-- Funciones que debe llamar la aplicación Java:
--   fn_enviar_cuotas(id_reserva)                      -> BORRADOR a PENDIENTE_PAGO
--   fn_pagar_restante(id_reserva, id_organizador,
--                     id_medio_pago, nro_operacion)   -> el organizador paga lo que falta
--   fn_cancelar_reserva(id_reserva, 'CANCELADA', motivo)
--   fn_actualizar_estados_reservas()                  -> expira, avisa y finaliza
--                                                       (ejecutarla cada minuto)
--
-- Errores hacia Java: RAISE EXCEPTION llega como SQLException con SQLState
-- 'P0001' y el mensaje en español. Cruce de horarios = SQLState '23P01'.
--
-- Zona horaria: todo se calcula en hora de Lima con fn_ahora_lima(), sin
-- depender de la configuración del equipo donde corra PostgreSQL.
-- Usuarios de prueba: todos con contraseña  Demo2026!
-- =====================================================================

CREATE EXTENSION IF NOT EXISTS btree_gist;   -- evita reservas cruzadas
CREATE EXTENSION IF NOT EXISTS pgcrypto;     -- hash BCrypt de usuarios de prueba

DROP VIEW  IF EXISTS vw_cancha_calificacion, vw_resumen_pagos, vw_cuota_detalle, vw_reserva_detalle;
DROP TABLE IF EXISTS resena, notificacion, contacto, pago, medio_pago, cuota, tarifa,
                     reserva, matricula, semestre, cancha, tipo_cancha, usuario, tipo_usuario CASCADE;
DROP FUNCTION IF EXISTS fn_ahora_lima, fn_notificar, fn_validar_matricula_reserva,
                        fn_preparar_reserva, fn_agregar_organizador, fn_validar_cuota,
                        fn_validar_baja_cuota, fn_validar_pago, fn_confirmar_pago,
                        fn_validar_resena, fn_cancelar_reserva, fn_enviar_cuotas,
                        fn_pagar_restante, fn_actualizar_estados_reservas CASCADE;

-- Hora actual de Lima (timestamp sin zona)
CREATE FUNCTION fn_ahora_lima() RETURNS timestamp
LANGUAGE sql STABLE AS $$ SELECT now() AT TIME ZONE 'America/Lima' $$;

-- ---------------------------------------------------------------------
-- 1. TIPO_USUARIO: alumno, profesor, administrador (dueño de las canchas)
-- ---------------------------------------------------------------------
CREATE TABLE tipo_usuario (
    id_tipo_usuario SMALLINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre          VARCHAR(30)  NOT NULL UNIQUE,
    descripcion     VARCHAR(150)
);

-- ---------------------------------------------------------------------
-- 2. USUARIO: personas que ingresan a la plataforma web
--    es_demo = TRUE marca los usuarios de prueba del "acceso rápido"
-- ---------------------------------------------------------------------
CREATE TABLE usuario (
    id_usuario           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_tipo_usuario      SMALLINT     NOT NULL REFERENCES tipo_usuario (id_tipo_usuario),
    codigo_institucional VARCHAR(20)  NOT NULL UNIQUE,
    nombres              VARCHAR(80)  NOT NULL,
    apellidos            VARCHAR(80)  NOT NULL,
    email                VARCHAR(120) NOT NULL UNIQUE,
    password_hash        VARCHAR(255) NOT NULL,          -- hash BCrypt, nunca texto plano
    telefono             VARCHAR(15),
    activo               BOOLEAN      NOT NULL DEFAULT TRUE,
    es_demo              BOOLEAN      NOT NULL DEFAULT FALSE,
    fecha_registro       TIMESTAMP    NOT NULL DEFAULT fn_ahora_lima(),
    CONSTRAINT ck_usuario_email CHECK (email LIKE '%_@_%._%')
);

-- ---------------------------------------------------------------------
-- 3. SEMESTRE: periodos académicos (no pueden solaparse entre sí)
-- ---------------------------------------------------------------------
CREATE TABLE semestre (
    id_semestre  SMALLINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    codigo       VARCHAR(20) NOT NULL UNIQUE,            -- ejemplo: 2026-2
    fecha_inicio DATE        NOT NULL,
    fecha_fin    DATE        NOT NULL,
    CONSTRAINT ck_semestre_fechas CHECK (fecha_fin > fecha_inicio),
    CONSTRAINT ex_semestre_sin_cruce EXCLUDE USING gist (
        daterange(fecha_inicio, fecha_fin, '[]') WITH &&
    )
);

-- ---------------------------------------------------------------------
-- 4. MATRICULA: alumnos matriculados en cada semestre
-- ---------------------------------------------------------------------
CREATE TABLE matricula (
    id_matricula    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_usuario      BIGINT      NOT NULL REFERENCES usuario (id_usuario),
    id_semestre     SMALLINT    NOT NULL REFERENCES semestre (id_semestre),
    fecha_matricula DATE        NOT NULL DEFAULT (fn_ahora_lima()::date),
    estado          VARCHAR(10) NOT NULL DEFAULT 'ACTIVA',
    CONSTRAINT uq_matricula        UNIQUE (id_usuario, id_semestre),
    CONSTRAINT ck_matricula_estado CHECK (estado IN ('ACTIVA', 'RETIRADA'))
);

-- ---------------------------------------------------------------------
-- 5. TIPO_CANCHA: deporte + tarifa por hora + límites de participantes
--    (los valores viven aquí, no en el código Java)
-- ---------------------------------------------------------------------
CREATE TABLE tipo_cancha (
    id_tipo_cancha    SMALLINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre            VARCHAR(30)   NOT NULL UNIQUE,
    descripcion       VARCHAR(150),
    tarifa_hora       NUMERIC(8,2)  NOT NULL,
    min_participantes SMALLINT      NOT NULL,
    max_participantes SMALLINT      NOT NULL,
    CONSTRAINT ck_tipo_cancha_tarifa CHECK (tarifa_hora > 0),
    CONSTRAINT ck_tipo_cancha_limites CHECK (min_participantes >= 2 AND max_participantes >= min_participantes)
);

-- ---------------------------------------------------------------------
-- 6. CANCHA: cada espacio físico que se puede reservar
-- ---------------------------------------------------------------------
CREATE TABLE cancha (
    id_cancha      INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_tipo_cancha SMALLINT     NOT NULL REFERENCES tipo_cancha (id_tipo_cancha),
    nombre         VARCHAR(50)  NOT NULL UNIQUE,
    ubicacion      VARCHAR(100),
    estado         VARCHAR(15)  NOT NULL DEFAULT 'DISPONIBLE',
    CONSTRAINT ck_cancha_estado CHECK (estado IN ('DISPONIBLE', 'MANTENIMIENTO', 'INACTIVA'))
);

-- ---------------------------------------------------------------------
-- 7. RESERVA: uso de una cancha por un organizador en un horario
--    tarifa_hora_aplicada y monto_total los calcula el trigger al insertar
-- ---------------------------------------------------------------------
CREATE TABLE reserva (
    id_reserva           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_usuario           BIGINT        NOT NULL REFERENCES usuario (id_usuario),   -- organizador
    id_cancha            INTEGER       NOT NULL REFERENCES cancha (id_cancha),
    fecha                DATE          NOT NULL,
    hora_inicio          TIME          NOT NULL,
    hora_fin             TIME          NOT NULL,
    tarifa_hora_aplicada NUMERIC(8,2)  NOT NULL,
    monto_total          NUMERIC(10,2) NOT NULL,
    estado               VARCHAR(15)   NOT NULL DEFAULT 'BORRADOR',
    enviada_en           TIMESTAMP,              -- momento en que se enviaron las cuotas
    vence_en             TIMESTAMP,              -- límite del borrador o del plazo de pago
    aviso_enviado        BOOLEAN       NOT NULL DEFAULT FALSE,
    motivo_cancelacion   VARCHAR(200),
    observacion          VARCHAR(200),
    fecha_creacion       TIMESTAMP     NOT NULL DEFAULT fn_ahora_lima(),
    CONSTRAINT ck_reserva_horas    CHECK (hora_fin > hora_inicio),
    CONSTRAINT ck_reserva_enteras  CHECK (EXTRACT(MINUTE FROM hora_inicio) = 0 AND EXTRACT(SECOND FROM hora_inicio) = 0
                                      AND EXTRACT(MINUTE FROM hora_fin)    = 0 AND EXTRACT(SECOND FROM hora_fin)    = 0),
    CONSTRAINT ck_reserva_atencion CHECK (hora_inicio >= TIME '07:00' AND hora_fin <= TIME '23:00'),
    CONSTRAINT ck_reserva_monto    CHECK (monto_total > 0),
    CONSTRAINT ck_reserva_estado   CHECK (estado IN ('BORRADOR', 'PENDIENTE_PAGO', 'CONFIRMADA',
                                                     'CANCELADA', 'EXPIRADA', 'FINALIZADA')),
    -- Impide que dos reservas vigentes de la misma cancha se crucen en el tiempo.
    -- El rango es [inicio, fin): una reserva puede empezar justo cuando termina otra.
    CONSTRAINT ex_reserva_sin_cruce EXCLUDE USING gist (
        id_cancha WITH =,
        tsrange(fecha + hora_inicio, fecha + hora_fin) WITH &&
    ) WHERE (estado IN ('BORRADOR', 'PENDIENTE_PAGO', 'CONFIRMADA'))
);

CREATE INDEX ix_reserva_usuario      ON reserva (id_usuario);
CREATE INDEX ix_reserva_cancha_fecha ON reserva (id_cancha, fecha);
CREATE INDEX ix_reserva_estado       ON reserva (estado);

-- ---------------------------------------------------------------------
-- 8. CUOTA: una fila por participante (el organizador incluido).
--    En BORRADOR el monto es NULL; fn_enviar_cuotas calcula los montos.
-- ---------------------------------------------------------------------
CREATE TABLE cuota (
    id_cuota       BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_reserva     BIGINT        NOT NULL REFERENCES reserva (id_reserva),
    id_usuario     BIGINT        NOT NULL REFERENCES usuario (id_usuario),
    es_organizador BOOLEAN       NOT NULL DEFAULT FALSE,
    monto          NUMERIC(10,2),
    estado         VARCHAR(20)   NOT NULL DEFAULT 'PENDIENTE',
    fecha_creacion TIMESTAMP     NOT NULL DEFAULT fn_ahora_lima(),
    CONSTRAINT uq_cuota_participante UNIQUE (id_reserva, id_usuario),
    CONSTRAINT ck_cuota_monto  CHECK (monto IS NULL OR monto > 0),
    CONSTRAINT ck_cuota_estado CHECK (estado IN ('PENDIENTE', 'PAGADA', 'ANULADA', 'REEMBOLSO_PENDIENTE'))
);
CREATE UNIQUE INDEX ux_cuota_un_organizador ON cuota (id_reserva) WHERE es_organizador;
CREATE INDEX ix_cuota_usuario ON cuota (id_usuario, estado);

-- ---------------------------------------------------------------------
-- 9. MEDIO_PAGO: yape, plin, transferencia (pago simulado)
-- ---------------------------------------------------------------------
CREATE TABLE medio_pago (
    id_medio_pago SMALLINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre        VARCHAR(30)  NOT NULL UNIQUE,
    descripcion   VARCHAR(150),
    activo        BOOLEAN      NOT NULL DEFAULT TRUE
);

-- ---------------------------------------------------------------------
-- 10. PAGO: pago simulado de una cuota. id_usuario_pagador es quien
--     realizó el pago (el dueño de la cuota o el organizador por él).
-- ---------------------------------------------------------------------
CREATE TABLE pago (
    id_pago            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_cuota           BIGINT        NOT NULL UNIQUE REFERENCES cuota (id_cuota),
    id_usuario_pagador BIGINT        NOT NULL REFERENCES usuario (id_usuario),
    id_medio_pago      SMALLINT      NOT NULL REFERENCES medio_pago (id_medio_pago),
    numero_operacion   VARCHAR(20)   NOT NULL,
    monto              NUMERIC(10,2) NOT NULL,          -- lo copia el trigger desde la cuota
    fecha_pago         TIMESTAMP     NOT NULL DEFAULT fn_ahora_lima(),
    CONSTRAINT ck_pago_monto     CHECK (monto > 0),
    CONSTRAINT ck_pago_operacion CHECK (numero_operacion ~ '^[A-Za-z0-9-]{6,20}$')
);

-- ---------------------------------------------------------------------
-- 11. NOTIFICACION: avisos dentro de la web
-- ---------------------------------------------------------------------
CREATE TABLE notificacion (
    id_notificacion BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_usuario      BIGINT       NOT NULL REFERENCES usuario (id_usuario),
    id_reserva      BIGINT       REFERENCES reserva (id_reserva),
    tipo            VARCHAR(25)  NOT NULL,
    mensaje         VARCHAR(300) NOT NULL,
    leida           BOOLEAN      NOT NULL DEFAULT FALSE,
    fecha           TIMESTAMP    NOT NULL DEFAULT fn_ahora_lima(),
    CONSTRAINT ck_notificacion_tipo CHECK (tipo IN ('INVITACION_PAGO', 'PAGO_RECIBIDO', 'RECORDATORIO',
                                                    'RESERVA_CONFIRMADA', 'RESERVA_CANCELADA', 'CALIFICAR'))
);
CREATE INDEX ix_notificacion_usuario ON notificacion (id_usuario, leida, fecha DESC);

-- ---------------------------------------------------------------------
-- 12. CONTACTO: personas con las que ya se jugó (se llena sola al
--     confirmarse una reserva). Sirve para "amigos / contactos recientes".
-- ---------------------------------------------------------------------
CREATE TABLE contacto (
    id_usuario  BIGINT NOT NULL REFERENCES usuario (id_usuario),
    id_contacto BIGINT NOT NULL REFERENCES usuario (id_usuario),
    ultima_vez  DATE   NOT NULL,
    PRIMARY KEY (id_usuario, id_contacto),
    CONSTRAINT ck_contacto_distinto CHECK (id_usuario <> id_contacto)
);

-- ---------------------------------------------------------------------
-- 13. RESENA: puntuación (1 a 5) y comentario tras jugar
-- ---------------------------------------------------------------------
CREATE TABLE resena (
    id_resena  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_reserva BIGINT       NOT NULL REFERENCES reserva (id_reserva),
    id_usuario BIGINT       NOT NULL REFERENCES usuario (id_usuario),
    puntuacion SMALLINT     NOT NULL,
    comentario VARCHAR(300),
    fecha      TIMESTAMP    NOT NULL DEFAULT fn_ahora_lima(),
    CONSTRAINT uq_resena UNIQUE (id_reserva, id_usuario),
    CONSTRAINT ck_resena_puntuacion CHECK (puntuacion BETWEEN 1 AND 5)
);

-- =====================================================================
-- FUNCIONES Y TRIGGERS
-- =====================================================================

-- Crea una notificación
CREATE FUNCTION fn_notificar(p_id_usuario BIGINT, p_id_reserva BIGINT, p_tipo VARCHAR, p_mensaje VARCHAR)
RETURNS void LANGUAGE plpgsql AS $$
BEGIN
    INSERT INTO notificacion (id_usuario, id_reserva, tipo, mensaje)
    VALUES (p_id_usuario, p_id_reserva, p_tipo, p_mensaje);
END;
$$;

-- ---------------------------------------------------------------------
-- Regla: un ALUMNO solo organiza con matrícula ACTIVA en el semestre vigente
-- ---------------------------------------------------------------------
CREATE FUNCTION fn_validar_matricula_reserva() RETURNS trigger
LANGUAGE plpgsql AS $$
DECLARE
    v_tipo VARCHAR(30);
BEGIN
    SELECT tu.nombre INTO v_tipo
    FROM usuario u
    JOIN tipo_usuario tu ON tu.id_tipo_usuario = u.id_tipo_usuario
    WHERE u.id_usuario = NEW.id_usuario;

    IF v_tipo = 'ALUMNO' AND NOT EXISTS (
        SELECT 1
        FROM matricula m
        JOIN semestre s ON s.id_semestre = m.id_semestre
        WHERE m.id_usuario = NEW.id_usuario
          AND m.estado = 'ACTIVA'
          AND fn_ahora_lima()::date BETWEEN s.fecha_inicio AND s.fecha_fin
    ) THEN
        RAISE EXCEPTION 'El alumno no tiene matrícula activa en el semestre vigente';
    END IF;

    RETURN NEW;
END;
$$;

-- ---------------------------------------------------------------------
-- Antes de insertar una reserva: libera horarios vencidos, valida la
-- cancha y la anticipación, y calcula tarifa y monto total.
-- ---------------------------------------------------------------------
CREATE FUNCTION fn_preparar_reserva() RETURNS trigger
LANGUAGE plpgsql AS $$
DECLARE
    v_ahora        TIMESTAMP := fn_ahora_lima();
    v_tarifa       NUMERIC(8,2);
    v_estado_cancha VARCHAR(15);
    v_horas        NUMERIC;
BEGIN
    IF NEW.estado <> 'BORRADOR' THEN
        RAISE EXCEPTION 'Toda reserva nueva debe crearse en estado BORRADOR';
    END IF;

    PERFORM fn_actualizar_estados_reservas();   -- libera horarios cuyo plazo ya venció

    SELECT tc.tarifa_hora, c.estado INTO v_tarifa, v_estado_cancha
    FROM cancha c
    JOIN tipo_cancha tc ON tc.id_tipo_cancha = c.id_tipo_cancha
    WHERE c.id_cancha = NEW.id_cancha;

    IF v_estado_cancha IS DISTINCT FROM 'DISPONIBLE' THEN
        RAISE EXCEPTION 'La cancha no está disponible para reservas (estado: %)', COALESCE(v_estado_cancha, 'inexistente');
    END IF;

    IF (NEW.fecha + NEW.hora_inicio) < v_ahora + INTERVAL '24 hours' THEN
        RAISE EXCEPTION 'La reserva debe hacerse con al menos 24 horas de anticipación';
    END IF;

    v_horas := EXTRACT(EPOCH FROM (NEW.hora_fin - NEW.hora_inicio)) / 3600;
    NEW.tarifa_hora_aplicada := v_tarifa;
    NEW.monto_total          := ROUND(v_tarifa * v_horas, 2);
    NEW.vence_en             := v_ahora + INTERVAL '30 minutes';   -- tiempo para armar la lista
    RETURN NEW;
END;
$$;

-- El organizador cuenta como participante
CREATE FUNCTION fn_agregar_organizador() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    INSERT INTO cuota (id_reserva, id_usuario, es_organizador)
    VALUES (NEW.id_reserva, NEW.id_usuario, TRUE);
    RETURN NEW;
END;
$$;

-- Participantes: solo en BORRADOR, usuario activo y sin superar el máximo
CREATE FUNCTION fn_validar_cuota() RETURNS trigger
LANGUAGE plpgsql AS $$
DECLARE
    v_res    reserva%ROWTYPE;
    v_max    SMALLINT;
    v_n      INTEGER;
    v_activo BOOLEAN;
BEGIN
    SELECT * INTO v_res FROM reserva WHERE id_reserva = NEW.id_reserva FOR UPDATE;
    IF v_res.estado <> 'BORRADOR' THEN
        RAISE EXCEPTION 'Solo se pueden agregar participantes mientras la reserva está en borrador';
    END IF;

    SELECT activo INTO v_activo FROM usuario WHERE id_usuario = NEW.id_usuario;
    IF NOT COALESCE(v_activo, FALSE) THEN
        RAISE EXCEPTION 'El usuario no existe o está inactivo';
    END IF;

    SELECT tc.max_participantes INTO v_max
    FROM cancha c JOIN tipo_cancha tc ON tc.id_tipo_cancha = c.id_tipo_cancha
    WHERE c.id_cancha = v_res.id_cancha;

    SELECT COUNT(*) INTO v_n FROM cuota WHERE id_reserva = NEW.id_reserva;
    IF v_n >= v_max THEN
        RAISE EXCEPTION 'Se alcanzó el máximo de % participantes para este tipo de cancha', v_max;
    END IF;

    RETURN NEW;
END;
$$;

-- Quitar participantes: solo en BORRADOR y nunca al organizador
CREATE FUNCTION fn_validar_baja_cuota() RETURNS trigger
LANGUAGE plpgsql AS $$
DECLARE
    v_estado VARCHAR(15);
BEGIN
    SELECT estado INTO v_estado FROM reserva WHERE id_reserva = OLD.id_reserva;
    IF v_estado <> 'BORRADOR' THEN
        RAISE EXCEPTION 'Solo se pueden quitar participantes mientras la reserva está en borrador';
    END IF;
    IF OLD.es_organizador THEN
        RAISE EXCEPTION 'El organizador no se puede quitar de la lista';
    END IF;
    RETURN OLD;
END;
$$;

-- ---------------------------------------------------------------------
-- Cancelar o expirar una reserva. Pagos hechos -> REEMBOLSO_PENDIENTE,
-- cuotas sin pagar -> ANULADA.
-- ---------------------------------------------------------------------
CREATE FUNCTION fn_cancelar_reserva(p_id_reserva BIGINT, p_estado VARCHAR, p_motivo VARCHAR)
RETURNS void LANGUAGE plpgsql AS $$
DECLARE
    v_res reserva%ROWTYPE;
BEGIN
    IF p_estado NOT IN ('CANCELADA', 'EXPIRADA') THEN
        RAISE EXCEPTION 'Estado final inválido: %', p_estado;
    END IF;

    SELECT * INTO v_res FROM reserva WHERE id_reserva = p_id_reserva FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'La reserva % no existe', p_id_reserva;
    END IF;
    IF v_res.estado NOT IN ('BORRADOR', 'PENDIENTE_PAGO', 'CONFIRMADA') THEN
        RAISE EXCEPTION 'La reserva ya está % y no se puede cancelar', v_res.estado;
    END IF;

    UPDATE cuota
       SET estado = CASE WHEN estado = 'PAGADA' THEN 'REEMBOLSO_PENDIENTE' ELSE 'ANULADA' END
     WHERE id_reserva = p_id_reserva AND estado IN ('PENDIENTE', 'PAGADA');

    UPDATE reserva
       SET estado = p_estado, motivo_cancelacion = p_motivo
     WHERE id_reserva = p_id_reserva;

    IF v_res.estado <> 'BORRADOR' THEN
        INSERT INTO notificacion (id_usuario, id_reserva, tipo, mensaje)
        SELECT c.id_usuario, p_id_reserva, 'RESERVA_CANCELADA',
               'La reserva #' || p_id_reserva || ' fue cancelada. ' || p_motivo
               || CASE WHEN c.estado = 'REEMBOLSO_PENDIENTE' THEN ' Tu pago quedó con reembolso pendiente.' ELSE '' END
        FROM cuota c
        WHERE c.id_reserva = p_id_reserva;
    END IF;
END;
$$;

-- ---------------------------------------------------------------------
-- Enviar cuotas: valida mín/máx de participantes, reparte el monto,
-- abre el plazo de pago y notifica a los invitados.
-- Reparto: cada invitado paga el monto/n redondeado hacia abajo a S/ 0.10;
-- el organizador paga el resto (diferencia mínima). Ej.: 50/6 -> 5 x 8.30 + 8.50
-- Para redondear a soles enteros, cambiar v_unidad a 1.00
-- ---------------------------------------------------------------------
CREATE FUNCTION fn_enviar_cuotas(p_id_reserva BIGINT)
RETURNS void LANGUAGE plpgsql AS $$
DECLARE
    v_unidad CONSTANT NUMERIC := 0.10;
    v_ahora  TIMESTAMP := fn_ahora_lima();
    v_res    reserva%ROWTYPE;
    v_min    SMALLINT;
    v_max    SMALLINT;
    v_n      INTEGER;
    v_base   NUMERIC(10,2);
    v_org    NUMERIC(10,2);
    v_vence  TIMESTAMP;
    v_cancha VARCHAR(50);
BEGIN
    PERFORM fn_actualizar_estados_reservas();

    SELECT * INTO v_res FROM reserva WHERE id_reserva = p_id_reserva FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'La reserva % no existe', p_id_reserva;
    END IF;
    IF v_res.estado <> 'BORRADOR' THEN
        RAISE EXCEPTION 'No se pueden enviar cuotas: la reserva está en estado %', v_res.estado;
    END IF;

    SELECT tc.min_participantes, tc.max_participantes, c.nombre
      INTO v_min, v_max, v_cancha
    FROM cancha c JOIN tipo_cancha tc ON tc.id_tipo_cancha = c.id_tipo_cancha
    WHERE c.id_cancha = v_res.id_cancha;

    SELECT COUNT(*) INTO v_n FROM cuota WHERE id_reserva = p_id_reserva;
    IF v_n < v_min THEN
        RAISE EXCEPTION 'Se necesitan al menos % participantes (hay %)', v_min, v_n;
    END IF;
    IF v_n > v_max THEN
        RAISE EXCEPTION 'Se permiten como máximo % participantes (hay %)', v_max, v_n;
    END IF;

    v_base  := TRUNC(v_res.monto_total / v_n / v_unidad) * v_unidad;
    v_org   := v_res.monto_total - v_base * (v_n - 1);
    v_vence := LEAST(v_ahora + INTERVAL '20 hours', (v_res.fecha + v_res.hora_inicio) - INTERVAL '1 hour');
    IF v_vence <= v_ahora THEN
        RAISE EXCEPTION 'Ya no hay tiempo suficiente para cobrar las cuotas de esta reserva';
    END IF;

    UPDATE cuota
       SET monto = CASE WHEN es_organizador THEN v_org ELSE v_base END,
           estado = 'PENDIENTE'
     WHERE id_reserva = p_id_reserva;

    UPDATE reserva
       SET estado = 'PENDIENTE_PAGO', enviada_en = v_ahora, vence_en = v_vence, aviso_enviado = FALSE
     WHERE id_reserva = p_id_reserva;

    INSERT INTO notificacion (id_usuario, id_reserva, tipo, mensaje)
    SELECT c.id_usuario, p_id_reserva, 'INVITACION_PAGO',
           u.nombres || ' te invitó a jugar en ' || v_cancha || ' el ' || to_char(v_res.fecha, 'DD/MM/YYYY')
           || ' a las ' || left(v_res.hora_inicio::text, 5) || '. Tu cuota es S/ '
           || to_char(c.monto, 'FM999990.00') || '. Tienes hasta el ' || to_char(v_vence, 'DD/MM HH24:MI')
           || ' para pagar; si no se completan los pagos, la reserva se cancela.'
    FROM cuota c
    JOIN reserva r ON r.id_reserva = c.id_reserva
    JOIN usuario u ON u.id_usuario = r.id_usuario
    WHERE c.id_reserva = p_id_reserva AND NOT c.es_organizador;
END;
$$;

-- ---------------------------------------------------------------------
-- Validar el pago ANTES de insertarlo
-- ---------------------------------------------------------------------
CREATE FUNCTION fn_validar_pago() RETURNS trigger
LANGUAGE plpgsql AS $$
DECLARE
    v_id_reserva BIGINT;
    v_res        reserva%ROWTYPE;
    v_cuota      cuota%ROWTYPE;
BEGIN
    SELECT id_reserva INTO v_id_reserva FROM cuota WHERE id_cuota = NEW.id_cuota;
    IF v_id_reserva IS NULL THEN
        RAISE EXCEPTION 'La cuota % no existe', NEW.id_cuota;
    END IF;

    SELECT * INTO v_res   FROM reserva WHERE id_reserva = v_id_reserva FOR UPDATE;
    SELECT * INTO v_cuota FROM cuota   WHERE id_cuota   = NEW.id_cuota FOR UPDATE;

    IF v_res.estado <> 'PENDIENTE_PAGO' THEN
        RAISE EXCEPTION 'La reserva no está esperando pagos (estado: %)', v_res.estado;
    END IF;
    IF fn_ahora_lima() >= v_res.vence_en THEN
        RAISE EXCEPTION 'El plazo de pago de esta reserva ya venció';
    END IF;
    IF v_cuota.estado <> 'PENDIENTE' THEN
        RAISE EXCEPTION 'La cuota ya fue pagada o anulada';
    END IF;
    IF NEW.id_usuario_pagador NOT IN (v_cuota.id_usuario, v_res.id_usuario) THEN
        RAISE EXCEPTION 'Solo el participante o el organizador pueden pagar esta cuota';
    END IF;

    NEW.monto := v_cuota.monto;
    RETURN NEW;
END;
$$;

-- ---------------------------------------------------------------------
-- DESPUÉS de un pago: marca la cuota PAGADA, avisa y, si ya pagaron todos,
-- confirma la reserva y registra los contactos.
-- ---------------------------------------------------------------------
CREATE FUNCTION fn_confirmar_pago() RETURNS trigger
LANGUAGE plpgsql AS $$
DECLARE
    v_cuota      cuota%ROWTYPE;
    v_res        reserva%ROWTYPE;
    v_pagador    TEXT;
    v_pendientes INTEGER;
BEGIN
    UPDATE cuota SET estado = 'PAGADA' WHERE id_cuota = NEW.id_cuota RETURNING * INTO v_cuota;
    SELECT * INTO v_res FROM reserva WHERE id_reserva = v_cuota.id_reserva;
    SELECT nombres || ' ' || apellidos INTO v_pagador FROM usuario WHERE id_usuario = NEW.id_usuario_pagador;

    -- Si el organizador pagó por otra persona, esa persona lo sabe
    IF NEW.id_usuario_pagador <> v_cuota.id_usuario THEN
        PERFORM fn_notificar(v_cuota.id_usuario, v_res.id_reserva, 'PAGO_RECIBIDO',
                             'El organizador pagó tu cuota de S/ ' || to_char(NEW.monto, 'FM999990.00') || '.');
    END IF;
    -- Si pagó otra persona, el organizador lo sabe
    IF NEW.id_usuario_pagador <> v_res.id_usuario THEN
        PERFORM fn_notificar(v_res.id_usuario, v_res.id_reserva, 'PAGO_RECIBIDO',
                             v_pagador || ' pagó su cuota de S/ ' || to_char(NEW.monto, 'FM999990.00') || '.');
    END IF;

    SELECT COUNT(*) INTO v_pendientes
    FROM cuota WHERE id_reserva = v_res.id_reserva AND estado = 'PENDIENTE';

    IF v_pendientes = 0 THEN
        UPDATE reserva SET estado = 'CONFIRMADA' WHERE id_reserva = v_res.id_reserva;

        INSERT INTO notificacion (id_usuario, id_reserva, tipo, mensaje)
        SELECT c.id_usuario, v_res.id_reserva, 'RESERVA_CONFIRMADA',
               'Se pagaron todas las cuotas: la cancha quedó reservada el '
               || to_char(v_res.fecha, 'DD/MM/YYYY') || ' de ' || left(v_res.hora_inicio::text, 5)
               || ' a ' || left(v_res.hora_fin::text, 5) || '.'
        FROM cuota c WHERE c.id_reserva = v_res.id_reserva;

        INSERT INTO contacto (id_usuario, id_contacto, ultima_vez)
        SELECT a.id_usuario, b.id_usuario, v_res.fecha
        FROM cuota a
        JOIN cuota b ON b.id_reserva = a.id_reserva AND b.id_usuario <> a.id_usuario
        WHERE a.id_reserva = v_res.id_reserva
        ON CONFLICT (id_usuario, id_contacto) DO UPDATE SET ultima_vez = EXCLUDED.ultima_vez;
    END IF;

    RETURN NULL;
END;
$$;

-- ---------------------------------------------------------------------
-- El organizador paga todas las cuotas que faltan (una sola operación)
-- Devuelve el monto total que pagó.
-- ---------------------------------------------------------------------
CREATE FUNCTION fn_pagar_restante(p_id_reserva BIGINT, p_id_organizador BIGINT,
                                  p_id_medio_pago SMALLINT, p_numero_operacion VARCHAR)
RETURNS NUMERIC LANGUAGE plpgsql AS $$
DECLARE
    v_res   reserva%ROWTYPE;
    r       RECORD;
    v_total NUMERIC(10,2) := 0;
BEGIN
    SELECT * INTO v_res FROM reserva WHERE id_reserva = p_id_reserva FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'La reserva % no existe', p_id_reserva;
    END IF;
    IF v_res.id_usuario <> p_id_organizador THEN
        RAISE EXCEPTION 'Solo el organizador puede pagar lo que falta';
    END IF;

    FOR r IN SELECT id_cuota, monto FROM cuota
             WHERE id_reserva = p_id_reserva AND estado = 'PENDIENTE' ORDER BY id_cuota LOOP
        INSERT INTO pago (id_cuota, id_usuario_pagador, id_medio_pago, numero_operacion)
        VALUES (r.id_cuota, p_id_organizador, p_id_medio_pago, p_numero_operacion);
        v_total := v_total + r.monto;
    END LOOP;

    IF v_total = 0 THEN
        RAISE EXCEPTION 'No hay cuotas pendientes en esta reserva';
    END IF;
    RETURN v_total;
END;
$$;

-- ---------------------------------------------------------------------
-- Reseña: solo participantes que pagaron, y solo si la reserva terminó
-- ---------------------------------------------------------------------
CREATE FUNCTION fn_validar_resena() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM reserva WHERE id_reserva = NEW.id_reserva AND estado = 'FINALIZADA') THEN
        RAISE EXCEPTION 'Solo se puede calificar una reserva finalizada';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM cuota WHERE id_reserva = NEW.id_reserva
                   AND id_usuario = NEW.id_usuario AND estado = 'PAGADA') THEN
        RAISE EXCEPTION 'Solo los participantes de la reserva pueden calificarla';
    END IF;
    RETURN NEW;
END;
$$;

-- ---------------------------------------------------------------------
-- Mantenimiento de estados (la app la ejecuta cada minuto):
--   1) borradores que no se enviaron a tiempo -> EXPIRADA
--   2) pagos que no se completaron a tiempo   -> CANCELADA (con reembolso pendiente)
--   3) aviso cuando faltan 4 horas o menos para el vencimiento
--   4) reservas cuya hora ya terminó          -> FINALIZADA (invita a calificar)
-- ---------------------------------------------------------------------
CREATE FUNCTION fn_actualizar_estados_reservas()
RETURNS void LANGUAGE plpgsql AS $$
DECLARE
    v_ahora TIMESTAMP := fn_ahora_lima();
    r       RECORD;
    v_n     INTEGER;
    v_monto NUMERIC(10,2);
BEGIN
    FOR r IN SELECT id_reserva FROM reserva
             WHERE estado = 'BORRADOR' AND vence_en <= v_ahora FOR UPDATE SKIP LOCKED LOOP
        PERFORM fn_cancelar_reserva(r.id_reserva, 'EXPIRADA', 'El borrador no se envió a tiempo.');
    END LOOP;

    FOR r IN SELECT id_reserva FROM reserva
             WHERE estado = 'PENDIENTE_PAGO' AND vence_en <= v_ahora FOR UPDATE SKIP LOCKED LOOP
        PERFORM fn_cancelar_reserva(r.id_reserva, 'CANCELADA', 'Venció el plazo sin completar todos los pagos.');
    END LOOP;

    FOR r IN SELECT id_reserva, id_usuario, vence_en FROM reserva
             WHERE estado = 'PENDIENTE_PAGO' AND NOT aviso_enviado
               AND vence_en - v_ahora <= INTERVAL '4 hours' FOR UPDATE SKIP LOCKED LOOP
        INSERT INTO notificacion (id_usuario, id_reserva, tipo, mensaje)
        SELECT c.id_usuario, r.id_reserva, 'RECORDATORIO',
               'Quedan pocas horas para pagar tu cuota de S/ ' || to_char(c.monto, 'FM999990.00')
               || '. Plazo: ' || to_char(r.vence_en, 'DD/MM HH24:MI') || '.'
        FROM cuota c
        WHERE c.id_reserva = r.id_reserva AND c.estado = 'PENDIENTE' AND c.id_usuario <> r.id_usuario;

        SELECT COUNT(*), COALESCE(SUM(monto), 0) INTO v_n, v_monto
        FROM cuota WHERE id_reserva = r.id_reserva AND estado = 'PENDIENTE';

        IF v_n > 0 THEN
            PERFORM fn_notificar(r.id_usuario, r.id_reserva, 'RECORDATORIO',
                'Faltan ' || v_n || ' cuota(s) por pagar (S/ ' || to_char(v_monto, 'FM999990.00')
                || '). Puedes pagar lo restante tú o seguir esperando; si no se completa antes del '
                || to_char(r.vence_en, 'DD/MM HH24:MI') || ', la reserva se cancelará.');
        END IF;
        UPDATE reserva SET aviso_enviado = TRUE WHERE id_reserva = r.id_reserva;
    END LOOP;

    FOR r IN SELECT id_reserva FROM reserva
             WHERE estado = 'CONFIRMADA' AND (fecha + hora_fin) <= v_ahora FOR UPDATE SKIP LOCKED LOOP
        UPDATE reserva SET estado = 'FINALIZADA' WHERE id_reserva = r.id_reserva;
        INSERT INTO notificacion (id_usuario, id_reserva, tipo, mensaje)
        SELECT c.id_usuario, r.id_reserva, 'CALIFICAR',
               'Terminó tu partido de la reserva #' || r.id_reserva || '. Cuéntanos cómo te fue: califica con estrellas y deja un comentario.'
        FROM cuota c WHERE c.id_reserva = r.id_reserva AND c.estado = 'PAGADA';
    END LOOP;
END;
$$;

-- ---------------------------------------------------------------------
-- TRIGGERS
-- ---------------------------------------------------------------------
CREATE TRIGGER tg_reserva_preparar
BEFORE INSERT ON reserva
FOR EACH ROW EXECUTE FUNCTION fn_preparar_reserva();

CREATE TRIGGER tg_reserva_validar_matricula
BEFORE INSERT OR UPDATE OF id_usuario ON reserva
FOR EACH ROW EXECUTE FUNCTION fn_validar_matricula_reserva();

CREATE TRIGGER tg_reserva_agregar_organizador
AFTER INSERT ON reserva
FOR EACH ROW EXECUTE FUNCTION fn_agregar_organizador();

CREATE TRIGGER tg_cuota_validar
BEFORE INSERT ON cuota
FOR EACH ROW EXECUTE FUNCTION fn_validar_cuota();

CREATE TRIGGER tg_cuota_validar_baja
BEFORE DELETE ON cuota
FOR EACH ROW EXECUTE FUNCTION fn_validar_baja_cuota();

CREATE TRIGGER tg_pago_validar
BEFORE INSERT ON pago
FOR EACH ROW EXECUTE FUNCTION fn_validar_pago();

CREATE TRIGGER tg_pago_confirmar
AFTER INSERT ON pago
FOR EACH ROW EXECUTE FUNCTION fn_confirmar_pago();

CREATE TRIGGER tg_resena_validar
BEFORE INSERT ON resena
FOR EACH ROW EXECUTE FUNCTION fn_validar_resena();

-- ---------------------------------------------------------------------
-- VISTAS de apoyo para listados y reportes
-- ---------------------------------------------------------------------
-- Detalle de reservas
CREATE VIEW vw_reserva_detalle AS
SELECT r.id_reserva,
       r.fecha,
       r.hora_inicio,
       r.hora_fin,
       c.nombre                         AS cancha,
       tc.nombre                        AS tipo_cancha,
       u.id_usuario                     AS id_organizador,
       u.codigo_institucional,
       u.apellidos || ', ' || u.nombres AS organizador,
       tu.nombre                        AS tipo_usuario,
       r.tarifa_hora_aplicada,
       r.monto_total,
       r.estado,
       r.vence_en,
       r.motivo_cancelacion
FROM reserva r
JOIN cancha       c  ON c.id_cancha        = r.id_cancha
JOIN tipo_cancha  tc ON tc.id_tipo_cancha  = c.id_tipo_cancha
JOIN usuario      u  ON u.id_usuario       = r.id_usuario
JOIN tipo_usuario tu ON tu.id_tipo_usuario = u.id_tipo_usuario;

-- Reporte por participante: quién pagó, cuándo, con qué medio y qué operación
CREATE VIEW vw_cuota_detalle AS
SELECT c.id_cuota,
       c.id_reserva,
       c.id_usuario,
       u.apellidos || ', ' || u.nombres AS participante,
       u.email,
       c.es_organizador,
       c.monto,
       c.estado                         AS estado_cuota,
       p.fecha_pago,
       mp.nombre                        AS medio_pago,
       p.numero_operacion,
       CASE WHEN p.id_usuario_pagador <> c.id_usuario
            THEN up.apellidos || ', ' || up.nombres END AS pagado_por
FROM cuota c
JOIN usuario u            ON u.id_usuario = c.id_usuario
LEFT JOIN pago p          ON p.id_cuota = c.id_cuota
LEFT JOIN medio_pago mp   ON mp.id_medio_pago = p.id_medio_pago
LEFT JOIN usuario up      ON up.id_usuario = p.id_usuario_pagador;

-- Resumen por reserva: cuántos pagaron, cuánto se recaudó y cuánto falta
CREATE VIEW vw_resumen_pagos AS
SELECT r.id_reserva,
       r.estado,
       r.monto_total,
       r.vence_en,
       COUNT(c.id_cuota)                                                    AS participantes,
       COUNT(*) FILTER (WHERE c.estado = 'PAGADA')                          AS cuotas_pagadas,
       COUNT(*) FILTER (WHERE c.estado = 'PENDIENTE')                       AS cuotas_pendientes,
       COALESCE(SUM(c.monto) FILTER (WHERE c.estado = 'PAGADA'), 0)         AS recaudado,
       COALESCE(SUM(c.monto) FILTER (WHERE c.estado = 'PENDIENTE'), 0)     AS por_recaudar,
       COALESCE(SUM(c.monto) FILTER (WHERE c.estado = 'REEMBOLSO_PENDIENTE'), 0) AS reembolso_pendiente
FROM reserva r
LEFT JOIN cuota c ON c.id_reserva = r.id_reserva
GROUP BY r.id_reserva;

-- Promedio de estrellas por cancha
CREATE VIEW vw_cancha_calificacion AS
SELECT c.id_cancha,
       c.nombre                    AS cancha,
       tc.nombre                   AS tipo_cancha,
       ROUND(AVG(rs.puntuacion), 1) AS promedio,
       COUNT(rs.id_resena)          AS total_resenas
FROM cancha c
JOIN tipo_cancha tc  ON tc.id_tipo_cancha = c.id_tipo_cancha
LEFT JOIN reserva r  ON r.id_cancha = c.id_cancha
LEFT JOIN resena rs  ON rs.id_reserva = r.id_reserva
GROUP BY c.id_cancha, c.nombre, tc.nombre;

-- =====================================================================
-- DATOS INICIALES
-- =====================================================================
INSERT INTO tipo_usuario (nombre, descripcion) VALUES
    ('ALUMNO',        'Estudiante de la institución'),
    ('PROFESOR',      'Docente de la institución'),
    ('ADMINISTRADOR', 'Dueño / personal que gestiona canchas, tarifas y reservas');

-- Tarifas y límites. FUTBOL, BASQUET y FRONTON vienen del enunciado;
-- VOLEY y PING_PONG son valores propuestos (editables).
INSERT INTO tipo_cancha (nombre, descripcion, tarifa_hora, min_participantes, max_participantes) VALUES
    ('FUTBOL',    'Cancha de fútbol',  80.00, 10, 14),
    ('BASQUET',   'Cancha de básquet', 50.00,  6, 10),
    ('VOLEY',     'Cancha de vóley',   40.00,  6, 12),
    ('FRONTON',   'Cancha de frontón', 30.00,  2,  4),
    ('PING_PONG', 'Mesa de ping-pong', 10.00,  2,  4);

-- Inventario: 2 fútbol, 1 básquet, 2 vóley, 1 frontón, 1 mesa de ping-pong
INSERT INTO cancha (id_tipo_cancha, nombre, ubicacion)
SELECT tc.id_tipo_cancha, v.nombre, v.ubicacion
FROM (VALUES
    (1, 'FUTBOL',    'Fútbol 1',            'Campo deportivo - Zona A'),
    (2, 'FUTBOL',    'Fútbol 2',            'Campo deportivo - Zona A'),
    (3, 'BASQUET',   'Básquet 1',           'Losa deportiva - Zona B'),
    (4, 'VOLEY',     'Vóley 1',             'Losa deportiva - Zona B'),
    (5, 'VOLEY',     'Vóley 2',             'Losa deportiva - Zona B'),
    (6, 'FRONTON',   'Frontón 1',           'Zona C'),
    (7, 'PING_PONG', 'Mesa de ping-pong 1', 'Sala de recreación')
) AS v (orden, tipo, nombre, ubicacion)
JOIN tipo_cancha tc ON tc.nombre = v.tipo
ORDER BY v.orden;

INSERT INTO medio_pago (nombre, descripcion) VALUES
    ('YAPE',          'Pago con Yape (simulado)'),
    ('PLIN',          'Pago con Plin (simulado)'),
    ('TRANSFERENCIA', 'Transferencia bancaria (simulada)');

-- Semestres (FECHAS DE EJEMPLO: ajustar al calendario académico real)
INSERT INTO semestre (codigo, fecha_inicio, fecha_fin) VALUES
    ('2026-1', DATE '2026-03-16', DATE '2026-07-18'),
    ('2026-2', DATE '2026-08-17', DATE '2026-12-19');

-- Si hoy no cae dentro de ningún semestre (por ejemplo, si el profesor revisa
-- el trabajo después del 19/12/2026), se crea un semestre de demostración para
-- que las reglas de matrícula sigan siendo probables.
DO $$
DECLARE
    v_hoy DATE := fn_ahora_lima()::date;
    v_fin DATE;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM semestre WHERE v_hoy BETWEEN fecha_inicio AND fecha_fin) THEN
        v_fin := LEAST(v_hoy + 150, (SELECT MIN(fecha_inicio) FROM semestre WHERE fecha_inicio > v_hoy) - 1);
        IF v_fin > v_hoy THEN
            INSERT INTO semestre (codigo, fecha_inicio, fecha_fin)
            VALUES ('DEMO-' || to_char(v_hoy, 'YYYYMMDD'), v_hoy, v_fin);
        END IF;
    END IF;
END $$;

-- Usuarios de prueba. Contraseña de TODOS: Demo2026!  (hash BCrypt generado aquí)
INSERT INTO usuario (id_tipo_usuario, codigo_institucional, nombres, apellidos, email, password_hash, telefono, es_demo)
SELECT tu.id_tipo_usuario, v.codigo, v.nombres, v.apellidos, v.email,
       crypt('Demo2026!', gen_salt('bf', 10)), v.telefono, TRUE
FROM (VALUES
    (1,  'ADMINISTRADOR', 'ADM001',   'Rosa',      'Paredes León',     'rosa.paredes@institucion.edu.pe',      NULL),
    (2,  'PROFESOR',      'P2026001', 'Carlos',    'Mendoza Silva',    'carlos.mendoza@institucion.edu.pe',    '912345678'),
    (3,  'ALUMNO',        'A2026001', 'Lucía',     'Ramos Quispe',     'lucia.ramos@institucion.edu.pe',       '987654321'),
    (4,  'ALUMNO',        'A2025014', 'Diego',     'Torres Huamán',    'diego.torres@institucion.edu.pe',      '955111222'),
    (5,  'ALUMNO',        'A2026002', 'Marco',     'Salazar Rojas',    'marco.salazar@institucion.edu.pe',     '944000002'),
    (6,  'ALUMNO',        'A2026003', 'Valeria',   'Cruz Medina',      'valeria.cruz@institucion.edu.pe',      '944000003'),
    (7,  'ALUMNO',        'A2026004', 'Andrea',    'Flores Vega',      'andrea.flores@institucion.edu.pe',     '944000004'),
    (8,  'ALUMNO',        'A2026005', 'Sebastián', 'Núñez Campos',     'sebastian.nunez@institucion.edu.pe',   '944000005'),
    (9,  'ALUMNO',        'A2026006', 'Camila',    'Rivera Soto',      'camila.rivera@institucion.edu.pe',     '944000006'),
    (10, 'ALUMNO',        'A2026007', 'Jorge',     'Castillo Ponce',   'jorge.castillo@institucion.edu.pe',    '944000007'),
    (11, 'ALUMNO',        'A2026008', 'Fiorella',  'Ayala Díaz',       'fiorella.ayala@institucion.edu.pe',    '944000008'),
    (12, 'ALUMNO',        'A2026009', 'Renzo',     'Gutiérrez Luna',   'renzo.gutierrez@institucion.edu.pe',   '944000009')
) AS v (orden, tipo, codigo, nombres, apellidos, email, telefono)
JOIN tipo_usuario tu ON tu.nombre = v.tipo
ORDER BY v.orden;

-- Matrículas: todos los alumnos salvo Diego están matriculados en el semestre
-- vigente; Diego solo lo estuvo en 2026-1 (no puede organizar, sí ser invitado).
INSERT INTO matricula (id_usuario, id_semestre, fecha_matricula)
SELECT u.id_usuario, s.id_semestre, s.fecha_inicio
FROM usuario u
CROSS JOIN semestre s
WHERE u.codigo_institucional LIKE 'A2026%'
  AND fn_ahora_lima()::date BETWEEN s.fecha_inicio AND s.fecha_fin;

INSERT INTO matricula (id_usuario, id_semestre, fecha_matricula)
SELECT u.id_usuario, s.id_semestre, DATE '2026-03-09'
FROM usuario u, semestre s
WHERE u.codigo_institucional = 'A2025014' AND s.codigo = '2026-1';

-- ---------------------------------------------------------------------
-- RESERVAS DE DEMOSTRACIÓN (se generan ejecutando el flujo real, con fechas
-- relativas a hoy, para que siempre sean válidas):
--   A) Frontón 1, FINALIZADA, organiza Lucía  -> historial y reseñas
--   B) Vóley 1,   CONFIRMADA, organiza Carlos -> cancha ya reservada
--   C) Básquet 1, PENDIENTE_PAGO, organiza Lucía -> faltan pagos (3 de 6)
-- ---------------------------------------------------------------------
DO $$
DECLARE
    v_hoy   DATE := fn_ahora_lima()::date;
    v_res   BIGINT;
    v_yape  SMALLINT := (SELECT id_medio_pago FROM medio_pago WHERE nombre = 'YAPE');
BEGIN
    -- A) Frontón: Lucía + Carlos + Marco (3 jugadores, S/ 30 -> S/ 10 c/u)
    INSERT INTO reserva (id_usuario, id_cancha, fecha, hora_inicio, hora_fin)
    SELECT u.id_usuario, c.id_cancha, v_hoy + 2, TIME '10:00', TIME '11:00'
    FROM usuario u, cancha c
    WHERE u.codigo_institucional = 'A2026001' AND c.nombre = 'Frontón 1'
    RETURNING id_reserva INTO v_res;

    INSERT INTO cuota (id_reserva, id_usuario)
    SELECT v_res, id_usuario FROM usuario WHERE codigo_institucional IN ('P2026001', 'A2026002');

    PERFORM fn_enviar_cuotas(v_res);

    INSERT INTO pago (id_cuota, id_usuario_pagador, id_medio_pago, numero_operacion)
    SELECT c.id_cuota, c.id_usuario, v_yape, 'DEMO-' || lpad(c.id_cuota::text, 6, '0')
    FROM cuota c WHERE c.id_reserva = v_res;

    UPDATE reserva SET fecha = v_hoy - 5 WHERE id_reserva = v_res;   -- la movemos al pasado
    PERFORM fn_actualizar_estados_reservas();                         -- pasa a FINALIZADA

    INSERT INTO resena (id_reserva, id_usuario, puntuacion, comentario)
    SELECT v_res, id_usuario, 5, 'Buena cancha y todo muy bien organizado.'
    FROM usuario WHERE codigo_institucional = 'P2026001';

    -- B) Vóley: Carlos + 5 alumnos (6 jugadores, S/ 40 -> 5 x 6.60 + 7.00)
    INSERT INTO reserva (id_usuario, id_cancha, fecha, hora_inicio, hora_fin)
    SELECT u.id_usuario, c.id_cancha, v_hoy + 4, TIME '10:00', TIME '11:00'
    FROM usuario u, cancha c
    WHERE u.codigo_institucional = 'P2026001' AND c.nombre = 'Vóley 1'
    RETURNING id_reserva INTO v_res;

    INSERT INTO cuota (id_reserva, id_usuario)
    SELECT v_res, id_usuario FROM usuario
    WHERE codigo_institucional IN ('A2026002', 'A2026003', 'A2026004', 'A2026005', 'A2026006');

    PERFORM fn_enviar_cuotas(v_res);

    INSERT INTO pago (id_cuota, id_usuario_pagador, id_medio_pago, numero_operacion)
    SELECT c.id_cuota, c.id_usuario, v_yape, 'DEMO-' || lpad(c.id_cuota::text, 6, '0')
    FROM cuota c WHERE c.id_reserva = v_res;

    -- C) Básquet: Lucía + 5 alumnos (6 jugadores, S/ 100 -> 5 x 16.60 + 17.00); pagaron 2
    INSERT INTO reserva (id_usuario, id_cancha, fecha, hora_inicio, hora_fin)
    SELECT u.id_usuario, c.id_cancha, v_hoy + 3, TIME '16:00', TIME '18:00'
    FROM usuario u, cancha c
    WHERE u.codigo_institucional = 'A2026001' AND c.nombre = 'Básquet 1'
    RETURNING id_reserva INTO v_res;

    INSERT INTO cuota (id_reserva, id_usuario)
    SELECT v_res, id_usuario FROM usuario
    WHERE codigo_institucional IN ('A2026003', 'A2026004', 'A2026005', 'A2026006', 'A2026007');

    PERFORM fn_enviar_cuotas(v_res);

    INSERT INTO pago (id_cuota, id_usuario_pagador, id_medio_pago, numero_operacion)
    SELECT c.id_cuota, c.id_usuario, v_yape, 'DEMO-' || lpad(c.id_cuota::text, 6, '0')
    FROM cuota c
    JOIN usuario u ON u.id_usuario = c.id_usuario
    WHERE c.id_reserva = v_res AND u.codigo_institucional IN ('A2026003', 'A2026004');
END $$;

-- ---------------------------------------------------------------------
-- Pruebas de las reglas (descomentar de una en una; cada una debe FALLAR)
-- ---------------------------------------------------------------------
-- a) Diego no tiene matrícula vigente:
-- INSERT INTO reserva (id_usuario, id_cancha, fecha, hora_inicio, hora_fin)
-- SELECT u.id_usuario, c.id_cancha, fn_ahora_lima()::date + 5, TIME '09:00', TIME '10:00'
-- FROM usuario u, cancha c WHERE u.codigo_institucional = 'A2025014' AND c.nombre = 'Frontón 1';
-- b) Horario cruzado con la reserva C (Básquet 1, 16:00-18:00 dentro de 3 días):
-- INSERT INTO reserva (id_usuario, id_cancha, fecha, hora_inicio, hora_fin)
-- SELECT u.id_usuario, c.id_cancha, fn_ahora_lima()::date + 3, TIME '17:00', TIME '19:00'
-- FROM usuario u, cancha c WHERE u.codigo_institucional = 'P2026001' AND c.nombre = 'Básquet 1';
-- c) Sin 24 horas de anticipación (reserva para hoy mismo):
-- INSERT INTO reserva (id_usuario, id_cancha, fecha, hora_inicio, hora_fin)
-- SELECT u.id_usuario, c.id_cancha, fn_ahora_lima()::date, TIME '22:00', TIME '23:00'
-- FROM usuario u, cancha c WHERE u.codigo_institucional = 'P2026001' AND c.nombre = 'Frontón 1';
