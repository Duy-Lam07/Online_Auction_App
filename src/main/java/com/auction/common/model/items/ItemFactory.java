package com.auction.common.model.items;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

public class ItemFactory {

    public static Item createNewItem(String category, String name, String description, Object... extraParams) {
        String normalized = normalizeCategory(category);
        Item item;

        switch (normalized) {
            case "ELECTRONICS":
                String brand = extraParams.length > 0 && extraParams[0] != null
                        ? String.valueOf(extraParams[0]) : "Unknown";
                int warranty = extraParams.length > 1 && extraParams[1] instanceof Number
                        ? ((Number) extraParams[1]).intValue() : 0;
                item = new Electronics(name, description, brand, warranty);
                break;
            case "ART":
                String artist = extraParams.length > 0 && extraParams[0] != null
                        ? String.valueOf(extraParams[0]) : "Unknown Artist";
                int year = extraParams.length > 1 && extraParams[1] instanceof Number
                        ? ((Number) extraParams[1]).intValue() : 0;
                item = new Art(name, description, artist, year);
                break;
            case "VEHICLE":
                int modelYear = extraParams.length > 0 && extraParams[0] instanceof Number
                        ? ((Number) extraParams[0]).intValue() : 2000;
                double mileage = extraParams.length > 1 && extraParams[1] instanceof Number
                        ? ((Number) extraParams[1]).doubleValue() : 0.0;
                item = new Vehicle(name, description, modelYear, mileage);
                break;
            default:
                item = new Electronics(name, description, "Other", 0);
                break;
        }

        enforceItemFields(item, name, description, normalized);
        return item;
    }

    public static String normalizeCategory(String category) {
        if (category == null || category.isBlank()) {
            return "OTHER";
        }
        String upper = category.trim().toUpperCase();
        return switch (upper) {
            case "ELECTRONIC", "ELECTRONICS" -> "ELECTRONICS";
            case "ART", "ARTS" -> "ART";
            case "VEHICLE", "VEHICLES" -> "VEHICLE";
            default -> upper;
        };
    }

    public static void enforceItemFields(Item item, String name, String description, String category) {
        if (item == null) return;
        setStringProperty(item, "setName", "name", name);
        setStringProperty(item, "setDescription", "description", description);
        setStringProperty(item, "setCategory", "category", category);
    }

    private static void setStringProperty(Object target, String setterName, String fieldName, String value) {
        try {
            Method m = target.getClass().getMethod(setterName, String.class);
            m.invoke(target, value);
        } catch (Exception ignored) {
        }
        Class<?> cls = target.getClass();
        while (cls != null && cls != Object.class) {
            try {
                Field f = cls.getDeclaredField(fieldName);
                f.setAccessible(true);
                f.set(target, value);
            } catch (Exception ignored) {
            }
            cls = cls.getSuperclass();
        }
    }
}