package rw.afriteck.pms.web.restaurant;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.util.List;
import java.util.UUID;

@Getter
@Setter
public class SplitForm {
    @NotNull
    private UUID targetTableId;
    @NotEmpty
    private List<UUID> itemIds;
}
