package com.sriram.my.todo.app.model;

import java.util.List;

public class BulkOperationResult {
    private List<Long> requestedIds;
    private List<Long> processedIds;
    private List<Long> notFoundIds;
    private int processedCount;

    public BulkOperationResult() {}

    public BulkOperationResult(List<Long> requestedIds, List<Long> processedIds, List<Long> notFoundIds) {
        this.requestedIds = requestedIds;
        this.processedIds = processedIds;
        this.notFoundIds = notFoundIds;
        this.processedCount = processedIds != null ? processedIds.size() : 0;
    }

    public List<Long> getRequestedIds() {
        return requestedIds;
    }

    public void setRequestedIds(List<Long> requestedIds) {
        this.requestedIds = requestedIds;
    }

    public List<Long> getProcessedIds() {
        return processedIds;
    }

    public void setProcessedIds(List<Long> processedIds) {
        this.processedIds = processedIds;
    }

    public List<Long> getNotFoundIds() {
        return notFoundIds;
    }

    public void setNotFoundIds(List<Long> notFoundIds) {
        this.notFoundIds = notFoundIds;
    }

    public int getProcessedCount() {
        return processedCount;
    }

    public void setProcessedCount(int processedCount) {
        this.processedCount = processedCount;
    }
}
