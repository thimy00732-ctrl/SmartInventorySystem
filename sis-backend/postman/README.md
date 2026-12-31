# Postman report tests

## Run

1. Start the backend on `http://localhost:8080` and start the configured MySQL/MariaDB database.
2. Ensure the database contains report fixtures. The repository seed file is `database/02_seed_data.sql`.
3. Import `SmartInventoryReports.postman_collection.json` into Postman.
4. Set the collection variable `jwtToken` to a valid ADMIN JWT accepted by the backend.
5. If the seed rows use IDs other than `1`, update `warehouseId`, `productId`, `categoryId`, `supplierId`, `userId`, and `transactionId` in the collection variables. Keep the IDs and `batchCode` consistent for the multi-filter import test.
6. Run the full collection. Requests named “Reject …” are expected to return HTTP 400; the other requests expect HTTP 200.

The collection includes paginated report requests, temporal and multi-dimensional filters, invalid-input checks, and Excel/PDF exports for all six report types. Export requests deliberately omit `page` and `size`; their tests check the attachment headers and MIME types. The collection does not inspect the binary contents of every exported file. US-103 may return a null `adjustmentTransactionId` because the current database schema does not link stocktake transactions to adjustment transactions.
