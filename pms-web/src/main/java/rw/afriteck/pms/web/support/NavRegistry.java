package rw.afriteck.pms.web.support;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Builds the launcher tiles and the sidebar for a request path, filtered by the user's permissions.
 * Hiding a link is only convenience: the controller's @PreAuthorize is what actually protects the page.
 */
@Component("navRegistry")
public class NavRegistry {

    private record ModuleDef(String key, String icon) {}

    private record Match(String module, NavItemDef item) {}

    // launcher order
    private static final List<ModuleDef> MODULES = List.of(
            new ModuleDef("restaurant", "zmdi zmdi-cutlery"),
            new ModuleDef("pos", "zmdi zmdi-shopping-cart"),
            new ModuleDef("credit", "zmdi zmdi-card"),
            new ModuleDef("expense", "zmdi zmdi-receipt"),
            new ModuleDef("stock", "zmdi zmdi-storage"),
            new ModuleDef("admin", "zmdi zmdi-settings"));

    private final UiUser user;
    private final Map<String, List<NavSectionDef>> sectionsByModule = new HashMap<>();

    public NavRegistry(ObjectProvider<NavContributor> contributors, UiUser user) {
        this.user = user;
        contributors.stream()
                .sorted(Comparator.comparingInt(NavContributor::order))
                .forEach(c -> sectionsByModule.computeIfAbsent(c.module(), k -> new ArrayList<>()).addAll(c.sections()));
    }

    /** Navigation for a request path; empty when nobody is signed in. */
    public Optional<NavView> view(String path) {
        if (!user.signedIn()) return Optional.empty();

        List<NavModuleView> tiles = new ArrayList<>();
        for (ModuleDef m : MODULES) {
            List<NavItemDef> visible = visibleItems(m.key());
            if (!visible.isEmpty()) tiles.add(tile(m, visible.get(0).url()));
        }

        NavModuleView current = null;
        List<NavSectionView> sections = List.of();
        Match match = match(path);
        if (match != null) {
            ModuleDef m = MODULES.stream().filter(d -> d.key().equals(match.module())).findFirst().orElseThrow();
            List<NavItemDef> visible = visibleItems(m.key());
            current = tile(m, visible.isEmpty() ? "/" : visible.get(0).url());
            sections = sectionViews(m.key(), match.item().key());
        }
        return Optional.of(new NavView(tiles, current, sections));
    }

    /** Where "/" should send the user, or empty to show the launcher. */
    public Optional<String> landing() {
        List<NavModuleView> tiles = view("/").map(NavView::modules).orElse(List.of());
        return tiles.size() == 1 ? Optional.of(tiles.get(0).homeUrl()) : Optional.empty();
    }

    // ---------- internals ----------

    private Match match(String path) {                       // longest matching path wins, visible or not
        Match best = null;
        int bestLen = -1;
        for (var e : sectionsByModule.entrySet()) {
            for (NavSectionDef s : e.getValue()) {
                for (NavItemDef it : s.items()) {
                    List<String> candidates = new ArrayList<>();
                    candidates.add(it.url());
                    candidates.addAll(it.prefixes());
                    for (String c : candidates) {
                        boolean hit = path.equals(c) || path.startsWith(c + "/");
                        if (hit && c.length() > bestLen) {
                            best = new Match(e.getKey(), it);
                            bestLen = c.length();
                        }
                    }
                }
            }
        }
        return best;
    }

    private List<NavItemDef> visibleItems(String module) {
        return sectionsByModule.getOrDefault(module, List.of()).stream()
                .flatMap(s -> s.items().stream())
                .filter(this::canSee)
                .toList();
    }

    private List<NavSectionView> sectionViews(String module, String activeKey) {
        List<NavSectionView> out = new ArrayList<>();
        for (NavSectionDef s : sectionsByModule.getOrDefault(module, List.of())) {
            List<NavLink> links = s.items().stream().filter(this::canSee)
                    .map(i -> new NavLink(i.key(), "menu." + i.key(), i.icon(), i.url(), i.key().equals(activeKey)))
                    .toList();
            if (!links.isEmpty()) out.add(new NavSectionView(s.titleKey(), links));
        }
        return out;
    }

    private NavModuleView tile(ModuleDef m, String homeUrl) {
        return new NavModuleView(m.key(), "nav.module." + m.key(), "nav.module." + m.key() + ".desc", m.icon(), homeUrl);
    }

    private boolean canSee(NavItemDef item) {
        return item.anyAuthority().stream().anyMatch(user::has);
    }
}
