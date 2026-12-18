
package com.scaler.ecommerce.dto;

public class StripeCheckoutResponse {

    private Long paymentId;
    private String sessionId;
    private String checkoutUrl;

    public StripeCheckoutResponse() {
    }

    public StripeCheckoutResponse(
            Long paymentId,
            String sessionId,
            String checkoutUrl) {

        this.paymentId = paymentId;
        this.sessionId = sessionId;
        this.checkoutUrl = checkoutUrl;
    }

    public Long getPaymentId() {
        return paymentId;
    }

    public void setPaymentId(Long paymentId) {
        this.paymentId = paymentId;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public String getCheckoutUrl() {
        return checkoutUrl;
    }

    public void setCheckoutUrl(String checkoutUrl) {
        this.checkoutUrl = checkoutUrl;
    }
}
