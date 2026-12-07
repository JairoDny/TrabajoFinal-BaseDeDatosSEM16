package pe.edu.canchas.reserva;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class MantenimientoReservasJob {

    private static final Logger log = LoggerFactory.getLogger(MantenimientoReservasJob.class);

    private final JdbcClient jdbc;

    public MantenimientoReservasJob(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void alIniciar() {
        ejecutarMantenimiento();
    }

    @Scheduled(fixedRate = 60_000, initialDelay = 60_000)
    public void cadaMinuto() {
        ejecutarMantenimiento();
    }

    public void ejecutarMantenimiento() {
        try {
            jdbc.sql("SELECT fn_actualizar_estados_reservas()")
                    .query((rs, rowNum) -> Boolean.TRUE)
                    .single();
        } catch (Exception ex) {
            log.warn("No se pudo ejecutar fn_actualizar_estados_reservas(): {}", ex.getMessage());
        }
    }
}
