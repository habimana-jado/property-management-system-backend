package rw.afriteck.pms.web.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import rw.afriteck.pms.auth.dtos.ChangePasswordRequest;
import rw.afriteck.pms.auth.dtos.LoginResponse;
import rw.afriteck.pms.auth.security.JwtTokenProvider;
import rw.afriteck.pms.auth.security.StaffPrincipal;
import rw.afriteck.pms.auth.service.AuthService;
import rw.afriteck.pms.common.exception.BusinessRuleViolationException;
import rw.afriteck.pms.web.support.Flash;

/**
 * Self-service password change. This is also the only page a "must change password" session may use.
 * Staff never reset their own forgotten password here: a hotel admin issues a temporary one (decision D7).
 */
@Controller
@RequestMapping("/password")
@RequiredArgsConstructor
public class PasswordController {

    private final AuthService authService;
    private final JwtTokenProvider tokens;
    private final SecurityContextRepository contextRepository = new HttpSessionSecurityContextRepository();

    @GetMapping("/change")
    String form(Model model, Authentication authentication) {
        model.addAttribute("form", new PasswordChangeForm());
        model.addAttribute("forced", isForced(authentication));
        return "password/change";
    }

    @PostMapping("/change")
    String change(@AuthenticationPrincipal StaffPrincipal me,
                  @Valid @ModelAttribute("form") PasswordChangeForm form, BindingResult result,
                  Authentication authentication, Model model,
                  HttpServletRequest request, HttpServletResponse response, RedirectAttributes redirect) {
        model.addAttribute("forced", isForced(authentication));
        if (!result.hasFieldErrors("newPassword") && !result.hasFieldErrors("confirmPassword")
                && !form.getNewPassword().equals(form.getConfirmPassword())) {
            result.rejectValue("confirmPassword", "password.mismatch", "The two passwords do not match");
        }
        if (result.hasErrors()) {
            return "password/change";
        }
        try {
            LoginResponse fresh = authService.changePassword(
                    me.userId(), new ChangePasswordRequest(form.getCurrentPassword(), form.getNewPassword()));
            // new authorities, "must change" lifted; the old session stays valid but now carries the new grants
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(WebAuthenticationProvider.refreshed(tokens, fresh));
            SecurityContextHolder.setContext(context);
            contextRepository.saveContext(context, request, response);
        } catch (BusinessRuleViolationException e) {         // wrong current password, weak password, unchanged
            model.addAttribute("error", e.getMessage());
            return "password/change";
        }
        redirect.addFlashAttribute("flash", Flash.success("password.changed"));
        return "redirect:/";
    }

    private static boolean isForced(Authentication a) {
        return a != null && a.getAuthorities().stream().anyMatch(g -> "PASSWORD_CHANGE_ONLY".equals(g.getAuthority()));
    }
}
