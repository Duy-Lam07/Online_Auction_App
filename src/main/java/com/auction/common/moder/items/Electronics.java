package com.auction.common.moder.items;

public class Electronics extends Item {
    private String brand;
    private int warrantyMonths;
    public Electronics(String name, String description, String brand, int warrantyMonths){
        super(name, description,"ELECTRONICS");
        this.brand = brand;
        this.warrantyMonths = warrantyMonths;
    }
    public Electronics(String id, String name, String description, String brand, int warrantyMoths){
        super(id, name, description, "ELECTRONICS");
        this.brand = brand;
        this.warrantyMonths = warrantyMoths;
    }
    public String getBrand(){ return brand;}
    public void setBrand(String brand){this.brand = brand;}
    public int getWarrantyMonths(){return warrantyMonths;}
    public void setWarrantyMonths(int warrantyMoths){
        if(warrantyMoths<0){
            throw new IllegalArgumentException("Thời Gian Bảo Hành Không Được Nhỏ Hơn 0.");
        }
        this.warrantyMonths = warrantyMoths;
    }
}
