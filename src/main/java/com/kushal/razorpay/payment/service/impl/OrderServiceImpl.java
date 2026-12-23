package com.kushal.razorpay.payment.service.impl;
import com.kushal.razorpay.common.enums.EventAggregateType;
import com.kushal.razorpay.common.enums.OrderStatus;
import com.kushal.razorpay.common.exception.BusinessRuleViolationException;
import com.kushal.razorpay.common.exception.DuplicateResourceException;
import com.kushal.razorpay.common.exception.ResourceNotFoundException;
import com.kushal.razorpay.merchant.service.CustomerService;
import com.kushal.razorpay.payment.dto.request.CreateOrderRequest;
import com.kushal.razorpay.payment.dto.response.OrderResponse;
import com.kushal.razorpay.payment.dto.response.PaymentResponse;
import com.kushal.razorpay.payment.entity.OrderRecord;
import com.kushal.razorpay.payment.entity.Payment;
import com.kushal.razorpay.payment.mapper.OrderMapper;
import com.kushal.razorpay.payment.mapper.PaymentMapper;
import com.kushal.razorpay.payment.outbox.OutboxEventPublisher;
import com.kushal.razorpay.payment.repository.OrderRepository;
import com.kushal.razorpay.payment.repository.PaymentRepository;
import com.kushal.razorpay.payment.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrderServiceImpl implements OrderService {

    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentMapper paymentMapper;
    private final OrderMapper orderMapper;
    private final CustomerService customerService;
    private final OutboxEventPublisher eventPublisher;

    @Value("${payment.order.default-order-expiry-minutes:30}")
    private int defaultOrderExpiryMinutes;

    @Override
    @Transactional
    public OrderResponse create(UUID merchantId, CreateOrderRequest request) {

        if(request.receipt() != null && orderRepository.existsByMerchantIdAndReceipt(merchantId,request.receipt())){
            throw new DuplicateResourceException("ORDER_RECEIPT_DUPLICATE","Order with receipt already exists");
        }

        UUID customerId = null;
        if(request.customer() != null){
            customerId = customerService.findOrCreate(merchantId,
                    request.customer().email(),
                    request.customer().name(),
                    request.customer().phone());
        }

        OrderRecord orderRecord = OrderRecord.builder()
                        .receipt(request.receipt())
                        .amount(request.amount())
                        .notes(request.notes())
                        .merchantId(merchantId)
                        .customerId(customerId)
                        .orderStatus(OrderStatus.CREATED)
                        .expiresAt(request.expiresAt() != null ? request.expiresAt() :
                        LocalDateTime.now().plusMinutes(defaultOrderExpiryMinutes)).build();

        orderRecord = orderRepository.save(orderRecord);

        eventPublisher.publish(EventAggregateType.ORDER,orderRecord.getId(),"ORDER_CREATED",
                  Map.of("orderId",orderRecord.getId(),
                        "merchantId",merchantId.toString(),
                        "status",orderRecord.getOrderStatus().name(),
                        "amountUnits",orderRecord.getAmount().getAmountUnits(),
                        "amountCurrency",orderRecord.getAmount().getCurrency()
                        )
                   );  //All it does, just pushing the event in database

//        return new OrderResponse(orderRecord.getId(),
//                orderRecord.getMerchantId(),
//                orderRecord.getReceipt(),
//                orderRecord.getAmount(),
//                orderRecord.getOrderStatus(),
//                orderRecord.getAttempts(),
//                orderRecord.getNotes(),
//                orderRecord.getExpiresAt(),null);

        return orderMapper.toResponse(orderRecord); //Using mapStruct here
    }

    @Override
    public OrderResponse getById(UUID merchantId, UUID orderId) {
        OrderRecord order =  orderRepository.findByIdAndMerchantId(orderId,merchantId)
                .orElseThrow(()-> new ResourceNotFoundException("Order",orderId));

//        return new OrderResponse(order.getId(),
//                                 order.getMerchantId(),
//                                 order.getReceipt(),
//                                 order.getAmount(),
//                                 order.getOrderStatus(),
//                                 order.getAttempts(),
//                                 order.getNotes(),
//                                 order.getExpiresAt(),
//                        null);

        return orderMapper.toResponse(order);
    }

    @Override
    @Transactional
    public OrderResponse cancel(UUID merchantId, UUID orderId) {
        OrderRecord order =  orderRepository.findByIdAndMerchantId(orderId,merchantId)
                .orElseThrow(()-> new ResourceNotFoundException("Order",orderId));

        if(order.getOrderStatus() == OrderStatus.CANCELLED || order.getOrderStatus() == OrderStatus.PAID){
            throw new BusinessRuleViolationException("ORDER_CANNOT_CANCEL",
                    "Cannot cancel order with status : "+order.getOrderStatus().name());
        }

        order.setOrderStatus(OrderStatus.CANCELLED);
        order = orderRepository.save(order);

        eventPublisher.publish(EventAggregateType.ORDER,order.getId(),"ORDER_CANCELLED",
                Map.of("orderId",order.getId(),
                        "merchantId",merchantId.toString(),
                        "orderStatus",order.getOrderStatus().name(),
                        "amountUnits",order.getAmount().getAmountUnits(),
                        "amountCurrency",order.getAmount().getCurrency()
                )
        );

//        return new OrderResponse(order.getId(),
//                order.getMerchantId(),
//                order.getReceipt(),
//                order.getAmount(),
//                order.getOrderStatus(),
//                order.getAttempts(),
//                order.getNotes(),
//                order.getExpiresAt(),
//                null);

        return orderMapper.toResponse(order);
    }

    @Override
    public List<PaymentResponse> listPayments(UUID merchantId, UUID orderId) {
        //first lets check if this order id belongs to this merchant id or not
        OrderRecord order = orderRepository.findByIdAndMerchantId(orderId,merchantId)
                .orElseThrow(()-> new ResourceNotFoundException("Order",orderId));

        List<Payment> paymentList = paymentRepository.findByOrder_Id(order);

//        return paymentList.stream().map(
//                payment -> new PaymentResponse())  //here we can use Mapstruct
//                .collect()

//        return paymentList.stream().map(
//                        payment -> paymentMapper.toResponse(payment))
//                .collect(Collectors.toList());

        return paymentMapper.toResponseList(paymentList);
    }
}
