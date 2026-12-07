package pe.edu.canchas.notificacion;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class NotificacionRepository {

    private final JdbcClient jdbc;

    public NotificacionRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public int contarSinLeer(Long idUsuario) {
        Integer count = jdbc.sql("SELECT COUNT(*) FROM notificacion WHERE id_usuario = :idUsuario AND leida = FALSE")
                .param("idUsuario", idUsuario)
                .query(Integer.class)
                .single();
        return count != null ? count : 0;
    }

    public List<NotificacionDto> listarPorUsuario(Long idUsuario) {
        String sql = """
                SELECT id_notificacion, id_reserva, tipo, mensaje, leida, fecha
                FROM notificacion
                WHERE id_usuario = :idUsuario
                ORDER BY leida ASC, fecha DESC, id_notificacion DESC
                """;
        return jdbc.sql(sql)
                .param("idUsuario", idUsuario)
                .query(NotificacionDto.class)
                .list();
    }

    public void marcarLeida(Long idNotificacion, Long idUsuario) {
        jdbc.sql("UPDATE notificacion SET leida = TRUE WHERE id_notificacion = :id AND id_usuario = :idUsuario")
                .param("id", idNotificacion)
                .param("idUsuario", idUsuario)
                .update();
    }

    public void marcarTodasLeidas(Long idUsuario) {
        jdbc.sql("UPDATE notificacion SET leida = TRUE WHERE id_usuario = :idUsuario AND leida = FALSE")
                .param("idUsuario", idUsuario)
                .update();
    }
}
