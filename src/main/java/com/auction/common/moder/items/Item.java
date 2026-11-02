package com.auction.common.moder.items;

import com.auction.common.moder.Entity;

public abstract class Item extends Entity{
    private String name;
    private String description;
    private String category;
    private String imagePath;
    private String imageUrl;
    public Item(String name, String description){
        super();
        setName(name);
        this.description = description;
        this.category = "Other";
    }
    public Item(String id, String name, String description){
        super(id);
        setName(name);
        this.description = description;
        this.category = "Other";
    }
    public Item(String id, String name, String description, String category){
        super(id);
        setName(name);
        this.description = description;
        this.category = (category != null && !category.isBlank()) ? category : "Other";
    }
    public String getName(){return name;}
    public void setName(String name){
        if(name == null || name.isBlank()){
            throw new IllegalArgumentException("Tên Sản Phẩm Không Được Để Trống.");
        }
        this.name = name.trim();
    }
    public String getDescription(){return description;}
    public void setDescription(String description){this.description = description;}
    public String getCategory(){return category;}
    public void setCategory(String category){
        this.category = (category != null && !category.isBlank()) ? category.trim() : "Other";
    }
    public String getImagePath(){return imagePath;}
    public void setImagePath(String imagePath){this.imagePath = imagePath;}
    public String getImageUrl(){return imageUrl;}
    public void setImageUrl(String imageUrl){this.imageUrl = imageUrl;}
}
