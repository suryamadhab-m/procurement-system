# Data Dictionary
## Enterprise Procurement System

This document describes the database tables, columns, data types, keys, and purposes of the Enterprise Procurement System.
# A. Users & Organisation

## 1. roles

**Purpose:** Stores the different roles available in the procurement system, such as Employee, Manager, Procurement Officer, Finance, and Admin.

| Column | Type | Key | Description |
|---|---|---|---|
| id | BIGINT | PK | Unique identifier for each role |
| name | VARCHAR(50) | UNIQUE, NOT NULL | Name of the role |
| description | VARCHAR(255) | — | Description of the role |

## 2. departments

**Purpose:** Stores the organisation's departments and their details.

| Column | Type | Key | Description |
|---|---|---|---|
| id | BIGINT | PK | Unique department identifier |
| code | VARCHAR(20) | UNIQUE, NOT NULL | Unique department code, such as IT or HR |
| name | VARCHAR(100) | NOT NULL | Name of the department |
| cost_center | VARCHAR(30) | — | Department's cost centre |
| is_active | BOOLEAN | NOT NULL | Indicates whether the department is active |
| created_at | TIMESTAMP | NOT NULL | Date and time when the department was created |

## 3. users

**Purpose:** Stores employee information and their organisational details.

| Column | Type | Key | Description |
|---|---|---|---|
| id | BIGINT | PK | Unique user identifier |
| employee_code | VARCHAR(30) | UNIQUE, NOT NULL | Unique employee identification code |
| full_name | VARCHAR(120) | NOT NULL | Full name of the employee |
| email | VARCHAR(150) | UNIQUE, NOT NULL | Employee email address |
| password_hash | VARCHAR(255) | NOT NULL | Stores the encrypted password hash |
| phone | VARCHAR(20) | — | Employee contact number |
| department_id | BIGINT | FK | References the employee's department |
| manager_id | BIGINT | FK | References the employee's reporting manager |
| is_active | BOOLEAN | NOT NULL | Indicates whether the user account is active |
| created_at | TIMESTAMP | NOT NULL | Date and time when the account was created |
| updated_at | TIMESTAMP | NOT NULL | Date and time when the account was last updated |

**Foreign key relationships:**
- department_id → departments(id)
- manager_id → users(id)

## 4. user_roles

**Purpose:** Connects users with their assigned roles. It supports a many-to-many relationship between users and roles.

| Column | Type | Key | Description |
|---|---|---|---|
| user_id | BIGINT | PK, FK | References a user |
| role_id | BIGINT | PK, FK | References a role |

**Foreign key relationships:**
- user_id → users(id)
- role_id → roles(id)

# B. Procurement Master Data

## 5. categories

**Purpose:** Stores procurement product and service categories. Supports hierarchical categories, such as IT Hardware → Laptops.

| Column | Type | Key | Description |
|---|---|---|---|
| id | BIGINT | PK | Unique category identifier |
| code | VARCHAR(30) | UNIQUE, NOT NULL | Unique code assigned to the category |
| name | VARCHAR(100) | NOT NULL | Name of the category |
| parent_id | BIGINT | FK | References the parent category for category hierarchy |
| description | VARCHAR(255) | — | Description of the category |
| is_active | BOOLEAN | NOT NULL | Indicates whether the category is active |

**Foreign key relationship:**
- parent_id → categories(id)

## 6. suppliers

**Purpose:** Stores supplier registration details, contact information, verification status, and performance rating.

| Column | Type | Key | Description |
|---|---|---|---|
| id | BIGINT | PK | Unique supplier identifier |
| supplier_code | VARCHAR(30) | UNIQUE, NOT NULL | Unique supplier code |
| legal_name | VARCHAR(150) | NOT NULL | Legal name of the supplier |
| contact_person | VARCHAR(120) | — | Name of the supplier's contact person |
| email | VARCHAR(150) | NOT NULL | Supplier email address |
| phone | VARCHAR(20) | — | Supplier contact number |
| gst_number | VARCHAR(15) | UNIQUE | Supplier GST identification number |
| pan_number | VARCHAR(10) | — | Supplier PAN number |
| address_line | VARCHAR(255) | — | Supplier street address |
| city | VARCHAR(80) | — | Supplier city |
| state | VARCHAR(80) | — | Supplier state |
| country | VARCHAR(80) | NOT NULL | Supplier country; defaults to India |
| payment_terms | VARCHAR(50) | — | Agreed payment terms, such as NET_30 |
| status | VARCHAR(30) | NOT NULL | Supplier verification and account status |
| rating | DECIMAL(3,2) | — | Average supplier performance rating |
| registered_by | BIGINT | FK | User who registered the supplier |
| verified_by | BIGINT | FK | User who verified the supplier |
| verified_at | TIMESTAMP | — | Date and time of supplier verification |
| created_at | TIMESTAMP | NOT NULL | Date and time when the supplier was created |
| updated_at | TIMESTAMP | NOT NULL | Date and time when the supplier was last updated |

**Foreign key relationships:**
- registered_by → users(id)
- verified_by → users(id)

**Constraints:**
- supplier_code must be unique.
- gst_number must be unique when provided.
- status must be one of PENDING_VERIFICATION, ACTIVE, SUSPENDED, or BLACKLISTED.

## 7. supplier_categories

**Purpose:** Connects suppliers with procurement categories. It supports a many-to-many relationship between suppliers and categories.

| Column | Type | Key | Description |
|---|---|---|---|
| supplier_id | BIGINT | PK, FK | References a supplier |
| category_id | BIGINT | PK, FK | References a category |

**Foreign key relationships:**
- supplier_id → suppliers(id)
- category_id → categories(id)

# C. Workflow Automation

## 8. approval_rules

**Purpose:** Stores configurable approval rules based on department, category, purchase amount, and approval level.

| Column | Type | Key | Description |
|---|---|---|---|
| id | BIGINT | PK | Unique approval rule identifier |
| rule_name | VARCHAR(100) | UNIQUE, NOT NULL | Name of the approval rule |
| department_id | BIGINT | FK | Department to which the rule applies; NULL means all departments |
| category_id | BIGINT | FK | Category to which the rule applies; NULL means all categories |
| min_amount | DECIMAL(15,2) | NOT NULL | Minimum purchase amount for the rule |
| max_amount | DECIMAL(15,2) | — | Maximum purchase amount; NULL means no upper limit |
| approval_level | INT | NOT NULL | Approval level: 1 Manager, 2 Procurement, 3 Finance |
| approver_role_id | BIGINT | FK, NOT NULL | Role responsible for approval |
| sla_hours | INT | NOT NULL | Time allowed for approval before escalation; defaults to 48 hours |
| is_active | BOOLEAN | NOT NULL | Indicates whether the rule is active |

**Foreign key relationships:**
- department_id → departments(id)
- category_id → categories(id)
- approver_role_id → roles(id)

## 9. budgets

**Purpose:** Stores the financial budget allocated to each department for a particular financial year and tracks committed and consumed amounts.

| Column | Type | Key | Description |
|---|---|---|---|
| id | BIGINT | PK | Unique budget identifier |
| department_id | BIGINT | FK, NOT NULL | Department receiving the budget |
| fiscal_year | VARCHAR(9) | NOT NULL | Financial year, such as 2026-27 |
| allocated_amount | DECIMAL(15,2) | NOT NULL | Total budget allocated |
| committed_amount | DECIMAL(15,2) | NOT NULL | Amount committed to approved requisitions or open purchase orders |
| consumed_amount | DECIMAL(15,2) | NOT NULL | Amount consumed through delivered and closed purchase orders |

**Foreign key relationship:**
- department_id → departments(id)

**Unique constraint:**
- department_id and fiscal_year together must be unique.

## 10. purchase_requisitions

**Purpose:** Stores purchase requests raised by employees, including justification, department, category, amount, priority, and approval status.

| Column | Type | Key | Description |
|---|---|---|---|
| id | BIGINT | PK | Unique purchase requisition identifier |
| pr_number | VARCHAR(30) | UNIQUE, NOT NULL | Unique purchase requisition number |
| title | VARCHAR(200) | NOT NULL | Title of the purchase request |
| justification | TEXT | — | Reason for requesting the purchase |
| requester_id | BIGINT | FK, NOT NULL | User who created the requisition |
| department_id | BIGINT | FK, NOT NULL | Department associated with the request |
| category_id | BIGINT | FK, NOT NULL | Procurement category of the request |
| total_amount | DECIMAL(15,2) | NOT NULL | Total estimated purchase amount |
| currency | CHAR(3) | NOT NULL | Currency code; defaults to INR |
| priority | VARCHAR(10) | NOT NULL | Request priority: LOW, MEDIUM, HIGH, or URGENT |
| status | VARCHAR(30) | NOT NULL | Current requisition status |
| current_approval_level | INT | — | Approval level currently waiting for action |
| needed_by | DATE | — | Date by which the purchase is required |
| submitted_at | TIMESTAMP | — | Date and time when the request was submitted |
| closed_at | TIMESTAMP | — | Date and time when the request was approved, rejected, or cancelled |
| created_at | TIMESTAMP | NOT NULL | Date and time when the requisition was created |
| updated_at | TIMESTAMP | NOT NULL | Date and time when the requisition was last updated |

**Foreign key relationships:**
- requester_id → users(id)
- department_id → departments(id)
- category_id → categories(id)

## 11. requisition_items

**Purpose:** Stores individual products or services requested within a purchase requisition, including quantity, specifications, estimated price, and preferred supplier.

| Column | Type | Key | Description |
|---|---|---|---|
| id | BIGINT | PK | Unique requisition item identifier |
| requisition_id | BIGINT | FK, NOT NULL | Purchase requisition to which the item belongs |
| item_name | VARCHAR(150) | NOT NULL | Name of the requested item |
| specification | VARCHAR(500) | — | Detailed item specifications |
| quantity | DECIMAL(12,2) | NOT NULL | Required quantity |
| unit | VARCHAR(20) | NOT NULL | Unit of measurement; defaults to NOS |
| estimated_unit_price | DECIMAL(15,2) | NOT NULL | Estimated price per unit |
| line_total | DECIMAL(15,2) | NOT NULL | Total estimated cost for the item |
| preferred_supplier_id | BIGINT | FK | Preferred supplier for the item |

**Foreign key relationships:**
- requisition_id → purchase_requisitions(id)
- preferred_supplier_id → suppliers(id)

**Constraint:**
- quantity must be greater than zero.

## 12. approval_steps

**Purpose:** Stores approval assignments, decisions, comments, deadlines, and escalation details for each purchase requisition.

| Column | Type | Key | Description |
|---|---|---|---|
| id | BIGINT | PK | Unique approval step identifier |
| requisition_id | BIGINT | FK, NOT NULL | Requisition requiring approval |
| approval_level | INT | NOT NULL | Approval level associated with the step |
| approver_role_id | BIGINT | FK, NOT NULL | Role responsible for the approval |
| assigned_to | BIGINT | FK | Specific user assigned to approve the request; NULL means anyone with the role |
| status | VARCHAR(20) | NOT NULL | Current approval status |
| comments | VARCHAR(500) | — | Comments provided by the approver |
| due_at | TIMESTAMP | — | Deadline for completing the approval |
| acted_by | BIGINT | FK | User who performed the approval action |
| acted_at | TIMESTAMP | — | Date and time when the action was performed |
| escalated_to | BIGINT | FK | User to whom the approval was escalated |
| created_at | TIMESTAMP | NOT NULL | Date and time when the approval step was created |

**Foreign key relationships:**
- requisition_id → purchase_requisitions(id)
- approver_role_id → roles(id)
- assigned_to → users(id)
- acted_by → users(id)
- escalated_to → users(id)

**Unique constraint:**
- requisition_id and approval_level together must be unique.
# D. Purchase Order Management

## 13. purchase_orders

**Purpose:** Stores purchase orders generated from approved purchase requisitions, including supplier, order details, payment information, and delivery status.

| Column | Type | Key | Description |
|---|---|---|---|
| id | BIGINT | PK | Unique purchase order identifier |
| po_number | VARCHAR(30) | UNIQUE, NOT NULL | Unique purchase order number |
| requisition_id | BIGINT | FK, NOT NULL | References the purchase requisition from which the order was created |
| supplier_id | BIGINT | FK, NOT NULL | Supplier receiving the purchase order |
| created_by | BIGINT | FK, NOT NULL | User who created the purchase order |
| order_date | DATE | NOT NULL | Date when the purchase order was created |
| expected_delivery_date | DATE | — | Expected delivery date |
| sub_total | DECIMAL(15,2) | NOT NULL | Total amount before tax |
| tax_amount | DECIMAL(15,2) | NOT NULL | Total applicable tax amount |
| grand_total | DECIMAL(15,2) | NOT NULL | Final purchase order amount including tax |
| currency | CHAR(3) | NOT NULL | Currency code; defaults to INR |
| payment_terms | VARCHAR(50) | — | Agreed payment terms |
| delivery_address | VARCHAR(255) | — | Address where goods must be delivered |
| status | VARCHAR(30) | NOT NULL | Current purchase order status |
| supplier_confirmed_at | TIMESTAMP | — | Date and time when the supplier confirmed the order |
| delivered_at | TIMESTAMP | — | Date and time when the order was delivered |
| created_at | TIMESTAMP | NOT NULL | Date and time when the record was created |
| updated_at | TIMESTAMP | NOT NULL | Date and time when the record was last updated |

**Foreign key relationships:**
- requisition_id → purchase_requisitions(id)
- supplier_id → suppliers(id)
- created_by → users(id)

## 14. po_items

**Purpose:** Stores individual products or services included in a purchase order, along with quantity, price, tax, and received quantity.

| Column | Type | Key | Description |
|---|---|---|---|
| id | BIGINT | PK | Unique purchase order item identifier |
| po_id | BIGINT | FK, NOT NULL | Purchase order to which the item belongs |
| requisition_item_id | BIGINT | FK | Original requisition item associated with the purchase order item |
| item_name | VARCHAR(150) | NOT NULL | Name of the ordered item |
| quantity | DECIMAL(12,2) | NOT NULL | Ordered quantity |
| unit | VARCHAR(20) | NOT NULL | Unit of measurement; defaults to NOS |
| unit_price | DECIMAL(15,2) | NOT NULL | Price per unit |
| tax_percent | DECIMAL(5,2) | NOT NULL | Applicable tax percentage; defaults to 18% |
| line_total | DECIMAL(15,2) | NOT NULL | Total amount for the purchase order item |
| received_quantity | DECIMAL(12,2) | NOT NULL | Quantity received from the supplier |

**Foreign key relationships:**
- po_id → purchase_orders(id)
- requisition_item_id → requisition_items(id)

**Constraint:**
- quantity must be greater than zero.
- received_quantity must be zero or greater.

## 15. po_status_history

**Purpose:** Maintains a history of purchase order status changes for tracking and delivery-time analysis.

| Column | Type | Key | Description |
|---|---|---|---|
| id | BIGINT | PK | Unique status history identifier |
| po_id | BIGINT | FK, NOT NULL | Purchase order whose status changed |
| from_status | VARCHAR(30) | — | Previous purchase order status |
| to_status | VARCHAR(30) | NOT NULL | New purchase order status |
| changed_by | BIGINT | FK | User who changed the status |
| remarks | VARCHAR(500) | — | Additional comments about the status change |
| changed_at | TIMESTAMP | NOT NULL | Date and time when the status changed |

**Foreign key relationships:**
- po_id → purchase_orders(id)
- changed_by → users(id)

## 16. supplier_performance

**Purpose:** Stores supplier performance evaluations for completed purchase orders, based on delivery time, quality, and price.

| Column | Type | Key | Description |
|---|---|---|---|
| id | BIGINT | PK | Unique supplier performance record identifier |
| supplier_id | BIGINT | FK, NOT NULL | Supplier being evaluated |
| po_id | BIGINT | FK, UNIQUE, NOT NULL | Purchase order associated with the evaluation |
| on_time_score | TINYINT | NOT NULL | Supplier's on-time delivery score from 1 to 5 |
| quality_score | TINYINT | NOT NULL | Supplier's product quality score from 1 to 5 |
| price_score | TINYINT | NOT NULL | Supplier's price score from 1 to 5 |
| overall_score | DECIMAL(3,2) | NOT NULL | Average of the three performance scores |
| remarks | VARCHAR(500) | — | Additional evaluation comments |
| evaluated_by | BIGINT | FK, NOT NULL | User who performed the evaluation |
| evaluated_at | TIMESTAMP | NOT NULL | Date and time when the evaluation was performed |

**Foreign key relationships:**
- supplier_id → suppliers(id)
- po_id → purchase_orders(id)
- evaluated_by → users(id)

**Constraints:**
- Each purchase order can have only one performance evaluation.
- All three individual scores must be between 1 and 5.

# E. Audit & Notifications

## 17. audit_logs

**Purpose:** Maintains an audit trail of activities performed in the procurement system, including record creation, updates, deletion, approvals, rejections, and login activities.

| Column | Type | Key | Description |
|---|---|---|---|
| id | BIGINT | PK | Unique audit log identifier |
| entity_type | VARCHAR(50) | NOT NULL | Type of entity affected, such as supplier, requisition, purchase order, or user |
| entity_id | BIGINT | NOT NULL | Identifier of the affected entity |
| action | VARCHAR(30) | NOT NULL | Action performed, such as CREATE, UPDATE, DELETE, APPROVE, REJECT, or LOGIN |
| performed_by | BIGINT | FK | User who performed the action |
| old_value | TEXT | — | Previous entity data stored as a JSON snapshot |
| new_value | TEXT | — | Updated entity data stored as a JSON snapshot |
| ip_address | VARCHAR(45) | — | IP address from which the action was performed |
| created_at | TIMESTAMP | NOT NULL | Date and time when the audit record was created |

**Foreign key relationship:**
- performed_by → users(id)

**Note:** entity_id is not defined as a foreign key because entity_type can refer to different entity tables.

## 18. notifications

**Purpose:** Stores system notifications sent to users about approvals, purchase requisitions, purchase orders, escalations, and other procurement activities.

| Column | Type | Key | Description |
|---|---|---|---|
| id | BIGINT | PK | Unique notification identifier |
| user_id | BIGINT | FK, NOT NULL | User who receives the notification |
| type | VARCHAR(40) | NOT NULL | Category of notification |
| title | VARCHAR(150) | NOT NULL | Notification title |
| message | VARCHAR(500) | NOT NULL | Notification message content |
| reference_type | VARCHAR(30) | — | Type of related record, such as requisition or purchase order |
| reference_id | BIGINT | — | Identifier of the related record |
| is_read | BOOLEAN | NOT NULL | Indicates whether the notification has been read |
| email_sent | BOOLEAN | NOT NULL | Indicates whether the notification email was sent |
| created_at | TIMESTAMP | NOT NULL | Date and time when the notification was created |

**Foreign key relationship:**
- user_id → users(id)
# F. Purchase request module
## 19. purchase_requests

**Purpose:** Stores purchase requests submitted by employees, including requester details, department, requested item, estimated price, justification, and request status.

| Column | Type | Key | Description |
|---|---|---|---|
| request_id | BIGINT | PK, AUTO_INCREMENT | Unique auto-generated purchase request identifier |
| requester_name | VARCHAR(120) | NOT NULL | Name of the employee requesting the purchase |
| department | VARCHAR(100) | NOT NULL | Department submitting the request |
| item_name | VARCHAR(150) | NOT NULL | Name of the item required |
| category | VARCHAR(100) | NOT NULL | Procurement category of the requested item |
| quantity | DECIMAL(12,2) | NOT NULL | Required quantity |
| estimated_price | DECIMAL(15,2) | NOT NULL | Estimated price per item |
| justification | TEXT | — | Reason for requesting the purchase |
| status | VARCHAR(30) | NOT NULL | Current purchase request status |
| created_at | TIMESTAMP | NOT NULL | Date and time when the request was created |
| updated_at | TIMESTAMP | NOT NULL | Date and time when the request was last updated |

**Constraints:**
- request_id is the primary key and is auto-generated.
- quantity must be greater than zero.
- estimated_price must be zero or greater.
- status should use the project's approved request status values.
# G. Relationships Summary

The following section describes the relationships between the tables in the Enterprise Procurement System.

**One-to-Many Relationships (1:N)**

| Parent Table | Child Table | Relationship |
|---|---|---|
| departments | users | One department can have many users |
| users | users | One manager can manage many users |
| departments | budgets | One department can have many budgets |
| departments | approval_rules | One department can have many approval rules |
| users | purchase_requisitions | One user can create many purchase requisitions |
| departments | purchase_requisitions | One department can have many purchase requisitions |
| categories | purchase_requisitions | One category can be associated with many purchase requisitions |
| categories | categories | One parent category can have many subcategories |
| purchase_requisitions | requisition_items | One requisition can contain many items |
| purchase_requisitions | approval_steps | One requisition can have many approval steps |
| purchase_requisitions | purchase_orders | One requisition can be associated with multiple purchase orders |
| suppliers | purchase_orders | One supplier can receive many purchase orders |
| purchase_orders | po_items | One purchase order can contain many items |
| purchase_orders | po_status_history | One purchase order can have many status history records |
| suppliers | supplier_performance | One supplier can have many performance evaluations |
| users | notifications | One user can receive many notifications |
| users | audit_logs | One user can generate many audit log records |

**Many-to-Many Relationships (N:M)**

Many-to-many relationships are implemented using intermediate tables.

| First Table | Second Table | Intermediate Table | Relationship |
|---|---|---|---|
| users | roles | user_roles | A user can have multiple roles, and a role can be assigned to multiple users |
| suppliers | categories | supplier_categories | A supplier can belong to multiple categories, and a category can have multiple suppliers |

**Foreign Key Relationships**

| Table | Related Table | Foreign Key | Description |
|---|---|---|---|
| suppliers | users | registered_by | User who registered the supplier |
| suppliers | users | verified_by | User who verified the supplier |
| approval_rules | roles | approver_role_id | Role responsible for approval |
| approval_steps | roles | approver_role_id | Role responsible for an approval step |
| approval_steps | users | assigned_to | User assigned to approve |
| approval_steps | users | acted_by | User who performed the approval action |
| approval_steps | users | escalated_to | User receiving an escalated approval |
| requisition_items | suppliers | preferred_supplier_id | Preferred supplier for a requisition item |
| po_items | requisition_items | requisition_item_id | Original requisition item associated with a purchase order item |
| po_status_history | users | changed_by | User who changed the purchase order status |
| supplier_performance | purchase_orders | po_id | Purchase order associated with the performance evaluation |
| supplier_performance | users | evaluated_by | User who evaluated supplier performance |
| purchase_orders | users | created_by | User who created the purchase order |
| notifications | users | user_id | User receiving the notification |

**Relationship**

1. The `user_roles` table implements the many-to-many relationship between users and roles.
2. The `supplier_categories` table implements the many-to-many relationship between suppliers and categories.
3. The `purchase_requisitions` table is connected to `requisition_items` and `approval_steps` through one-to-many relationships.
4. The `purchase_orders` table is connected to `po_items` and `po_status_history` through one-to-many relationships.
5. The `supplier_performance` table has a unique foreign key to `purchase_orders`, allowing at most one performance evaluation per purchase order.
6. The `audit_logs.entity_id` and `notifications.reference_id` fields are not direct foreign keys because they can refer to different types of records.
7. The `purchase_requests` table is a separately proposed requirement and its relationship with the existing requisition tables needs confirmation before database implementation.