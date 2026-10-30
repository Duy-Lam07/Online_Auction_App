package com.auction.models;

import java.util.Objects;
import java.util.UUID;

public abstract class Entity {

    // Mã định danh của Entity
    // Sau khi gán thì không thể thay đổi
    private final String id;

    protected Entity() {
        this.id = UUID.randomUUID().toString(); // tạo mới -> tự sinh id
    }

    protected Entity(String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("id không được null hoặc rỗng.");
        }
        this.id = id;
    }

    public String getId() {
        return id;
    }
}