# Milestone 3: Frontend purchase orders

The React frontend provides screens to view, create and manage purchase orders. It connects to the Spring Boot purchase-order APIs and displays PO details, status changes, goods receipts, supplier evaluations and the status timeline.

Owner: Shahiti (Purchase Order frontend pages and lifecycle integration).

## Pages and components

| File | Purpose |
|---|---|
| `frontend/src/pages/PurchaseOrders.jsx` | Lists purchase orders with status filters and navigation to individual POs |
| `frontend/src/pages/PurchaseOrderNew.jsx` | Creates a PO from an approved requisition |
| `frontend/src/pages/PurchaseOrderDetail.jsx` | Displays PO information, items, received quantities and timeline |
| `frontend/src/components/po/PoActions.jsx` | Displays lifecycle actions based on the current PO status |

## Purchase order list

`PurchaseOrders.jsx`

- Displays purchase orders in a table.
- Shows PO number, supplier, total amount in INR, status badge and expected delivery date.
- Provides status filter chips.
- Selecting a row opens the corresponding purchase-order detail page.

## Create purchase order

`PurchaseOrderNew.jsx`

The PO creation screen follows this workflow:

1. Select an APPROVED purchase requisition.
2. Load the requisition's items.
3. Select an ACTIVE supplier.
4. Enter the agreed unit price and GST percentage for each item.
5. Display the calculated totals.
6. Submit the purchase-order request.

The frontend uses the purchase-order creation endpoint:

`POST /api/purchase-orders`

The API response is used to provide feedback to the user. API error messages are displayed through Toast notifications.

## Purchase order details

`PurchaseOrderDetail.jsx`

The detail page displays:

- PO number and related requisition number.
- Current purchase-order status.
- Supplier name and supplier code.
- Created-by information.
- Order date and expected delivery date.
- Payment terms and delivery address.
- Subtotal, tax and grand total.
- Purchase-order items, ordered quantities and received quantities.
- Purchase-order status timeline.

The page retrieves the purchase order using:

`GET /api/purchase-orders/{id}`

It retrieves the timeline using:

`GET /api/purchase-orders/{id}/timeline`

## Lifecycle actions

`PoActions.jsx` displays actions according to the current PO status.

| Action | Frontend behavior | API |
|---|---|---|
| Send | Updates the PO to SENT | `PATCH /api/purchase-orders/{id}/status` |
| Confirm | Updates the PO to CONFIRMED | `PATCH /api/purchase-orders/{id}/status` |
| Cancel | Collects cancellation remarks and cancels the PO | `PATCH /api/purchase-orders/{id}/status` |
| Receive goods | Opens the goods receipt form | `POST /api/purchase-orders/{id}/receipts` |
| Close | Closes a delivered PO | `PATCH /api/purchase-orders/{id}/status` |
| Rate supplier | Opens the supplier evaluation form | `POST /api/purchase-orders/{id}/evaluation` |
| Send reminder | Sends a supplier reminder request | `POST /api/purchase-orders/{id}/reminder` |

The status request sends the selected status in the request body. Cancellation also sends the remarks.

## Goods receipt

The goods receipt form allows Procurement to record received quantities for PO items.

- Users enter the quantity received for each item.
- At least one positive received quantity must be entered.
- The frontend sends the item ID and received quantity in the `items` request list.
- Partial receipts can be recorded.
- After a successful receipt, the page reloads the PO details and timeline to display the updated quantities and status.

Example request:

```json
{
  "items": [
    {
      "poItemId": 10,
      "quantityReceived": 2
    }
  ]
}
```

## Supplier evaluation

The supplier evaluation form collects three performance scores:

- On-time score
- Quality score
- Price score

Each score uses a 1–5 rating. The form also accepts optional remarks.

The frontend submits the evaluation to:

`POST /api/purchase-orders/{id}/evaluation`

After successful submission, a success Toast is displayed and the PO details are reloaded.

## Supplier reminder

The Send Reminder action calls:

`POST /api/purchase-orders/{id}/reminder`

On success, the frontend displays a confirmation Toast. API errors are displayed through the same Toast mechanism.

## API integration and error handling

The purchase-order pages use the shared API client:

`frontend/src/api/client.js`

- The API client uses the backend base URL `http://localhost:8080/api`.
- The request interceptor sends the `X-User-Id` header from local storage.
- The `unwrap` helper extracts the API response data.
- The `errorMessage` helper retrieves the API error message.
- The Toast context displays success and error feedback.
- Loading and action-loading states are used while requests are being processed.

## Verification

The purchase-order frontend was manually tested using the React application with the Spring Boot backend running.

The tested workflows included:

- Viewing purchase orders and opening their details.
- Creating and sending a purchase order.
- Confirming a purchase order.
- Recording partial goods receipt.
- Recording the remaining goods and completing delivery.
- Closing a delivered purchase order.
- Sending a supplier reminder and checking its audit entry.
- Opening the supplier evaluation form.

The backend lifecycle APIs are also covered by the Milestone 3 Postman collection:

`postman/m3/Milestone-3-End-to-End.postman_collection.json`
