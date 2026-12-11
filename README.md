# desk2app + Spring Boot example

Send iPhone push notifications that open the right page, and ask for Face ID approval, from Spring Boot 4 (Java 21). Uses RestClient, no extra library.

[desk2app](https://desk2app.com) opens your web app full screen on iPhone and delivers push notifications that deep-link into it. No native app, no APNs certificates, no App Store review for your app.

Full guide: **[Send iPhone push notifications with Spring Boot](https://desk2app.com/docs/send-with-spring-boot)**

**Before you start:** create a free account at [desk2app.digeo.nl](https://desk2app.digeo.nl/signup), add your app's https URL as a portal, verify the domain and create a server key. Install [desk2app](https://apps.apple.com/app/desk2app/id6843775882) on your iPhone.

## Run it

```bash
export DESK2APP_API_KEY=d2a_proj_...
./mvnw spring-boot:run
```

Then:

```bash
curl -X POST localhost:8080/desk2app/pair
curl -X POST localhost:8080/orders -H 'content-type: application/json' \
  -d '{"id":1042,"ownerId":"demo-user","total":"1,250","customer":"Acme BV"}'
curl -X POST localhost:8080/quotes/Q-2041/send
```

## What's inside

- `Desk2App.java`: the client (RestClient on the JDK HTTP client) with `verifyWebhook()` (`HmacSHA256` + `MessageDigest.isEqual`)
- `Desk2AppController.java`: pairing, a notification, an approval and the webhook (`@RequestBody String` for the raw body)

| Endpoint | What it does |
|---|---|
| `POST /desk2app/pair` | One-time link and code so the logged-in user can connect their iPhone |
| `POST /orders` | Sends a push that opens `/orders/<id>` on your domain |
| `POST /quotes/{quote}/send` | Asks for approval: Approve or Reject with Face ID on the phone |
| `POST /desk2app/webhook` | Receives the decision and verifies the `desk2app-signature` header |

## Notes

- The API key is a server secret. Never put it in frontend code or commit it.
- `userId` is your own user id. Use the same id for the pairing link and for notifications.
- `deepLink` must be a path on your verified domain.
- Set the webhook URL in your [dashboard](https://desk2app.digeo.nl/dashboard) under **Approval webhook** and store the secret as `DESK2APP_WEBHOOK_SECRET`. Without a webhook, read the decision with `GET /v1/approvals/<id>`.

## Links

- Step-by-step guide: https://desk2app.com/docs/send-with-spring-boot
- Other frameworks: [all guides](https://desk2app.com/developers)
- [Quickstart](https://desk2app.com/docs/quickstart) · [MCP server](https://desk2app.com/docs/mcp) · [API reference](https://desk2app.digeo.nl/openapi.json)

MIT licensed. desk2app is made by [DIGEO](https://desk2app.com/about).
