package rw.afriteck.pms.web.hotel;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import rw.afriteck.pms.property.dtos.CreateHotelRequest;
import rw.afriteck.pms.property.dtos.HotelResponse;
import rw.afriteck.pms.property.security.HotelPermissions;
import rw.afriteck.pms.property.service.HotelService;
import rw.afriteck.pms.web.support.Flash;

/** First screen on the new shell: it exercises login, tenant, permissions, layout, forms and flash messages. */
@Controller
@RequestMapping("/hotel")
@RequiredArgsConstructor
public class HotelProfileController {

    private final HotelService hotels;

    @GetMapping
    @PreAuthorize(HotelPermissions.Has.PROFILE_VIEW)
    String view(Model model) {
        model.addAttribute("hotel", hotels.findCurrent());
        return "hotel/view";
    }

    @GetMapping("/edit")
    @PreAuthorize(HotelPermissions.Has.PROFILE_MANAGE)
    String editForm(Model model) {
        HotelResponse h = hotels.findCurrent();
        HotelProfileForm form = new HotelProfileForm();
        form.setHotelName(h.hotelName());
        form.setEmail(h.email());
        form.setWebsiteUrl(h.websiteUrl());
        form.setSlogan(h.slogan());
        form.setBusinessDayStart(h.businessDayStart());
        model.addAttribute("form", form);
        model.addAttribute("hotel", h);
        return "hotel/edit";
    }

    @PostMapping("/edit")
    @PreAuthorize(HotelPermissions.Has.PROFILE_MANAGE)
    String save(@Valid @ModelAttribute("form") HotelProfileForm form, BindingResult result,
                Model model, RedirectAttributes redirect) {
        HotelResponse current = hotels.findCurrent();
        if (result.hasErrors()) {
            model.addAttribute("hotel", current);
            return "hotel/edit";
        }
        hotels.updateCurrent(new CreateHotelRequest(form.getHotelName(), current.hotelCode(), form.getEmail(),
                form.getWebsiteUrl(), current.logoUrl(), form.getSlogan()));
        hotels.updateBusinessDayStart(form.getBusinessDayStart());
        redirect.addFlashAttribute("flash", Flash.success("common.saved"));
        return "redirect:/hotel";
    }
}
