package pe.edu.canchas.reserva;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public class NuevaReservaForm {

    private Short idTipoCancha;

    @NotNull(message = "Selecciona una cancha")
    private Integer idCancha;

    @NotNull(message = "Selecciona una fecha")
    private LocalDate fecha;

    @NotNull(message = "Selecciona la hora de inicio")
    @Min(value = 7, message = "La hora mínima de inicio es 07:00")
    @Max(value = 22, message = "La hora máxima de inicio es 22:00")
    private Integer horaInicio = 18;

    @NotNull(message = "Selecciona la cantidad de horas")
    @Min(value = 1, message = "Mínimo 1 hora")
    @Max(value = 16, message = "Máximo 16 horas")
    private Integer horas = 1;

    public Short getIdTipoCancha() {
        return idTipoCancha;
    }

    public void setIdTipoCancha(Short idTipoCancha) {
        this.idTipoCancha = idTipoCancha;
    }

    public Integer getIdCancha() {
        return idCancha;
    }

    public void setIdCancha(Integer idCancha) {
        this.idCancha = idCancha;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public void setFecha(LocalDate fecha) {
        this.fecha = fecha;
    }

    public Integer getHoraInicio() {
        return horaInicio;
    }

    public void setHoraInicio(Integer horaInicio) {
        this.horaInicio = horaInicio;
    }

    public Integer getHoras() {
        return horas;
    }

    public void setHoras(Integer horas) {
        this.horas = horas;
    }
}
