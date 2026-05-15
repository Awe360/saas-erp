package com.saas.notification_service.service;

import com.saas.notification_service.enums.NotificationType;
import com.saas.notification_service.model.Notification;
import com.saas.notification_service.notificationDto.request.OrderConfirmation;
import com.saas.notification_service.notificationDto.request.PaymentConfirmation;
import com.saas.notification_service.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;

import java.util.Date;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final EmailService emailService;
    private final ObjectMapper objectMapper;

    @RabbitListener(queues = "${spring.rabbitmq.payment-notification-queue:payment-notification-queue}")
    public void consumePaymentConfirmation(PaymentConfirmation paymentConfirmation) {
        log.info("Payment Confirmation received: {}", paymentConfirmation);

        Notification notification = new Notification();
        notification.setType(NotificationType.PAYMENT_CONFIRMATION);
        notification.setNotificationDate(new Date());
        
        try {
            notification.setPayload(objectMapper.writeValueAsString(paymentConfirmation));
        } catch (Exception e) {
            log.error("Failed to serialize payment confirmation", e);
        }

        notificationRepository.save(notification);
        log.info("Payment notification saved successfully for order reference: {}",
                paymentConfirmation.getOrderReference());

        var customerName = paymentConfirmation.getCustomerFirstname() + " " + paymentConfirmation.getCustomerLastname();

        try{
            emailService.sendPaymentSuccessEmail(
                    paymentConfirmation.getCustomerEmail(),
                    customerName,
                    paymentConfirmation.getAmount(),
                    paymentConfirmation.getOrderReference()
            );
        }
        catch (Exception e){
            log.error("Failed to send payment success email to {}: {}", paymentConfirmation.getCustomerEmail(), e.getMessage());
            return;
        }

    }

    @RabbitListener(queues = "${spring.rabbitmq.order-placed-queue:order-placed-queue}")
    public void consumeOrderConfirmation(OrderConfirmation orderConfirmation) {
        log.info("Order Confirmation received: {}", orderConfirmation);

        Notification notification = new Notification();
        notification.setType(NotificationType.ORDER_CONFIRMATION);
        notification.setNotificationDate(new Date());

        try {
            notification.setPayload(objectMapper.writeValueAsString(orderConfirmation));
        } catch (Exception e) {
            log.error("Failed to serialize order confirmation", e);
        }

        notificationRepository.save(notification);

        String firstName = orderConfirmation.getCustomerFirstName() != null ? orderConfirmation.getCustomerFirstName() : "";
        String lastName = orderConfirmation.getCustomerLastName() != null ? orderConfirmation.getCustomerLastName() : "";
        String customerName = (firstName + " " + lastName).trim();
        if (customerName.isEmpty()) {
            customerName = "Valued Customer";
        }

        String email = orderConfirmation.getCustomerEmail();

        try{
            emailService.sendOrderConfirmationEmail(
                    email,
                    customerName,
                    orderConfirmation.getTotalAmount(),
                    orderConfirmation.getOrderReference(),
                    orderConfirmation.getProducts()
            );
        }
        catch (Exception e){
            log.error("Failed to send order success email to {}: {}", email, e.getMessage());
        }

        log.info("Order notification saved successfully for order reference: {}",
                orderConfirmation.getOrderReference());
    }
}