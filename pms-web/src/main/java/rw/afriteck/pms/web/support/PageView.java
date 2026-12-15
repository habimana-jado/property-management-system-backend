package rw.afriteck.pms.web.support;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

/** What the list templates read. Built from Spring Data's Page, which is what the PMS services return. */
public record PageView<T>(List<T> content, int page, int size, long totalElements, int totalPages,
                          long from, long to, List<Integer> pages) {

    public static <S, T> PageView<T> of(Page<S> p, Function<? super S, ? extends T> mapper) {
        List<T> rows = p.getContent().stream().<T>map(mapper).toList();
        long from = p.getTotalElements() == 0 ? 0 : (long) p.getNumber() * p.getSize() + 1;
        long to = (long) p.getNumber() * p.getSize() + rows.size();
        return new PageView<>(rows, p.getNumber(), p.getSize(), p.getTotalElements(), p.getTotalPages(),
                from, to, Pager.window(p.getNumber(), p.getTotalPages()));
    }

    public boolean hasPrevious() { return page > 0; }

    public boolean hasNext()     { return page + 1 < totalPages; }
}
