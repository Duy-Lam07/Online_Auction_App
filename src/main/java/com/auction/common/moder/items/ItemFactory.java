package com.auction.common.moder.items;

public class ItemFactory {
    public static Item createItem(String id, String name, String description, String category){
        return new Item(id, name, description, category);
    }
    public static Item creatrNewItem(String name, String description, String category){
        return new Item(name, description, category);
    }
}
