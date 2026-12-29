package com.vidzai.procurement.dto;

/** Supplier scoring weights in percent; they add up to 100. Defaults 40 / 30 / 20 / 10. */
public record SelectionWeights(int price, int rating, int onTime, int delivery) {

    public static final SelectionWeights DEFAULT = new SelectionWeights(40, 30, 20, 10);
}
