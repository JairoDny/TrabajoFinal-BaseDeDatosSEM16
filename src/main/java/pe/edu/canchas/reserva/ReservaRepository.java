package pe.edu.canchas.reserva;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

@Repository
public class ReservaRepository {

    private final JdbcClient jdbc;

    public ReservaRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public LocalDate obtenerFechaSugerida() {
        return jdbc.sql("SELECT (fn_ahora_lima()::date + 2)")
                .query(LocalDate.class)
                .single();
    }

    public List<TipoCanchaDto> listarTiposCancha() {
        String sql = """
                SELECT id_tipo_cancha, nombre, descripcion, tarifa_hora, min_participantes, max_participantes
                FROM tipo_cancha
                ORDER BY id_tipo_cancha
                """;
        return jdbc.sql(sql).query(TipoCanchaDto.class).list();
    }

    public List<CanchaDisponibleDto> listarCanchasDisponibles() {
        String sql = """
                SELECT c.id_cancha, tc.id_tipo_cancha, tc.nombre AS tipo_nombre,
                       c.nombre, c.ubicacion, tc.tarifa_hora, tc.min_participantes, tc.max_participantes
                FROM cancha c
                JOIN tipo_cancha tc ON tc.id_tipo_cancha = c.id_tipo_cancha
                WHERE c.estado = 'DISPONIBLE'
                ORDER BY tc.id_tipo_cancha, c.id_cancha
                """;
        return jdbc.sql(sql).query(CanchaDisponibleDto.class).list();
    }

    public List<HorarioOcupadoDto> listarHorariosOcupados(Integer idCancha, LocalDate fecha) {
        String sql = """
                SELECT to_char(hora_inicio, 'HH24:MI') AS hora_inicio,
                       to_char(hora_fin, 'HH24:MI')    AS hora_fin,
                       estado
                FROM reserva
                WHERE id_cancha = :idCancha
                  AND fecha = :fecha
                  AND estado IN ('BORRADOR', 'PENDIENTE_PAGO', 'CONFIRMADA')
                  AND (estado = 'CONFIRMADA' OR vence_en > fn_ahora_lima())
                ORDER BY hora_inicio
                """;
        return jdbc.sql(sql)
                .param("idCancha", idCancha)
                .param("fecha", fecha)
                .query(HorarioOcupadoDto.class)
                .list();
    }

    public Long crearBorrador(Long idUsuario, Integer idCancha, LocalDate fecha, LocalTime horaInicio, LocalTime horaFin) {
        String sql = """
                INSERT INTO reserva (id_usuario, id_cancha, fecha, hora_inicio, hora_fin)
                VALUES (:idUsuario, :idCancha, :fecha, :horaInicio, :horaFin)
                RETURNING id_reserva
                """;
        return jdbc.sql(sql)
                .param("idUsuario", idUsuario)
                .param("idCancha", idCancha)
                .param("fecha", fecha)
                .param("horaInicio", horaInicio)
                .param("horaFin", horaFin)
                .query(Long.class)
                .single();
    }

    public Optional<ReservaDetalleDto> buscarDetallePorId(Long idReserva) {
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

    public boolean esParticipante(Long idReserva, Long idUsuario) {
        Integer count = jdbc.sql("SELECT COUNT(*) FROM cuota WHERE id_reserva = :idReserva AND id_usuario = :idUsuario")
                .param("idReserva", idReserva)
                .param("idUsuario", idUsuario)
                .query(Integer.class)
                .single();
        return count != null && count > 0;
    }

    public List<MisReservasRow> listarPorParticipante(Long idUsuario) {
        String sql = """
                SELECT v.id_reserva, v.fecha, v.hora_inicio, v.hora_fin, v.cancha, v.tipo_cancha,
                       v.organizador, v.monto_total, v.estado, v.vence_en,
                       c.es_organizador, c.monto AS mi_cuota, c.estado AS estado_mi_cuota
                FROM vw_reserva_detalle v
                JOIN cuota c ON c.id_reserva = v.id_reserva
                WHERE c.id_usuario = :idUsuario
                ORDER BY v.fecha DESC, v.hora_inicio DESC, v.id_reserva DESC
                """;
        return jdbc.sql(sql)
                .param("idUsuario", idUsuario)
                .query(MisReservasRow.class)
                .list();
    }

    public void enviarCuotas(Long idReserva) {
        jdbc.sql("SELECT fn_enviar_cuotas(:idReserva)")
                .param("idReserva", idReserva)
                .query((rs, rowNum) -> Boolean.TRUE)
                .single();
    }

    public CuotaPreviewDto calcularVistaPreviaCuota(BigDecimal montoTotal, int cantidadParticipantes) {
        String sql = """
                SELECT base AS cuota_invitado,
                       (:total - base * (:n - 1)) AS cuota_organizador
                FROM (
                    SELECT TRUNC(CAST(:total AS numeric) / CAST(:n AS int) / 0.10) * 0.10 AS base
                ) t
                """;
        return jdbc.sql(sql)
                .param("total", montoTotal)
                .param("n", cantidadParticipantes)
                .query(CuotaPreviewDto.class)
                .single();
    }

    public record MisReservasRow(
            Long idReserva,
            LocalDate fecha,
            LocalTime horaInicio,
            LocalTime horaFin,
            String cancha,
            String tipoCancha,
            String organizador,
            BigDecimal montoTotal,
            String estado,
            java.time.LocalDateTime venceEn,
            boolean esOrganizador,
            BigDecimal miCuota,
            String estadoMiCuota
    ) {
    }
}
