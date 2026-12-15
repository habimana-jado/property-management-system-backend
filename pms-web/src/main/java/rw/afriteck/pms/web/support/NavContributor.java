package rw.afriteck.pms.web.support;

import java.util.List;

/** Each feature package contributes its own menu entries; the registry assembles them. */
public interface NavContributor {
    String module();                         // admin, restaurant, pos, credit, expense, stock
    List<NavSectionDef> sections();
    default int order() { return 100; }
}
