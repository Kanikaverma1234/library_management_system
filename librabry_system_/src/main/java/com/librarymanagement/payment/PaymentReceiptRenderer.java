package com.librarymanagement.payment;

import java.util.Objects;

public final class PaymentReceiptRenderer {

    private PaymentReceiptRenderer() {
    }

    public static String render(PaymentReceiptResponse receipt) {
        StringBuilder html = new StringBuilder("""
                <!doctype html>
                <html lang="en">
                <head>
                  <meta charset="utf-8">
                  <meta name="viewport" content="width=device-width, initial-scale=1">
                  <title>Payment receipt</title>
                  <style>
                    body{font:16px/1.5 Arial,sans-serif;color:#172033;max-width:760px;margin:32px auto;padding:24px}
                    header{border-bottom:2px solid #23395d;padding-bottom:16px;margin-bottom:24px}
                    h1{margin:0 0 4px;font-size:26px} h2{font-size:18px;margin-top:24px}
                    dl{display:grid;grid-template-columns:220px 1fr;gap:8px;margin:0}
                    dt{font-weight:bold} dd{margin:0;overflow-wrap:anywhere}
                    .amount{font-size:24px;font-weight:bold;color:#176b3a}
                    button{margin-top:24px;padding:10px 18px}
                    @media print{body{margin:0;max-width:none;padding:0}button{display:none}}
                  </style>
                </head>
                <body>
                <header>
                """);
        html.append("<h1>").append(escape(receipt.libraryName())).append("</h1>");
        html.append("<div>").append(escape(receipt.libraryCode())).append("</div>");
        if (receipt.libraryAddress() != null) {
            html.append("<div>").append(escape(receipt.libraryAddress())).append("</div>");
        }
        if (receipt.libraryContact() != null) {
            html.append("<div>").append(escape(receipt.libraryContact())).append("</div>");
        }
        html.append("""
                </header>
                <h2>Payment receipt</h2>
                <dl>
                """);
        item(html, "Receipt number", receipt.receiptNumber());
        item(html, "Payment date", receipt.receivedAt());
        item(html, "Candidate", receipt.candidateName());
        item(html, "Candidate ID", receipt.candidateCode());
        item(html, "Subscription", receipt.subscriptionStartsAt() + " to " + receipt.subscriptionExpiresAt());
        item(html, "Subscription amount", receipt.subscriptionPrice());
        item(html, "Payment method", receipt.paymentMethod());
        item(html, "Payment status", receipt.status());
        item(html, "Transaction reference", receipt.reference());
        item(html, "Received by", receipt.receivedByName());
        if (receipt.remarks() != null) {
            item(html, "Internal remarks", receipt.remarks());
        }
        html.append("</dl><h2>Amount paid</h2><div class=\"amount\">")
                .append(escape(receipt.amount())).append("</div>");
        if (receipt.refundedAmount().signum() > 0) {
            html.append("<p>Refunded: ").append(escape(receipt.refundedAmount())).append("</p>");
        }
        html.append("<button type=\"button\" onclick=\"window.print()\">Print receipt</button></body></html>");
        return html.toString();
    }

    private static void item(StringBuilder html, String label, Object value) {
        html.append("<dt>").append(escape(label)).append("</dt><dd>")
                .append(escape(value)).append("</dd>");
    }

    private static String escape(Object value) {
        return Objects.toString(value, "")
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
