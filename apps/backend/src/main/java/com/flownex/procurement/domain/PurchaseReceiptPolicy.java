package com.flownex.procurement.domain;

public class PurchaseReceiptPolicy {

    public long receive(long ordered, long alreadyReceived, long receiving) {
        if (ordered < 0 || alreadyReceived < 0 || receiving < 0) {
            throw new IllegalArgumentException("quantities must be non-negative");
        }
        if (alreadyReceived > ordered || receiving > ordered - alreadyReceived) {
            throw new IllegalArgumentException("receipt exceeds ordered quantity");
        }
        return alreadyReceived + receiving;
    }
}
