package com.auction.client.microservice;

import com.auction.common.model.items.Item;

public class ProductCardView {
    private final Item item;
    private final ProductCardData cardData;

    public ProductCardView(Item item, ProductCardData cardData) {
        this.item = item;
        this.cardData = cardData;
    }

    public Item getItem() {
        return item;
    }

    public ProductCardData getCardData() {
        return cardData;
    }
}