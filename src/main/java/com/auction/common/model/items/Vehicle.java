package com.auction.common.model.items;

public class Vehicle extends Item {
    private int modelYear;
    private double mileage;
    public Vehicle(String name, String description, int modelYear, double mileage){
        super(name, description, "VEHICLE");
        this.modelYear = modelYear;
        this.mileage = mileage;
    }
    public Vehicle(String id, String name, String description, int modelYear, double mileage){
        super(id, name, description, "VEHICLE");
        this.modelYear = modelYear;
        this.mileage = mileage;
    }
    public int getModelYear(){return modelYear;}
    public void setModelYear(int modelYear){this.modelYear = modelYear;}
    public double getMileage(){return mileage;}
    public void setMileage(double mileage){
        if(mileage<0){
            throw new IllegalArgumentException("Số Km Đã Đi Không Được Nhỏ Hơn 0.");
        }
        this.mileage = mileage;
    }
}
