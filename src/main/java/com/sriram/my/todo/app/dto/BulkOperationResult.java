package com.sriram.my.todo.app.dto;

import java.util.List;

/**
 * KAN-88: Response body for bulk operations.
 * Reports how many items were processed and which IDs were not found.
 */
public class BulkOperationResult {

    private int processedCount;
    private List<Long> notFoundIds;

    public BulkOperationResult(int processedCount, List<Long> notFoundIds) {
        this.processedCount = processedCount;
        this.notFoundIds = notFoundIds;
    }

    public int getProcessedCount() {
        return processedCount;
    }

    public void setProcessedCount(int processedCount) {
        this.processedCount = processedCount;
    }

    public List<Long> getNotFoundIds() {
        return notFoundIds;
    }

    public void setNotFoundIds(List<Long> notFoundIds) {
        this.notFoundIds = notFoundIds;
    }
}
