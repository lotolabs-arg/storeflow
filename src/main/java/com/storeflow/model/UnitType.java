package com.storeflow.model;

/**
 * Unit of measure a {@link Product} is sold in. Determines whether its stock
 * and sale quantities can be fractional.
 */
public enum UnitType {

    /** Sold as whole, discrete units (e.g. a can, a bag). */
    UNIT,

    /** Sold by weight, in kilograms. */
    KG,

    /** Sold by volume, in liters. */
    LITER,

    /** Sold by length, in meters. */
    METER
}
