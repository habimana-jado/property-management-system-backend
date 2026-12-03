package rw.afriteck.pms.expense.dtos;

import rw.afriteck.pms.common.enums.ERecordStatus;

import java.util.UUID;

public record VendorResponse(UUID id, String name, String phone, String email, String tinNumber,
                             String address, String notes, ERecordStatus status) {}
