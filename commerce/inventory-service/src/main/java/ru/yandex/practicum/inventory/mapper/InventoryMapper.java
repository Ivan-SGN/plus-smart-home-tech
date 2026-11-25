package ru.yandex.practicum.inventory.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;
import ru.yandex.practicum.inventory.dto.InventoryDto;
import ru.yandex.practicum.inventory.dto.ReserveResponse;
import ru.yandex.practicum.inventory.dto.UpdateInventoryRequest;
import ru.yandex.practicum.inventory.entity.Inventory;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface InventoryMapper {

    InventoryDto mapToInventoryDto(Inventory inventory);

    Inventory mapToInventory(UpdateInventoryRequest request);

    @Mapping(target = "success", constant = "true")
    @Mapping(target = "message", constant = "Товар зарезервирован")
    ReserveResponse mapToReserveResponse(Inventory inventory);
}
