package com.auction.common.model.items;

public class ItemFactory {
    public static Item createNewItem(String category, String name, String description, Object... extraParams){
        if(category == null || category.isBlank()){
            throw new IllegalArgumentException("Loại Sản Phẩm Không Được Trống.");
        }
        switch(category.toUpperCase()){
            case "ELECTRONICS":
                String brand = extraParams.length > 0 ? (String) extraParams[0] : "Unknown";
                int warranty = extraParams.length > 1 ? (int) extraParams[1] : 0;
                return new Electronics(name, description, brand, warranty);
            case "ART":
                String artist = extraParams.length > 0 ? (String) extraParams[0] : "Unknown Artist";
                int year = extraParams.length > 1 ? (int) extraParams[1] : 0;
                return new Art(name, description, artist, year);
            case "VEHICLE":
                int modelYear = extraParams.length > 0 ? (int) extraParams[0] : 2000;
                double mileage = extraParams.length > 1 ? (double) extraParams[1] : 0.0;
                return new Vehicle(name, description, modelYear, mileage);
            default:
                throw new IllegalArgumentException("Loại Sản Phẩm Không Hợp Lệ: "+category);
        }
    }
}
