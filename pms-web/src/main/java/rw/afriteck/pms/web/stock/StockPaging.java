package rw.afriteck.pms.web.stock;

import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import rw.afriteck.pms.stock.api.view.PageResult;
import rw.afriteck.pms.web.support.PageView;

import java.util.function.Function;

/** Adapts the stock module's PageResult to the PageView the list templates read. */
final class StockPaging {
    private StockPaging() {}

    static <S, T> PageView<T> view(PageResult<S> r, Function<? super S, ? extends T> mapper) {
        int size = Math.max(1, r.size());
        return PageView.of(new PageImpl<>(r.items(), PageRequest.of(Math.max(0, r.page()), size), r.totalElements()), mapper);
    }
}
