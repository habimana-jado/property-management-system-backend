package rw.afriteck.pms.web.stock;

import rw.afriteck.pms.stock.api.enums.EDocumentType;
import rw.afriteck.pms.stock.api.enums.EStoreType;
import rw.afriteck.pms.stock.api.enums.ETransferPurpose;
import rw.afriteck.pms.stock.web.security.StockPermissions.Code;

import java.util.Set;

import static rw.afriteck.pms.stock.api.enums.EStoreType.*;

/**
 * Every document a user can post from the UI, with the permission it needs and the store types it may use.
 * The permissions mirror the REST controllers; the store-type rules mirror StockOperationsImpl (the service
 * still enforces them, this only narrows the store lists).
 */
public enum DocKind {
    RECEIPT(Code.RECEIPT_POST, EDocumentType.RECEIPT, null, Set.of(MAIN), Set.of(), true, false, false),
    OPENING_BALANCE(Code.ADJUSTMENT_POST, EDocumentType.OPENING_BALANCE, null, Set.of(MAIN, DEPARTMENT, DAMAGED), Set.of(), false, false, false),
    ADJUSTMENT(Code.ADJUSTMENT_POST, EDocumentType.ADJUSTMENT, null, Set.of(MAIN, DEPARTMENT, DAMAGED), Set.of(), false, true, true),
    WRITE_OFF(Code.WRITE_OFF_POST, EDocumentType.WRITE_OFF, null, Set.of(DAMAGED), Set.of(), false, true, false),
    SUPPLIER_RETURN(Code.RECEIPT_POST, EDocumentType.SUPPLIER_RETURN, null, Set.of(MAIN), Set.of(), false, true, false),
    CUSTOMER_RETURN(Code.CONSUMPTION_POST, EDocumentType.CUSTOMER_RETURN, null, Set.of(MAIN, DEPARTMENT), Set.of(), false, false, false),
    CONSUMPTION(Code.CONSUMPTION_POST, EDocumentType.CONSUMPTION, null, Set.of(MAIN, DEPARTMENT), Set.of(), false, false, false),
    DISTRIBUTION(Code.TRANSFER_POST, null, ETransferPurpose.DISTRIBUTION, Set.of(MAIN), Set.of(DEPARTMENT), false, false, false),
    STORE_RETURN(Code.TRANSFER_POST, null, ETransferPurpose.RETURN, Set.of(DEPARTMENT), Set.of(MAIN), false, false, false),
    DAMAGE_REPORT(Code.DAMAGE_REPORT_POST, null, ETransferPurpose.DAMAGE_REPORT, Set.of(MAIN, DEPARTMENT), Set.of(DAMAGED), false, false, false);

    private final String permission;
    private final EDocumentType documentType;
    private final ETransferPurpose purpose;
    private final Set<EStoreType> fromTypes;
    private final Set<EStoreType> toTypes;
    private final boolean supplier;
    private final boolean noteRequired;
    private final boolean signed;

    DocKind(String permission, EDocumentType documentType, ETransferPurpose purpose, Set<EStoreType> fromTypes,
            Set<EStoreType> toTypes, boolean supplier, boolean noteRequired, boolean signed) {
        this.permission = permission;
        this.documentType = documentType;
        this.purpose = purpose;
        this.fromTypes = fromTypes;
        this.toTypes = toTypes;
        this.supplier = supplier;
        this.noteRequired = noteRequired;
        this.signed = signed;
    }

    public String permission() { return permission; }
    public EDocumentType documentType() { return documentType; }
    public ETransferPurpose purpose() { return purpose; }
    public Set<EStoreType> fromTypes() { return fromTypes; }
    public Set<EStoreType> toTypes() { return toTypes; }
    public boolean isTransfer() { return purpose != null; }
    public boolean isSupplier() { return supplier; }
    public boolean isNoteRequired() { return noteRequired; }
    /** Adjustments take signed quantities (negative removes stock). */
    public boolean isSigned() { return signed; }
    public String getName() { return name(); }
}
