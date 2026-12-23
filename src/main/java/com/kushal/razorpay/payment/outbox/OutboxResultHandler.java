package com.kushal.razorpay.payment.outbox;

import com.kushal.razorpay.common.enums.OutboxStatus;
import com.kushal.razorpay.payment.entity.OutboxEvent;
import com.kushal.razorpay.payment.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
public class OutboxResultHandler {

    private final OutboxEventRepository outboxEventRepository;

    @Transactional
    public void handleEventPublished(OutboxEvent event) {
        event.setStatus(OutboxStatus.PUBLISHED);
        event.setPublishedAt(LocalDateTime.now());
        outboxEventRepository.save(event);  //we can get rid off this, because dirty checking will be done
    }
    @Transactional
    public void handleEventFailed(OutboxEvent event, String errorMessage) {
        event.setAttempts((event.getAttempts()+ 1));
        event.setLastError(errorMessage.length() < 1000 ? errorMessage : errorMessage.substring(0,1000));
        Integer MAX_ATTEMPTS = 3;
        if(event.getAttempts() > MAX_ATTEMPTS){
            event.setStatus(OutboxStatus.FAILED);
        }
        outboxEventRepository.save(event);
    }
}
