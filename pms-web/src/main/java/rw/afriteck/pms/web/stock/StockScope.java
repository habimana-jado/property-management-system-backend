package rw.afriteck.pms.web.stock;

import rw.afriteck.pms.property.dtos.HotelBranchResponse;

import java.util.List;

/** Which branch the stock pages work on for this request: locked to the token's branch, or picked by a hotel-wide account. */
public record StockScope(List<HotelBranchResponse> branches, boolean branchLocked, HotelBranchResponse branch) {
    public boolean hasBranch() { return branch != null; }
}
