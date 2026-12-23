package rw.afriteck.pms.stock.internal.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;
import rw.afriteck.pms.stock.api.setup.UnitView;
import rw.afriteck.pms.stock.internal.model.UnitOfMeasure;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface UnitMapper {

    @Mapping(target = "system", expression = "java(unit.getHotelId() == null)")
    UnitView toView(UnitOfMeasure unit);
}