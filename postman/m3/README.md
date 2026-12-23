# Milestone 3 Postman end-to-end collection

`Milestone-3-End-to-End.postman_collection.json` exercises the integrated M3 APIs:

- seeded-user, category and supplier lookup
- Employee requisition creation and Manager/Procurement approval
- PO creation, send, reminder, confirmation, partial and complete receipt, evaluation, close and timeline
- requester notifications and unread count
- department/monthly spend, budget utilization, supplier performance, exports and dashboard summaries
- role and invalid-filter checks

## Run against a fresh database

Use a disposable, newly created MySQL database rather than a shared or existing project database. The collection creates requisitions, approvals, purchase orders, notifications and supplier evaluations; it does not delete or reset data.

From the project root, configure the backend to use a dedicated database before starting it. Set database credentials locally in the terminal or your normal secret manager; do not save credentials in this collection or commit them.

```powershell
$env:SPRING_DATASOURCE_URL = "jdbc:mysql://localhost:3306/procurement_m3_postman?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Kolkata"
$env:DB_USERNAME = "root"
# Set DB_PASSWORD locally if it differs from the application's ${DB_PASSWORD:root} default.
mvn spring-boot:run
```

Import the collection into Postman, keep `baseUrl` set to `http://localhost:8080`, and run the complete collection in folder/request order. The first requests verify the schema and discover seeded users, category and supplier IDs; later requests depend on those saved collection variables. Do not run only a later folder on a new database.

The report date range and expected delivery date are calculated before each request from the current date. The tests expect a fresh schema with the standard seed data from `data.sql`.
