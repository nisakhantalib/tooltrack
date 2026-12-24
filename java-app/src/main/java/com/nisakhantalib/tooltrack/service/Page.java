package com.nisakhantalib.tooltrack.service;

import java.util.List;

/** One page of results, for example work orders 16 to 30 of 47. */
public class Page<T> {
    private final List<T> items;
    private final int page;
    private final int pageSize;
    private final int total;

    public Page(List<T> items, int page, int pageSize, int total) {
        this.items = items; this.page = page; this.pageSize = pageSize; this.total = total;
    }

    public List<T> getItems() { return items; }
    public int getPage() { return page; }
    public int getPageSize() { return pageSize; }
    public int getTotal() { return total; }
    public int getTotalPages() { return Math.max(1, (total + pageSize - 1) / pageSize); }
    public int getFrom() { return total == 0 ? 0 : (page - 1) * pageSize + 1; }
    public int getTo() { return Math.min(total, page * pageSize); }
    public boolean isHasPrevious() { return page > 1; }
    public boolean isHasNext() { return page < getTotalPages(); }
}
