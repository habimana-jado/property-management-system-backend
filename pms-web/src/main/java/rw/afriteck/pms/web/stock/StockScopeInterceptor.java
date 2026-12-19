package rw.afriteck.pms.web.stock;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import rw.afriteck.pms.auth.security.StaffPrincipal;
import rw.afriteck.pms.property.dtos.HotelBranchResponse;
import rw.afriteck.pms.property.service.HotelBranchService;
import rw.afriteck.pms.stock.api.StockBranchSelection;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Resolves the branch for every /stock/** request and hands it to the stock services.
 * <ul>
 *   <li>Branch-bound account: locked to its token's branch (the picker is hidden).</li>
 *   <li>Hotel-wide account: the branch comes from the {@code branchId} request parameter, else from the session,
 *       else automatically when the hotel has exactly one active branch. Only active branches of the hotel
 *       are accepted. The choice is remembered in the session, so forms and redirects need no branch field.</li>
 * </ul>
 * The request attribute {@value #ATTR} holds the {@link StockScope}; the selection is cleared when the request ends.
 * Note: the choice is per session, so two browser tabs on different branches share it (the last pick wins).
 */
@Component
@RequiredArgsConstructor
class StockScopeInterceptor implements HandlerInterceptor {

    static final String ATTR = "stockScope";
    private static final String SESSION_KEY = "pms.stock.branchId";

    private final HotelBranchService branches;

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof StaffPrincipal me)) {
            return true;
        }
        List<HotelBranchResponse> all = branches.findByHotelAndActive(me.hotelId(), PageRequest.of(0, 100)).getContent()
                .stream().sorted(Comparator.comparing(HotelBranchResponse::name, String.CASE_INSENSITIVE_ORDER)).toList();

        if (me.hotelBranchId() != null) {
            req.setAttribute(ATTR, new StockScope(all, true, byId(all, me.hotelBranchId())));
            return true;                                   // the token's branch is used by the services
        }

        HttpSession session = req.getSession();
        UUID wanted = parse(req.getParameter("branchId"));
        if (wanted == null && session.getAttribute(SESSION_KEY) instanceof String s) {
            wanted = parse(s);
        }
        HotelBranchResponse branch = wanted == null ? null : byId(all, wanted);
        if (branch == null && all.size() == 1) {
            branch = all.getFirst();
        }
        if (branch == null) {
            session.removeAttribute(SESSION_KEY);
        } else {
            session.setAttribute(SESSION_KEY, branch.id().toString());
            StockBranchSelection.select(branch.id());
        }
        req.setAttribute(ATTR, new StockScope(all, false, branch));
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest req, HttpServletResponse res, Object handler, Exception ex) {
        StockBranchSelection.clear();
    }

    private static HotelBranchResponse byId(List<HotelBranchResponse> all, UUID id) {
        return all.stream().filter(b -> b.id().equals(id)).findFirst().orElse(null);
    }

    private static UUID parse(String s) {
        try {
            return s == null || s.isBlank() ? null : UUID.fromString(s.trim());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
