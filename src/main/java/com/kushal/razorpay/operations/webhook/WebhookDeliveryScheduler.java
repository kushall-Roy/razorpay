package com.kushal.razorpay.operations.webhook;

import com.kushal.razorpay.common.enums.WebhookEventStatus;
import com.kushal.razorpay.operations.entity.WebhookEvent;
import com.kushal.razorpay.operations.repository.WebhookEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Component
@Slf4j
@RequiredArgsConstructor
public class WebhookDeliveryScheduler {

    private final WebhookRetryQueue retryQueue;
    private final WebhookEventRepository webhookEventRepository;

    @Value("${app.webhook.delivery.poll-batch-size:100}")
    private int batchSize = 100;

    @Scheduled(fixedDelay = 1000)
    public void pollAndDeliver(){
        Set<UUID> due = retryQueue.pollDue(batchSize);
        if(due.isEmpty()) return;

        for (UUID webhookEventId : due){
            // executor.deliver(webhookEventId)   We can now create an executor here and actually make an http API call
        }
    }

    /*  The responsibility of this is to find all the items which are in PENDING state, and not yet present
        in the redisQueue, and put them inside redisQueue.
     */
    @Scheduled(fixedDelay = 10000)
    public void reconcileFromDatabase(){
        LocalDateTime now = LocalDateTime.now();

        List<WebhookEvent> due = webhookEventRepository
                .findByStatusAndNextRetryAtBefore(WebhookEventStatus.PENDING,now);
        for(WebhookEvent event : due){
            retryQueue.enqueueIfAbsent(event.getId(), event.getNextRetryAt());
        }
    }
}
