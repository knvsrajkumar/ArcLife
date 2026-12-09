# Payments TODO (Razorpay)

Today the paywall's **Subscribe** opens a *demo checkout* (`DemoPaymentProvider`): no money moves,
no payment details are collected, and Premium is unlocked on that phone only (marked "demo").
`RazorpayProvider` is a stub and is not wired.

## Server-side flow to build
1. **Create order** – new callable `createOrder({plan, currency})` (Functions, asia-south1):
   look up the price in a server copy of `domain/Plans.kt`, call Razorpay Orders API with the
   key id/secret from Functions secrets (`RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET`), store
   `payments/{orderId}` = {uid, plan, amount, currency, status: "created"}, return `orderId`.
2. **Checkout in the app** – `RazorpayProvider.checkout` opens Razorpay Checkout with `orderId`.
   The app result is only a hint; never grant Premium from the client.
3. **Webhook** – HTTPS function `razorpayWebhook` verifies `X-Razorpay-Signature` (HMAC-SHA256
   with the webhook secret), handles `payment.captured` / `subscription.charged`, and writes
   `users/{uid}.plan` (`premium_monthly` / `premium_yearly`) and `planExpiry` with the Admin SDK.
   `firestore.rules` already forbid clients from writing these two fields.
4. **Refunds / cancellations** – on `refund.processed` or `subscription.cancelled`, set `planExpiry`
   to the end of the paid period.
5. Remove `DemoPaymentProvider` from release builds (`PremiumRepository.provider`).
