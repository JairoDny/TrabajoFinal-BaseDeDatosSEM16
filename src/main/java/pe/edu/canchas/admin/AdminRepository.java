package pe.edu.canchas.admin;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import pe.edu.canchas.reserva.ReservaDetalleDto;
import pe.edu.canchas.reserva.TipoCanchaDto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

@Repository
public class AdminRepository {

    private final JdbcClient jdbc;

    public AdminRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<ConteoEstadoRow> contarReservasPorEstado() {
        String sql = """
                SELECT estado, COUNT(*) AS cantidad
                FROM reserva
                GROUP BY estado
                ORDER BY CASE estado
                    WHEN 'PENDIENTE_PAGO' THEN 1
                    WHEN 'CONFIRMADA' THEN 2
                    WHEN 'BORRADOR' THEN 3
                    WHEN 'FINALIZADA' THEN 4
                    WHEN 'CANCELADA' THEN 5
                    ELSE 6
                END
                """;
        return jdbc.sql(sql).query(ConteoEstadoRow.class).list();
    }

    public TotalesRecaudacionRow obtenerTotalesRecaudacion() {
        String sql = """
                SELECT COALESCE(SUM(recaudado), 0) AS total_recaudado,
                       COALESCE(SUM(por_recaudar) FILTER (WHERE estado = 'PENDIENTE_PAGO'), 0) AS total_por_recaudar,
                       COALESCE(SUM(reembolso_pendiente), 0) AS total_reembolso
                FROM vw_resumen_pagos
                """;
        return jdbc.sql(sql).query(TotalesRecaudacionRow.class).single();
    }

    public List<ReservaAdminRow> listarProximasReservas() {
        String sql = """
                SELECT v.id_reserva, v.fecha, v.hora_inicio, v.hora_fin, v.cancha, v.tipo_cancha,
                       v.organizador, v.monto_total, v.estado,
                       rp.cuotas_pagadas, rp.participantes, rp.recaudado, rp.por_recaudar
                FROM vw_reserva_detalle v
                JOIN vw_resumen_pagos rp ON rp.id_reserva = v.id_reserva
                WHERE v.estado IN ('BORRADOR', 'PENDIENTE_PAGO', 'CONFIRMADA')
                ORDER BY v.fecha ASC, v.hora_inicio ASC
                LIMIT 10
                """;
        return jdbc.sql(sql).query(ReservaAdminRow.class).list();
    }

    public List<ReservaAdminRow> listarReservas(String estado) {
        if (estado == null || estado.isBlank()) {
            String sql = """
                    SELECT v.id_reserva, v.fecha, v.hora_inicio, v.hora_fin, v.cancha, v.tipo_cancha,
                           v.organizador, v.monto_total, v.estado,
                           rp.cuotas_pagadas, rp.participantes, rp.recaudado, rp.por_recaudar
                    FROM vw_reserva_detalle v
                    JOIN vw_resumen_pagos rp ON rp.id_reserva = v.id_reserva
                    ORDER BY v.fecha DESC, v.hora_inicio DESC, v.id_reserva DESC
                    """;
            return jdbc.sql(sql).query(ReservaAdminRow.class).list();
        }
        String sql = """
                SELECT v.id_reserva, v.fecha, v.hora_inicio, v.hora_fin, v.cancha, v.tipo_cancha,
                       v.organizador, v.monto_total, v.estado,
                       rp.cuotas_pagadas, rp.participantes, rp.recaudado, rp.por_recaudar
                FROM vw_reserva_detalle v
                JOIN vw_resumen_pagos rp ON rp.id_reserva = v.id_reserva
                WHERE v.estado = :estado
                ORDER BY v.fecha DESC, v.hora_inicio DESC, v.id_reserva DESC
                """;
        return jdbc.sql(sql)
                .param("estado", estado)
                .query(ReservaAdminRow.class)
                .list();
    }

    public Optional<ReservaDetalleDto> buscarReservaDetalle(Long idReserva) {
        String sql = """
                SELECT v.id_reserva, v.fecha, v.hora_inicio, v.hora_fin, v.cancha, v.tipo_cancha,
                       v.id_organizador, v.codigo_institucional, v.organizador, v.tipo_usuario,
                       v.tarifa_hora_aplicada, v.monto_total, v.estado, v.vence_en, v.motivo_cancelacion,
                       tc.min_participantes, tc.max_participantes, r.id_cancha
                FROM vw_reserva_detalle v
                JOIN reserva r ON r.id_reserva = v.id_reserva
                JOIN cancha c ON c.id_cancha = r.id_cancha
                JOIN tipo_cancha tc ON tc.id_tipo_cancha = c.id_tipo_cancha
                WHERE v.id_reserva = :idReserva
                """;
        return jdbc.sql(sql)
                .param("idReserva", idReserva)
                .query(ReservaDetalleDto.class)
                .optional();
    }

    public List<CanchaAdminRow> listarCanchas() {
        String sql = """
                SELECT c.id_cancha, c.nombre, c.ubicacion, c.estado, tc.nombre AS tipo_cancha, tc.tarifa_hora
                FROM cancha c
                JOIN tipo_cancha tc ON tc.id_tipo_cancha = c.id_tipo_cancha
                ORDER BY c.id_cancha
                """;
        return jdbc.sql(sql).query(CanchaAdminRow.class).list();
    }

    public void actualizarEstadoCancha(Integer idCancha, String estado) {
        jdbc.sql("UPDATE cancha SET estado = :estado WHERE id_cancha = :idCancha")
                .param("estado", estado)
                .param("idCancha", idCancha)
                .update();
    }

    public List<TipoCanchaDto> listarTiposCancha() {
        String sql = """
                SELECT id_tipo_cancha, nombre, descripcion, tarifa_hora, min_participantes, max_participantes
                FROM tipo_cancha
                ORDER BY id_tipo_cancha
                """;
        return jdbc.sql(sql).query(TipoCanchaDto.class).list();
    }

    public void actualizarTarifaYLimites(Short idTipoCancha, BigDecimal tarifaHora,
                                         Short minParticipantes, Short maxParticipantes) {
        String sql = """
                UPDATE tipo_cancha
                SET tarifa_hora = :tarifa,
                    min_participantes = :minPart,
                    max_participantes = :maxPart
                WHERE id_tipo_cancha = :id
                """;
        jdbc.sql(sql)
                .param("tarifa", tarifaHora)
                .param("minPart", minParticipantes)
                .param("maxPart", maxParticipantes)
                .param("id", idTipoCancha)
                .update();
    }

    public List<CanchaCalificacionRow> listarCalificacionesPorCancha() {
        String sql = """
                SELECT id_cancha, cancha, tipo_cancha, promedio, total_resenas
                FROM vw_cancha_calificacion
                ORDER BY promedio DESC NULLS LAST, total_resenas DESC, id_cancha
                """;
        return jdbc.sql(sql).query(CanchaCalificacionRow.class).list();
    }

    public List<ResenaAdminRow> listarTodasResenas() {
        String sql = """
                SELECT rs.id_resena, rs.id_reserva, c.nombre AS cancha, r.fecha AS fecha_reserva,
                       u.apellidos || ', ' || u.nombres AS autor, rs.puntuacion, rs.comentario, rs.fecha
                FROM resena rs
                JOIN reserva r ON r.id_reserva = rs.id_reserva
                JOIN cancha c ON c.id_cancha = r.id_cancha
                JOIN usuario u ON u.id_usuario = rs.id_usuario
                ORDER BY rs.fecha DESC, rs.id_resena DESC
                """;
        return jdbc.sql(sql).query(ResenaAdminRow.class).list();
    }

    public Optional<SemestreVigenteRow> obtenerSemestreVigente() {
        String sql = """
                SELECT id_semestre, codigo, fecha_inicio, fecha_fin
                FROM semestre
                WHERE fn_ahora_lima()::date BETWEEN fecha_inicio AND fecha_fin
                LIMIT 1
                """;
        return jdbc.sql(sql).query(SemestreVigenteRow.class).optional();
    }

    public List<AlumnoMatriculaRow> listarAlumnosConMatricula(Short idSemestre) {
        String sql = """
                SELECT u.id_usuario, u.codigo_institucional,
                       u.apellidos || ', ' || u.nombres AS nombre_completo,
                       u.email, u.activo,
                       m.estado AS estado_matricula,
                       m.fecha_matricula
                FROM usuario u
                JOIN tipo_usuario tu ON tu.id_tipo_usuario = u.id_tipo_usuario
                LEFT JOIN matricula m ON m.id_usuario = u.id_usuario AND m.id_semestre = :idSemestre
                WHERE tu.nombre = 'ALUMNO'
                ORDER BY u.apellidos, u.nombres
                """;
        return jdbc.sql(sql)
                .param("idSemestre", idSemestre)
                .query(AlumnoMatriculaRow.class)
                .list();
    }

    public void guardarMatricula(Long idUsuario, Short idSemestre, String estado) {
        String sql = """
                INSERT INTO matricula (id_usuario, id_semestre, fecha_matricula, estado)
                VALUES (:idUsuario, :idSemestre, fn_ahora_lima()::date, :estado)
                ON CONFLICT (id_usuario, id_semestre)
                DO UPDATE SET estado = EXCLUDED.estado, fecha_matricula = fn_ahora_lima()::date
                """;
        jdbc.sql(sql)
                .param("idUsuario", idUsuario)
                .param("idSemestre", idSemestre)
                .param("estado", estado)
                .update();
    }

    public record ConteoEstadoRow(String estado, long cantidad) {}

    public record TotalesRecaudacionRow(BigDecimal totalRecaudado, BigDecimal totalPorRecaudar, BigDecimal totalReembolso) {}

    public record ReservaAdminRow(
            Long idReserva,
            LocalDate fecha,
            LocalTime horaInicio,
            LocalTime horaFin,
            String cancha,
            String tipoCancha,
            String organizador,
            BigDecimal montoTotal,
            String estado,
            long cuotasPagadas,
            long participantes,
            BigDecimal recaudado,
            BigDecimal porRecaudar
    ) {}

    public record CanchaAdminRow(
            Integer idCancha,
            String nombre,
            String ubicacion,
            String estado,
            String tipoCancha,
            BigDecimal tarifaHora
    ) {}

    public record CanchaCalificacionRow(
            Integer idCancha,
            String cancha,
            String tipoCancha,
            BigDecimal promedio,
            long totalResenas
    ) {}

    public record ResenaAdminRow(
            Long idResena,
            Long idReserva,
            String cancha,
            LocalDate fechaReserva,
            String autor,
            short puntuacion,
            String comentario,
            LocalDateTime fecha
    ) {}

    public record SemestreVigenteRow(
            Short idSemestre,
            String codigo,
            LocalDate fechaInicio,
            LocalDate fechaFin
    ) {}

    public record AlumnoMatriculaRow(
            Long idUsuario,
            String codigoInstitucional,
            String nombreCompleto,
            String email,
            boolean activo,
            String estadoMatricula,
            LocalDate fechaMatricula
    ) {}
}
