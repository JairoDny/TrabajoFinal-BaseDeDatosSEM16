package pe.edu.canchas.comun;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@ControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(DataAccessException.class)
    public Object handleDataAccess(DataAccessException ex, HttpServletRequest request, RedirectAttributes ra) {
        String mensaje = DbErrorUtil.traducir(ex);
        log.warn("Error de base de datos en {}: {} ({})", request.getRequestURI(), mensaje, ex.getMostSpecificCause().getMessage());
        String referer = request.getHeader("Referer");
        if ("POST".equalsIgnoreCase(request.getMethod()) && referer != null && !referer.isBlank()) {
            ra.addFlashAttribute("error", mensaje);
            return "redirect:" + referer;
        }
        ModelAndView mv = new ModelAndView("error");
        mv.addObject("mensaje", mensaje);
        return mv;
    }

    @ExceptionHandler(ReglaNegocioException.class)
    public Object handleReglaNegocio(ReglaNegocioException ex, HttpServletRequest request, RedirectAttributes ra) {
        String referer = request.getHeader("Referer");
        if ("POST".equalsIgnoreCase(request.getMethod()) && referer != null && !referer.isBlank()) {
            ra.addFlashAttribute("error", ex.getMessage());
            return "redirect:" + referer;
        }
        ModelAndView mv = new ModelAndView("error");
        mv.addObject("mensaje", ex.getMessage());
        return mv;
    }

    @ExceptionHandler(Exception.class)
    public ModelAndView handleGeneral(Exception ex, HttpServletRequest request) {
        log.error("Error inesperado en {}", request.getRequestURI(), ex);
        ModelAndView mv = new ModelAndView("error");
        mv.addObject("mensaje", "Ocurrió un problema inesperado. Por favor vuelve a intentarlo.");
        return mv;
    }
}
