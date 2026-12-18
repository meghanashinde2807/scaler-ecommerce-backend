
package com.scaler.ecommerce.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PaymentRedirectController {

    @GetMapping(value = "/payment/success", produces = "text/html")
    public String paymentSuccess() {
        return """
                <html>
                    <body>
                        <h1>Payment Successful!</h1>
                        <p>Your payment was completed successfully.</p>
                    </body>
                </html>
                """;
    }

    @GetMapping(value = "/payment/cancel", produces = "text/html")
    public String paymentCancel() {
        return """
                <html>
                    <body>
                        <h1>Payment Cancelled</h1>
                        <p>Your payment was not completed.</p>
                    </body>
                </html>
                """;
    }
}
