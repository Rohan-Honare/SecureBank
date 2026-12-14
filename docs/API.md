# API examples

Base URL `http://localhost:8080/api`. The full endpoint list with roles is in section 15 of the architecture document.

Every `POST`, `PUT`, `PATCH` and `DELETE` needs the `X-XSRF-TOKEN` header matching the `XSRF-TOKEN` cookie (`GET /auth/csrf`). Money is returned as a string.

## Login

`POST /auth/login`

```json
{ "email": "aarav@securebank.test", "password": "Customer@123" }
```

`200` sets `access_token` and `refresh_token` cookies.

```json
{ "id": 3, "email": "aarav@securebank.test", "fullName": "Aarav Sharma", "roles": ["CUSTOMER"], "active": true }
```

## Transfer

`POST /transfers` with header `Idempotency-Key: <unique value>`

```json
{ "sourceAccountId": 1, "beneficiaryId": 1, "amount": "500.00", "description": "Lunch" }
```

`202 Accepted`

```json
{ "reference": "SBTXN…", "status": "PENDING", "amount": "500.00", "fromAccount": "XXXX0001", "toAccount": "XXXX0003" }
```

Poll `GET /transfers/{reference}` until the status is `SUCCESS`, `FAILED` or `FLAGGED`.

## Analyst decision

`POST /fraud/alerts/{id}/approve`

```json
{ "note": "Confirmed with customer" }
```

## Errors

```json
{ "timestamp": "…", "status": 422, "code": "INSUFFICIENT_BALANCE", "message": "Insufficient balance", "path": "/api/transfers", "fieldErrors": {} }
```

| Status | Meaning |
|---|---|
| 400 | Validation failed |
| 401 | Not signed in |
| 403 | Wrong role or missing CSRF token |
| 404 | Not found, or not yours |
| 409 | Duplicate or already decided |
| 422 | Business rule rejected the request |
| 429 | Too many requests |
