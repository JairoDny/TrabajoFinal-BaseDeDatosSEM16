package pe.edu.canchas.usuario;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

@Repository
public class InicioRepository {

    private final JdbcClient jdbc;

    public InicioRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public boolean tieneMatriculaVigente(Long idUsuario) {
        Integer count = jdbc.sql("""
                SELECT COUNT(*)
                FROM matricula m
                JOIN semestre s ON s.id_semestre = m.id_semestre
                WHERE m.id_usuario = :idUsuario
                  AND m.estado = 'ACTIVA'
                  AND fn_ahora_lima()::date BETWEEN s.fecha_inicio AND s.fecha_fin
                """)
                .param("idUsuario", idUsuario)
                .query(Integer.class)
                .single();
        return count != null && count > 0;
    }

    public List<ReservaResumenRow> listarProximasReservas(Long idUsuario) {
        String sql = """
                SELECT v.id_reserva, v.cancha, v.tipo_cancha, v.fecha, v.hora_inicio, v.hora_fin,
                       v.estado, v.vence_en, c.es_organizador, c.monto AS mi_cuota, c.estado AS estado_cuota
                FROM vw_reserva_detalle v
                JOIN cuota c ON c.id_reserva = v.id_reserva
                WHERE c.id_usuario = :idUsuario
                  AND v.estado IN ('BORRADOR', 'PENDIENTE_PAGO', 'CONFIRMADA')
                ORDER BY v.fecha ASC, v.hora_inicio ASC
                LIMIT 5
                """;
        return jdbc.sql(sql)
                .param("idUsuario", idUsuario)
                .query(ReservaResumenRow.class)
                .list();
    }

    public List<HistorialRow> listarUltimas5Historial(Long idUsuario) {
        String sql = """
                SELECT v.id_reserva, v.cancha, v.tipo_cancha, v.fecha, v.hora_inicio, v.hora_fin,
                       v.estado, c.estado AS estado_cuota, rs.puntuacion AS mi_puntuacion
                FROM vw_reserva_detalle v
                JOIN cuota c ON c.id_reserva = v.id_reserva
                LEFT JOIN resena rs ON rs.id_reserva = v.id_reserva AND rs.id_usuario = :idUsuario
                WHERE c.id_usuario = :idUsuario
                  AND v.estado IN ('FINALIZADA', 'CANCELADA', 'EXPIRADA')
                ORDER BY v.fecha DESC, v.hora_inicio DESC, v.id_reserva DESC
                LIMIT 5
                """;
        return jdbc.sql(sql)
                .param("idUsuario", idUsuario)
                .query(HistorialRow.class)
                .list();
    }

    public record ReservaResumenRow(
            Long idReserva,
            String cancha,
            String tipoCancha,
            LocalDate fecha,
            LocalTime horaInicio,
            LocalTime horaFin,
            String estado,
            LocalDateTime venceEn,
            boolean esOrganizador,
            BigDecimal miCuota,
            String estadoCuota
    ) {
    }

    public record HistorialRow(
            Long idReserva,
            String cancha,
            String tipoCancha,
            LocalDate fecha,
            LocalTime horaInicio,
            LocalTime horaFin,
            String estado,
            String estadoCuota,
            Short miPuntuacion
    ) {
    }
}
