package com.kushal.razorpay.merchant.api;

import com.kushal.razorpay.common.dto.WebhookTarget;
import java.util.List;
import java.util.UUID;

public interface MerchantWebhookApi {

    /* We know what is the eventType(e.g. if it is PAYTMENT_CREATED or ORDER_CREATED) is, but we want to know how many
       URL's this particular merchant has configured for this particular eventType (if any), and we want to get the list of
       all thouse url's, so that we can make an API call to them.
     */
    List<WebhookTarget> getActiveConfigsForEvent(UUID merchantId, String eventType);
}
