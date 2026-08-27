# Dietitian Platform Backend — Spring Boot

Replaces the earlier Node.js booking backend. Built to plug into the larger
platform schema (foods, recipes, diet plans, staff, clients) — this first
module covers the public consultation booking flow end-to-end.

## ⚠️ A note on verification

This sandbox environment can't reach Maven Central (`repo.maven.apache.org`
isn't network-whitelisted here), so I wasn't able to run an actual
`mvn compile` to prove this builds — I reviewed every file by hand instead,
including manually cross-checking every `%s`/`%d` placeholder in the email
templates against its argument list (a common source of runtime-only bugs
with Java text blocks). On your machine, with normal internet access, this
should build immediately. If it doesn't, send me the exact error and I'll fix
it — please don't assume it's production-solid until you've run it yourself.

## Prerequisites

- Java 17+
- Maven (or use your IDE's built-in Maven support)
- PostgreSQL running locally (or swap the `postgresql` driver in `pom.xml`
  for `mysql-connector-j` if you'd rather use MySQL — the JPA code doesn't
  change either way)

## Setup

1. Create the database:
   ```sql
   CREATE DATABASE dietitian_platform;
   ```

2. Set environment variables (or edit `application.yml` directly for local dev):
   ```bash
   export DB_USERNAME=postgres
   export DB_PASSWORD=yourpassword
   export RAZORPAY_KEY_ID=rzp_test_xxxxxxxxxxxx
   export RAZORPAY_KEY_SECRET=xxxxxxxxxxxxxxxxxxxxxxxx
   export SMTP_USER=your-brevo-login@example.com
   export SMTP_PASS=your-brevo-smtp-key
   export MEETING_LINK=https://meet.google.com/xxx-xxxx-xxx
   export FRONTEND_URL=http://localhost:3000
   ```
   (Same Razorpay/Brevo/Meet setup steps as before — see the bottom of this
   file for where to get each one.)

3. Run it:
   ```bash
   mvn spring-boot:run
   ```
   Starts on `http://localhost:8080`. `spring.jpa.hibernate.ddl-auto: update`
   means Hibernate creates the `consultation_bookings` table automatically
   on first run — no manual migration needed to get started (switch this to
   `validate` + add Flyway once the schema stabilizes, so you stop relying
   on auto-DDL in production).

## What's implemented

```
src/main/java/com/dietitian/
  DietitianPlatformApplication.java   Entry point
  config/
    WebConfig.java                     CORS - allows your React app's origin
    GlobalExceptionHandler.java        Clean JSON error responses
  booking/
    ConsultationBooking.java           Entity - the new table (see note below)
    BookingStatus.java                 PENDING / CONFIRMED / CANCELLED
    ConsultationBookingRepository.java Spring Data JPA repository
    RazorpayService.java                Order creation + signature verification
    BookingEmailService.java             Client confirmation + admin notification emails
    BookingService.java                   Orchestrates the two-step flow
    BookingController.java                REST endpoints
  dto/
    BookingIntakeRequest.java           Validated intake form payload
    CreateOrderResponse.java             What the frontend gets back to open Razorpay checkout
    VerifyPaymentRequest.java            Payment verification payload
```

## Endpoints

| Method | Path | Purpose |
|---|---|---|
| `POST` | `/api/bookings/create-order` | Client submits intake form → creates Razorpay order, saves PENDING booking |
| `POST` | `/api/bookings/verify-payment` | After checkout completes → verifies signature server-side, marks CONFIRMED, sends both emails |
| `GET` | `/api/bookings` | Lists confirmed bookings (⚠️ no auth yet — see below) |

Same two-step flow as before: **never trust a client-reported "payment
succeeded"** — the order is created server-side with a server-computed
amount, and the payment is only marked confirmed after independently
recomputing the HMAC signature with your secret key
(`RazorpayService.verifySignature`).

## Why `ConsultationBooking` is a separate table from `Client`

Per the ER diagram you shared — a person booking a ₹99 consultation isn't a
`Client` yet (no account, no login). `ConsultationBooking` stores the intake
form + payment + meeting link independently, with a `convertedClientId`
field left `null` until Ruchika decides to onboard them after the call. At
that point, create a real `Client` row and set that field — I haven't built
that conversion step yet since the `Client` entity itself isn't built out in
this module yet (next phase).

## Still to do before this is production-ready

- [ ] **Add authentication to `GET /api/bookings`** — right now anyone who
      finds the URL can see every client's intake form (name, weight, health
      info, phone). This needs to sit behind the JWT auth you'd already
      started for the platform (`Dietitian`/`Staff` login), restricted to
      those roles.
- [ ] Switch `ddl-auto` from `update` to `validate` + add Flyway migrations
      once you're confident in the schema
- [ ] Build the `Client` entity + the conversion endpoint (`POST
      /api/bookings/{id}/convert-to-client`)
- [ ] Rate-limit `/create-order` (a booking form is a common target for
      spammy/abusive submissions since it's public and unauthenticated)
- [ ] Move Razorpay to LIVE mode keys once you've tested a few real ₹1
      test transactions in TEST mode

## Where to get each credential

- **Razorpay keys**: dashboard.razorpay.com → Settings → API Keys (start
  with the Test mode toggle on)
- **SMTP (Brevo)**: brevo.com → free account → SMTP & API → SMTP tab
- **Meeting link**: meet.google.com → New meeting → "Create a meeting for
  later" → copy the permanent link (free, no calendar API setup needed for
  this first version)

## Retiring the Node backend

`/home/claude/nutrition-ruchika-backend` (the Node/Express version) is now
superseded by this. Keep it around for reference if useful, but the React
frontend (`nutrition-ruchika-mui`) now points at this Spring Boot backend by
default (`http://localhost:8080`).
