package rw.afriteck.pms.web.stock;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import rw.afriteck.pms.web.support.UiUser;

/** Used in {@code @PreAuthorize("@stockDocAccess.canPost(#kind)")}: each document kind needs its own stock permission. */
@Component("stockDocAccess")
@RequiredArgsConstructor
public class StockDocAccess {

    private final UiUser ui;

    public boolean canPost(DocKind kind) {
        return kind != null && ui.has(kind.permission());
    }

    public boolean canPostAny() {
        for (DocKind k : DocKind.values()) {
            if (ui.has(k.permission())) return true;
        }
        return false;
    }
}
