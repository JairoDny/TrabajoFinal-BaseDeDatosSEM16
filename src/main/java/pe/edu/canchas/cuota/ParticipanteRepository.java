package pe.edu.canchas.cuota;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import pe.edu.canchas.reserva.ParticipanteBusquedaDto;

import java.util.List;
import java.util.Optional;

@Repository
public class ParticipanteRepository {

    private final JdbcClient jdbc;

    public ParticipanteRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<CuotaDetalleDto> listarCuotasPorReserva(Long idReserva) {
        String sql = """
                SELECT id_cuota, id_reserva, id_usuario, participante, email, es_organizador,
                       monto, estado_cuota, fecha_pago, medio_pago, numero_operacion, pagado_por
                FROM vw_cuota_detalle
                WHERE id_reserva = :idReserva
                ORDER BY es_organizador DESC, participante
                """;
        return jdbc.sql(sql)
                .param("idReserva", idReserva)
                .query(CuotaDetalleDto.class)
                .list();
    }

    public Optional<ResumenPagosDto> obtenerResumenPagos(Long idReserva) {
        String sql = """
                SELECT id_reserva, estado, monto_total, vence_en, participantes,
                       cuotas_pagadas, cuotas_pendientes, recaudado, por_recaudar, reembolso_pendiente
                FROM vw_resumen_pagos
                WHERE id_reserva = :idReserva
                """;
        return jdbc.sql(sql)
                .param("idReserva", idReserva)
                .query(ResumenPagosDto.class)
                .optional();
    }

    public List<ParticipanteBusquedaDto> buscarJugadores(Long idReserva, String query) {
        String q = query == null ? "" : query.trim();
        String sql = """
                SELECT u.id_usuario,
                       u.nombres || ' ' || u.apellidos AS nombre_completo,
                       u.email,
                       tu.nombre AS rol,
                       NULL::date AS ultima_vez
                FROM usuario u
                JOIN tipo_usuario tu ON tu.id_tipo_usuario = u.id_tipo_usuario
                WHERE u.activo = TRUE
                  AND tu.nombre <> 'ADMINISTRADOR'
                  AND NOT EXISTS (
                      SELECT 1 FROM cuota c WHERE c.id_reserva = :idReserva AND c.id_usuario = u.id_usuario
                  )
                  AND (
                      LOWER(u.email) = LOWER(:q)
                      OR LOWER(u.nombres || ' ' || u.apellidos) LIKE LOWER('%' || :q || '%')
                  )
                ORDER BY (LOWER(u.email) = LOWER(:q)) DESC, u.apellidos, u.nombres
                LIMIT 10
                """;
        return jdbc.sql(sql)
                .param("idReserva", idReserva)
                .param("q", q)
                .query(ParticipanteBusquedaDto.class)
                .list();
    }

    public List<ParticipanteBusquedaDto> listarContactosRecientes(Long idOrganizador, Long idReserva) {
        String sql = """
                SELECT u.id_usuario,
                       u.nombres || ' ' || u.apellidos AS nombre_completo,
                       u.email,
                       tu.nombre AS rol,
                       ct.ultima_vez
                FROM contacto ct
                JOIN usuario u ON u.id_usuario = ct.id_contacto
                JOIN tipo_usuario tu ON tu.id_tipo_usuario = u.id_tipo_usuario
                WHERE ct.id_usuario = :idOrganizador
                  AND u.activo = TRUE
                  AND tu.nombre <> 'ADMINISTRADOR'
                  AND NOT EXISTS (
                      SELECT 1 FROM cuota c WHERE c.id_reserva = :idReserva AND c.id_usuario = u.id_usuario
                  )
                ORDER BY ct.ultima_vez DESC, u.apellidos, u.nombres
                """;
        return jdbc.sql(sql)
                .param("idOrganizador", idOrganizador)
                .param("idReserva", idReserva)
                .query(ParticipanteBusquedaDto.class)
                .list();
    }

    public void agregarParticipante(Long idReserva, Long idUsuario) {
        jdbc.sql("INSERT INTO cuota (id_reserva, id_usuario) VALUES (:idReserva, :idUsuario)")
                .param("idReserva", idReserva)
                .param("idUsuario", idUsuario)
                .update();
    }

    public void quitarParticipante(Long idReserva, Long idUsuario) {
        jdbc.sql("DELETE FROM cuota WHERE id_reserva = :idReserva AND id_usuario = :idUsuario")
                .param("idReserva", idReserva)
                .param("idUsuario", idUsuario)
                .update();
    }
}
