# Database Schema Review

## 1. Introduction

This document reviews the existing database schema of the Enterprise Procurement System.

The current DataBase contains 18 tables divided into five major categories:

1. Users and Organisation
2. Procurement Master Data
3. Workflow Automation
4. Purchase Order Management
5. Audit and Notifications

The purpose of this review is to identify possible improvements and additional database requirements that can make the system more reliable, secure, scalable, and suitable for real-world procurement operations.

## 2. Existing Database Strengths

The current database design provides a good foundation for the procurement system.

### 2.1 User and Role Management
- The role's table supports different user types such as Employee, Manager, Procurement Officer, Finance, and Admin.
- The user_role's table supports assigning multiple roles to users.
- Departments are maintained separately to avoid unnecessary duplication.

### 2.2 Supplier Management
- Supplier details include GST number, PAN number, contact details, and payment terms.
- Supplier verification status is maintained.
- Supplier categories allow suppliers to be associated with multiple procurement categories.

### 2.3 Approval Workflow
- Approval rules support configurable approval levels.
- Department budgets track allocated, committed, and consumed amounts.
- Approval steps maintain approval status, comments, deadlines, and escalation information.

### 2.4 Purchase Order Management
- Purchase orders are connected to purchase requisitions and suppliers.
- Purchase order items maintain quantity, price, and tax information.
- Purchase order status history supports tracking status changes.
- Supplier performance evaluations help measure supplier reliability.

### 2.5 Audit and Notifications
- Audit logs maintain records of system activities.
- Notifications help users stay informed about procurement activities.

## 3. Identified Gaps and Proposed Improvements

### 3.1 Supplier Document Management

**Current limitation:**

The suppliers table stores GST and PAN numbers but does not maintain uploaded supplier verification documents.

**Proposed improvement:**

Introduce a `supplier_documents` table.

Suggested columns:
- id – Primary key
- supplier_id – Foreign key referencing suppliers
- document_type – Type of document, such as GST Certificate or PAN Document
- document_name – Original document name
- document_path – Storage location of the document
- uploaded_at – Upload date and time
- verification_status – Pending, Verified, or Rejected
- verified_by – User who verified the document

**Benefit:**
- Supports supplier document verification.
- Improves compliance and record management.
- Makes supplier onboarding more reliable.

### 3.2 Goods Receipt Management

**Current limitation:**

The po_items table stores received_quantity, but the database does not maintain separate records for individual goods receipt transactions.

**Proposed improvement:**

Introduce a `goods_receipts` table.

Suggested columns:
- id – Primary key
- po_id – Foreign key referencing purchase_orders
- received_by – User who received the goods
- receipt_date – Date of receipt
- receipt_number – Unique goods receipt number
- remarks – Additional information

A separate `goods_receipt_items` table can store:
- id – Primary key
- goods_receipt_id – Foreign key referencing goods_receipts
- po_item_id – Foreign key referencing po_items
- received_quantity – Quantity received in this transaction
- accepted_quantity – Quantity accepted
- rejected_quantity – Quantity rejected
- remarks – Inspection comments

**Benefit:**
- Supports partial deliveries.
- Maintains a history of multiple deliveries.
- Helps track accepted and rejected quantities.
- Improves inventory and delivery tracking.

### 3.3 Purchase Requisition Attachments

**Current limitation:**

The purchase_requisitions table stores the justification as text but does not maintain supporting documents.

**Proposed improvement:**

Introduce a `requisition_attachments` table.

Suggested columns:
- id – Primary key
- requisition_id – Foreign key referencing purchase_requisitions
- file_name – Uploaded file name
- file_path – Storage location
- uploaded_by – User who uploaded the file
- uploaded_at – Upload date and time

**Benefit:**
- Allows employees to attach quotations, specifications, and supporting documents.
- Helps managers and procurement officers review purchase requests.

### 3.4 Invoice and Payment Tracking

**Current limitation:**

The existing schema stores purchase order payment terms but does not maintain separate supplier invoice and payment transaction records.

**Proposed improvement:**

Consider introducing:
- `supplier_invoices` – Stores invoice number, supplier, purchase order, invoice date, due date, and invoice amount.
- `payments` – Stores payment reference, invoice reference, payment date, amount, and payment status.

**Benefit:**
- Supports invoice processing.
- Tracks pending and completed payments.
- Improves financial reporting.

### 3.5 Stronger Data Validation

**Current limitation:**

Some fields have validation constraints, but additional business-level validations may be required.

**Proposed improvement:**
- Ensure purchase quantities and prices are positive.
- Ensure received quantities do not exceed ordered quantities unless over-delivery is explicitly allowed.
- Validate email addresses and supplier identification numbers in the application.
- Ensure committed and consumed budget amounts follow the organisation's financial rules.
- Add suitable indexes to frequently searched foreign keys and status fields after checking query performance.

**Benefit:**
- Reduces invalid data.
- Improves database consistency.
- Supports better application performance.
### 3.6 Purchase Request Module
**Proposed improvement:**

 A new purchase_requests table to represent the Purchase Request Module requirement.

The table includes a unique auto-generated request ID, employee and department information, requested item details, estimated price, justification, status, and timestamps.

**Benefit:**
- Provides documentation for the Purchase Request Module.
- Clearly identifies the information required when an employee submits a purchase request.
- Supports tracking the status and modification history of requests.

## 4. Summary of Proposed Improvements

| No. | Proposed Improvement | Purpose | Priority |
|---|---|---|---|
| 1 | supplier_documents | Supplier verification and document storage | High |
| 2 | goods_receipts and goods_receipt_items | Track deliveries and received quantities | High |
| 3 | requisition_attachments | Store supporting purchase documents | Medium |
| 4 | supplier_invoices and payments | Invoice and payment tracking | Medium |
| 5 | Additional validation and indexes | Improve data integrity and performance | High |

## 5. Conclusion

The existing 19-table database schema provides a strong foundation for the Enterprise Procurement System. It covers user management, supplier management, purchase requisitions, approval workflows, purchase orders, audit logs, and notifications.

The proposed improvements can extend the database to support supplier document verification, goods receipt tracking, requisition attachments, and financial operations.

These improvements are recommendations for future development. They should be reviewed with the project team before implementation.
