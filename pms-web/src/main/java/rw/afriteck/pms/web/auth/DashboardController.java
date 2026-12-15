package rw.afriteck.pms.web.auth;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import rw.afriteck.pms.web.support.NavRegistry;

@Controller
@RequiredArgsConstructor
public class DashboardController {

    private final NavRegistry navRegistry;

    /** One module available: go straight in. Otherwise the launcher (sidebar collapsed). */
    @GetMapping("/")
    String home(Model model) {
        var landing = navRegistry.landing();
        if (landing.isPresent()) {
            return "redirect:" + landing.get();
        }
        model.addAttribute("launcher", true);
        return "dashboard/modules";
    }
}
