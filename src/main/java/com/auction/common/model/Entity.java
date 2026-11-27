package com.auction.common.model;

import java.util.UUID;
import java.util.Objects;

public abstract class Entity {
    private final String id;
    protected Entity(){
        this.id=UUID.randomUUID().toString();
    }
    protected Entity(String id){
        if(id == null || id.isBlank()){
            throw new IllegalArgumentException("id không được null hoặc rỗng");
        }
        this.id=id;
    }
    public String getId(){
        return id;
    }
}
