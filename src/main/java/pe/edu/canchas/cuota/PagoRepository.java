package pe.edu.canchas.cuota;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public class PagoRepository {

    private final JdbcClient jdbc;

    public PagoRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<MedioPagoDto> listarMediosPagoActivos() {
        String sql = """
                SELECT id_medio_pago, nombre, descripcion
                FROM medio_pago
                WHERE activo = TRUE
                ORDER BY id_medio_pago
                """;
        return jdbc.sql(sql).query(MedioPagoDto.class).list();
    }

    public List<MiCuotaDto> listarMisCuotas(Long idUsuario) {
        String sql = """
                SELECT cd.id_cuota, cd.id_reserva, r.cancha, r.tipo_cancha,
                       r.fecha, r.hora_inicio, r.hora_fin, r.organizador,
                       cd.es_organizador, cd.monto, cd.estado_cuota, r.estado AS estado_reserva,
                       r.vence_en, cd.fecha_pago, cd.medio_pago, cd.numero_operacion, cd.pagado_por
                FROM vw_cuota_detalle cd
                JOIN vw_reserva_detalle r ON r.id_reserva = cd.id_reserva
                WHERE cd.id_usuario = :idUsuario
                  AND r.estado <> 'BORRADOR'
                ORDER BY (cd.estado_cuota = 'PENDIENTE' AND r.estado = 'PENDIENTE_PAGO') DESC,
                         r.fecha DESC, r.hora_inicio DESC, cd.id_cuota DESC
                """;
        return jdbc.sql(sql)
                .param("idUsuario", idUsuario)
                .query(MiCuotaDto.class)
                .list();
    }

    public Optional<Long> obtenerIdUsuarioDeCuota(Long idCuota) {
        return jdbc.sql("SELECT id_usuario FROM cuota WHERE id_cuota = :idCuota")
                .param("idCuota", idCuota)
                .query(Long.class)
                .optional();
    }

    public void registrarPago(Long idCuota, Long idUsuarioPagador, Short idMedioPago, String numeroOperacion) {
        String sql = """
                INSERT INTO pago (id_cuota, id_usuario_pagador, id_medio_pago, numero_operacion)
                VALUES (:idCuota, :idUsuarioPagador, :idMedioPago, :numeroOperacion)
                """;
        jdbc.sql(sql)
                .param("idCuota", idCuota)
                .param("idUsuarioPagador", idUsuarioPagador)
                .param("idMedioPago", idMedioPago)
                .param("numeroOperacion", numeroOperacion)
                .update();
    }

    public BigDecimal pagarRestante(Long idReserva, Long idOrganizador, Short idMedioPago, String numeroOperacion) {
        String sql = "SELECT fn_pagar_restante(:idReserva, :idOrganizador, CAST(:idMedioPago AS smallint), :numeroOperacion)";
        return jdbc.sql(sql)
                .param("idReserva", idReserva)
                .param("idOrganizador", idOrganizador)
                .param("idMedioPago", idMedioPago)
                .param("numeroOperacion", numeroOperacion)
                .query(BigDecimal.class)
                .single();
    }

    public void cancelarReserva(Long idReserva, String motivo) {
        String sql = "SELECT fn_cancelar_reserva(:idReserva, 'CANCELADA', :motivo)";
        jdbc.sql(sql)
                .param("idReserva", idReserva)
                .param("motivo", motivo)
                .query((rs, rowNum) -> Boolean.TRUE)
                .single();
    }
}
