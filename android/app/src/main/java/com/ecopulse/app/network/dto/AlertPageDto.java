package com.ecopulse.app.network.dto;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Collections;
import java.util.List;

/** L1 response: the paging envelope of the contract (section 1) with alerts as items. */
public class AlertPageDto {

    @Nullable private List<AlertDto> items;
    private int page;
    private int size;
    private long totalItems;
    private int totalPages;

    @NonNull public List<AlertDto> getItems() { return items == null ? Collections.emptyList() : items; }
    public int getPage() { return page; }
    public int getSize() { return size; }
    public long getTotalItems() { return totalItems; }
    public int getTotalPages() { return totalPages; }
}
