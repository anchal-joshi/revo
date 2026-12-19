package com.revo.purchase.dto;

import com.revo.purchase.entity.DeliveryChoice;

public record CreatePurchaseRequest(DeliveryChoice deliveryChoice) {
}