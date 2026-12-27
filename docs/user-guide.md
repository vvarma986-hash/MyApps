# End-to-end app user guide

This guide describes the current offline-first prototype. Records are stored locally in the encrypted app database. Review financial terms and test encrypted backup recovery before entering business records.

## 1. Home and navigation

The top bar displays the business name from Settings. Open the hamburger menu to reach Home, loan registration, customers, loan cases, payments, due reminders, reports, receipts, jewellery, backup, settings, help, or about. The prominent **Register new loan** action opens the loan form.

Home has nine feature shortcuts and a Business Overview showing outstanding principal, unpaid interest, active loans, overdue loans, risk alerts, loans maturing today, today's collections, and total active exposure. Current Red/Critical, maturity, Yellow, and missing-valuation cases are shown above the shortcuts, sorted by severity. Selecting an alert opens that loan case.

At the first app opening after authentication on each local calendar day, confirm today's pure gold and silver rates. New loans and live risk calculations use the confirmed rates. If the date changes while the app remains open, confirmation is required before creating a loan.

## 2. Customers

1. Open **Customers & loan history**.
2. Search by customer name, mobile number, or customer ID.
3. Use the active/archived selector to switch lists.
4. Open **Loan history** to view the customer's cases, **Photos / files** for documents, or **Message** to prepare a consent-gated manual reminder.

Customers can be edited, archived, and restored without removing loan history. SMS and WhatsApp drafts open in the selected app for review and manual sending; the app does not verify delivery.

## 3. Apply, approve, and disburse a loan

1. Choose **Register new loan**. If today's rates have not been confirmed, confirm them first.
2. Select a current customer or add one inline. Add a customer photograph, Aadhaar front/back image or PDF, and other documents as needed. Fingerprints are not collected.
3. Enter the monthly rate and term in days. The principal field is prefilled from the total eligible amount and can be reduced.
4. Add one or more pledged items. Select **Gold** or **Silver**, enter description, pieces, optional gross weight, mandatory net weight, and a direct purity percentage from greater than 0 through 100. Take photos or add multiple gallery photos.
5. Review each item's **Jewellery Market Value** and **Eligible Loan Amount**. Mixed gold/silver items use their own confirmed rate and eligibility percentage. The loan's actual principal cannot exceed eligibility without explicitly confirming an override and recording its reason.
6. Submit the application after reviewing the separate market and eligible amounts.
7. The app assigns a unique loan reference and stores the loan as **Pending approval**; submission does not disburse funds.
8. Open the loan case and choose **Approve**. After approval, choose **Disburse loan**, select the disbursement method, and confirm. The loan becomes **Active** and a disbursement ledger entry is recorded.
9. From a case, view the current-market exposure calculated from remaining principal plus unpaid interest divided by current jewellery market value. Manual current valuation refreshes are stored separately and do not overwrite the original loan valuation snapshot.

New loans use fixed-30-day-month simple interest: no interest accrues at zero days; the first positive accrual interval charges at least one 30-day month, and later intervals accrue proportionally on remaining principal without compounding. Older loans retain their stored calculation method. Confirm that these rules match the signed agreement.

## 4. Search and filter loan cases

The **Loan cases** screen searches loan reference, customer name, phone, and customer ID. Status chips include draft, pending approval, approved, active, red alert, due soon, overdue, and closed. **Filters · Sort** includes inclusive registration dates, minimum/maximum principal, and sort by newest/oldest, amount, customer name, or due date. Search and filtering use the local data on this device.

The **Due & reminders** shortcut opens active cases due within seven days or already overdue. The **Red alert loans** filter uses current confirmed rates and includes Red, Critical, and valuation-required active loans. Maturity date is an alert condition. Critical status takes precedence when exposure reaches or exceeds 100%; the detail card shows all applicable reasons.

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
- **GOLD, SILVER, LOAN & RISK SETTINGS:** set gold/silver eligibility percentages (75% defaults), Yellow/Red/Critical thresholds (75/90/100 defaults), daily-rate confirmation, and overdue reminder frequency. Pure metal rates are confirmed in the daily prompt and rate changes are audited.
- **Interest:** new loans use a default 3% per fixed 30-day month; the first month is a full month and later interest accrues daily on remaining principal. Existing loans retain their recorded method and rate.
- **Appearance:** choose System, Light, or Dark; choose Emerald, Navy, Plum, Terracotta, White, Black, or Custom. Custom palettes accept six-digit hex colors and validate text contrast against the background and card.
- **Business identity:** change the in-app business name. The Android launcher label is unchanged.
- **Reminder templates:** edit SMS and WhatsApp defaults with `{customerName}` and `{storeName}` placeholders.
- **Security and data:** change the app PIN, optionally enable device biometric unlock for app access, manage notification permission, and create or restore encrypted backups.

No customer's fingerprint is collected or stored. Android biometrics only unlock the app.

## 8. Data and prototype limitations

The database is local and encrypted. Schema version 7 preserves historical purity, amounts, and valuation snapshots while adding percent-purity, eligibility, and current-valuation fields. Instrumentation tests compile but still require a device/emulator to execute. The app does not provide cloud sync or automatic SMS/WhatsApp sending; message drafts require customer consent and manual review.

For layout details see the [UI design reference](ui-design.md) and [SVG mockup](../loan-app-ui-mockup.svg); for security constraints see [security status](security.md).
