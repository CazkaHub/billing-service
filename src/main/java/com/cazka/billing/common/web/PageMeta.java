package com.cazka.billing.common.web;

public class PageMeta {

    private final int page;
    private final int limit;
    private final long totalItems;
    private final int totalPages;

    public PageMeta(int page, int limit, long totalItems, int totalPages) {
        this.page = page;
        this.limit = limit;
        this.totalItems = totalItems;
        this.totalPages = totalPages;
    }

    public int getPage() {
        return page;
    }

    public int getLimit() {
        return limit;
    }

    public long getTotalItems() {
        return totalItems;
    }

    public int getTotalPages() {
        return totalPages;
    }
}
