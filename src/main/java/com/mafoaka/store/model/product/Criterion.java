package com.mafoaka.store.model.product;

/** One filter of a product list: the products whose attribute equals the value, or all the others when excluded. */
public record Criterion(ProductAttribute attribute, String value, boolean exclude) {
    /** The `f` parameter of the criterion: `category:Toys`, `-seller:zed`. */
    public String token() { return (exclude ? "-" : "") + attribute.key() + ":" + value; }

    public Criterion inverted() { return new Criterion(attribute, value, !exclude); }
}
