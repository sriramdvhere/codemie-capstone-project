package com.sriram.my.todo.app.model;

import java.util.List;

public class BulkOperationRequest {
    private List<Long> ids;

    public BulkOperationRequest() {}

    public BulkOperationRequest(List<Long> ids) {
        this.ids = ids;
    }

    public List<Long> getIds() {
        return ids;
    }

    public void setIds(List<Long> ids) {
        this.ids = ids;
    }
}
