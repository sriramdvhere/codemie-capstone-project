package com.sriram.my.todo.app.dto;

import java.util.List;

/**
 * KAN-88: Request body for bulk operations (complete / delete).
 * Contains the list of Todo IDs to process.
 */
public class BulkIdsRequest {

    private List<Long> ids;

    public List<Long> getIds() {
        return ids;
    }

    public void setIds(List<Long> ids) {
        this.ids = ids;
    }
}
