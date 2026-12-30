package rw.afriteck.pms.web.support;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import rw.afriteck.pms.common.exception.AuthenticationRequiredException;
import rw.afriteck.pms.common.exception.BusinessException;
import rw.afriteck.pms.common.exception.ForbiddenException;
import rw.afriteck.pms.common.exception.ResourceNotFoundException;

/**
 * HTML errors for the browser UI. pms-common's GlobalExceptionHandler is a global @RestControllerAdvice that
 * answers with JSON, so this advice must outrank it (HIGHEST_PRECEDENCE); basePackages keeps it off the REST API.
 */
@Slf4j
@ControllerAdvice(basePackages = "rw.afriteck.pms.web")
@Order(Ordered.HIGHEST_PRECEDENCE)
public class WebExceptionHandler {

    private final org.springframework.context.MessageSource messageSource;

    public WebExceptionHandler(org.springframework.context.MessageSource messageSource) {
        this.messageSource = messageSource;
    }

    /** The rule message in the user's language when the code has a translation, the service's own text otherwise. */
    private String translated(Exception e) {
        if (e instanceof BusinessException be && be.getErrorCode() != null) {
            return messageSource.getMessage("error." + be.getErrorCode(), null, e.getMessage(),
                    org.springframework.context.i18n.LocaleContextHolder.getLocale());
        }
        return e.getMessage();
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    String notFound(ResourceNotFoundException e, HttpServletResponse res, Model model) {
        res.setStatus(404);
        model.addAttribute("message", e.getMessage());
        return "error/404";
    }

    @ExceptionHandler({ForbiddenException.class, AccessDeniedException.class})
    String forbidden(Exception e, HttpServletRequest req, HttpServletResponse res, Model model) {
        log.warn("Forbidden: {} {} ({}: {})", req.getMethod(), req.getRequestURI(), e.getClass().getSimpleName(), e.getMessage());
        model.addAttribute("message", translated(e));
        if (Htmx.isRequest(req)) {                        // htmx ignores a 403 body, so show the reason as a toast
            res.setHeader("HX-Retarget", "#toast-area");
            res.setHeader("HX-Reswap", "beforeend");
            return "fragments/toast :: error";
        }
        res.setStatus(403);
        return "error/403";
    }

    @ExceptionHandler(AuthenticationRequiredException.class)
    String signedOut() {
        return "redirect:/login";
    }

    /** The closest handler wins, so NotFound stays above. Rule violations show as a toast (htmx) or an error page. */
    @ExceptionHandler(BusinessException.class)
    String business(BusinessException e, HttpServletRequest req, HttpServletResponse res, Model model) {
        log.info("Rule violation: {} {} ({})", req.getMethod(), req.getRequestURI(), e.getMessage());
        model.addAttribute("message", translated(e));
        if (Htmx.isRequest(req)) {
            res.setHeader("HX-Retarget", "#toast-area");
            res.setHeader("HX-Reswap", "beforeend");
            return "fragments/toast :: error";
        }
        res.setStatus(422);
        return "error/business";
    }
}
