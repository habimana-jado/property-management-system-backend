package rw.afriteck.pms.web.expense;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class BillFormTest {

    private static BillForm.Line line(String description, UUID category, String qty, String price) {
        BillForm.Line l = new BillForm.Line();
        l.setDescription(description);
        l.setCategoryId(category);
        l.setQuantity(qty == null ? null : new BigDecimal(qty));
        l.setUnitPrice(price == null ? null : new BigDecimal(price));
        return l;
    }

    @Test
    void a_new_form_has_empty_rows_that_are_ignored() {
        BillForm form = new BillForm();

        assertThat(form.getLines()).hasSize(BillForm.INITIAL_LINES);
        assertThat(form.startedLines()).isEmpty();
    }

    @Test
    void a_row_counts_once_a_description_or_a_price_is_typed() {
        BillForm form = new BillForm();
        form.getLines().set(0, line("Chickens", null, "1", null));
        form.getLines().set(1, line(null, null, "1", "500"));

        assertThat(form.startedLines()).hasSize(2);
    }

    @Test
    void a_started_row_must_be_complete() {
        UUID category = UUID.randomUUID();

        assertThat(line("Chickens", category, "10", "4500").complete()).isTrue();
        assertThat(line("Chickens", null, "10", "4500").complete()).isFalse();       // no category
        assertThat(line("Chickens", category, "0", "4500").complete()).isFalse();    // zero quantity
        assertThat(line("Chickens", category, "10", null).complete()).isFalse();     // no price
        assertThat(line("  ", category, "10", "4500").complete()).isFalse();         // blank description
        assertThat(line("Gift", category, "1", "0").complete()).isTrue();            // a free item is allowed
    }
}
