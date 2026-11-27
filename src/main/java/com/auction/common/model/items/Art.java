package com.auction.common.model.items;

public class Art extends Item{
    private String artist;
    private int creationYear;
    public Art(String name, String description, String artist, int creationYear){
        super(name, description, "ART");
        this.artist = artist;
        this.creationYear = creationYear;
    }
    public Art(String id, String name, String description, String artist, int creationYear){
        super(id, name, description, "ART");
        this.artist = artist;
        this.creationYear = creationYear;
    }
    public String getArtist(){return this.artist;}
    public void setArtist(String artist){this.artist = artist;}
    public int getCreationYear(){return this.creationYear;}
    public void setCreationYear(int creationYear){this.creationYear = creationYear;}
}
