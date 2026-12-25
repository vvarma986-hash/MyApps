# End-to-end app user guide

This guide describes the current offline-first prototype. Records are stored locally in the encrypted app database. Review financial terms and test encrypted backup recovery before entering business records.

## 1. Home and navigation

The top bar displays the business name from Settings. Open the hamburger menu to reach Home, loan registration, customers, loan cases, payments, due reminders, reports, receipts, jewellery, backup, settings, help, or about. The prominent **Register new loan** action opens the loan form.

Home has nine feature shortcuts and a Business Overview showing outstanding principal, unpaid interest, active loans, overdue loans, red-alert loans, loans maturing today, today's collections, and total active exposure. Cards open the corresponding shared workflow. The app currently reuses its Loans screen for payment, due, receipt, and jewellery shortcuts; these are not separate transaction or item libraries yet.

## 2. Customers

1. Open **Customers & loan history**.
2. Search by customer name, mobile number, or customer ID.
3. Use the active/archived selector to switch lists.
4. Open **Loan history** to view the customer's cases, **Photos / files** for documents, or **Message** to prepare a consent-gated manual reminder.

Customers can be edited, archived, and restored without removing loan history. SMS and WhatsApp drafts open in the selected app for review and manual sending; the app does not verify delivery.

## 3. Apply, approve, and disburse a loan

1. Choose **Register new loan**.
2. Select a current customer or add one inline. Enter required customer information and attach customer documents if needed.
3. Enter principal, the monthly rate, and term in days.
4. Add one or more pledged items. Select **Gold** or **Silver**, enter description, pieces, gross weight, stones, deductions, and purity. Net weight is calculated.
5. Configure the relevant per-gram rate and maximum valuation percentage in Settings. Automatic valuation shows calculated and accepted value; staff may record a manual adjustment with a reason. If a rate is unavailable or automatic valuation is disabled, enter the manual accepted value.
6. Attach an item image if needed, review the valuation, and submit the application.
7. The app assigns a unique loan reference and stores the loan as **Pending approval**; submission does not disburse funds.
8. Open the loan case and choose **Approve**. After approval, choose **Disburse loan**, select the disbursement method, and confirm. The loan becomes **Active** and a disbursement ledger entry is recorded.
9. From an active case, choose **Revalue** on an item to save a new valuation snapshot using current settings. Existing manual adjustments are retained; revaluation does not automatically happen in the background.

New loans use fixed-30-day-month simple interest: no interest accrues at zero days; the first positive accrual interval charges at least one 30-day month, and later intervals accrue proportionally on remaining principal without compounding. Older loans retain their stored calculation method. Confirm that these rules match the signed agreement.

## 4. Search and filter loan cases

The **Loan cases** screen searches loan reference, customer name, phone, and customer ID. Status chips include draft, pending approval, approved, active, red alert, due soon, overdue, and closed. **Filters · Sort** includes inclusive registration dates, minimum/maximum principal, and sort by newest/oldest, amount, customer name, or due date. Search and filtering use the local data on this device.

The **Due & reminders** shortcut opens active cases due within seven days or already overdue. The **Red alert loans** overview card opens cases whose stored accepted valuation indicates exposure at or above the configured red threshold. A missing valuation is shown as incomplete on the loan detail page; dedicated missing-valuation alert handling remains incomplete.

## 5. Payments, settlement, and receipts

1. Open an active loan case and select **Record payment**.
2. Enter the total amount and method. The app allocates it to unpaid interest first, then applies any remainder to principal. Payments above the current total exposure are rejected.
3. The ledger records the allocation as separate interest and principal entries, with paise amounts and receipt identifiers.
4. For a correction, use **Reverse** on an eligible payment and enter a mandatory reason. The original entry remains in the ledger.
5. To settle, choose **Settle**, review the amount, and confirm that the pledged jewellery has been released. The app records the settlement and closes the loan.
6. Open a loan transaction's PDF receipt action to save the receipt, or open **Receipts** for searchable transactions.
7. In **Receipts**, search by receipt number, loan, customer, phone, or method. Filter by inclusive dates, transaction type, and amount range; sort by date or amount, then save an individual PDF.

## 6. Reports

Open **Reports**, select the date range, load the ledger, and export CSV or PDF. Reports are operational summaries, not accounting reconciliation or statutory statements.

## 7. Settings

- **Loan interest:** set the default monthly rate for new loans.
- **Jewellery valuation:** set separate gold/silver rates and percentages, toggle automatic valuation, and set early-warning/high-risk thresholds.
- **Appearance:** choose System, Light, or Dark; choose Emerald, Navy, Plum, Terracotta, White, Black, or Custom. Custom palettes accept six-digit hex colors and validate text contrast against the background and card.
- **Business identity:** change the in-app business name. The Android launcher label is unchanged.
- **Reminder templates:** edit SMS and WhatsApp defaults with `{customerName}` and `{storeName}` placeholders.
- **Security and data:** change the app PIN, optionally enable device biometric unlock for app access, manage notification permission, and create or restore encrypted backups.

No customer's fingerprint is collected or stored. Android biometrics only unlock the app.

## 8. Data and prototype limitations

The database is local and encrypted. Schema migrations through version 6 preserve existing records and backfill paise values for principal and ledger transactions. Settings are stored as key/value entries. Device installation, notification behavior, file selection/viewing, PDF output, and backup recovery require real-device testing. The app does not provide cloud sync or automatic SMS/WhatsApp sending.

For layout details see the [UI design reference](ui-design.md) and [SVG mockup](../loan-app-ui-mockup.svg); for security constraints see [security status](security.md).
