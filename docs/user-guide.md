# End-to-end app user guide

This guide describes the app as currently implemented. It is an offline-first prototype: records stay on the phone, and SMS/WhatsApp drafts are handed to another app for manual review and sending.

## 1. Navigation

Use the bottom bar to open:

1. **Dashboard** — business overview and shortcuts.
2. **Customers** — customer records, customer search, files, history, and messaging.
3. **Loans** — every loan case, loan search/filters, new loans, payments, and receipts.
4. **Reports** — date-filtered ledger summaries and exports.
5. **Settings** — business branding, reminder templates, app security, notifications, and encrypted backups.

The **+ New loan** shortcut on Dashboard opens Loans. The loan form lets you add a new customer without leaving that form.

## 2. Dashboard

Dashboard displays customer and active-loan counts, principal outstanding, interest due, and active loans maturing in the next seven days. Use:

- **+ New loan** to open Loans and start a loan.
- **Customers** to open the customer list.
- **Review loans** to open Loans for maturity follow-up.
- **Open ledger reports** to open Reports.

The business name configured in Settings appears at the top of Dashboard.

## 3. Customers page

### Find a customer

1. Open **Customers**.
2. Type any part of the customer's **name**, **mobile number**, or **customer ID** in the search field.
3. The list narrows as you type. Clear the field to see all customers in the selected active/archived view.
4. Use **Show archived customers** / **Show active customers** to switch between those lists.

### Customer actions

Each active customer record offers:

- **Edit** — update contact/address details.
- **Loan history** — view every loan associated with that customer, newest first.
- **Photos / files** — add or review customer images and PDF documents.
- **Message** — open the consent and reminder-draft dialog.
- **Archive** — hide the customer from the active list without deleting their history.

Archived customers can be restored. Customer search also matches the numeric customer ID.

## 4. Create a loan

1. From Dashboard choose **+ New loan**, or open **Loans** and choose **New loan**.
2. Select an existing customer, or choose **Add a new customer here**. Enter the required name and mobile number; the new customer is saved and selected in the same form.
3. Use **Customer photos / documents** to attach customer images or PDFs.
4. Enter the **principal**, annual simple-interest rate, and term in days.
5. For each pledged item, enter category, description, piece count, gross weight, stone weight, other deductions, and purity. The form calculates net gold weight.
6. Choose **Add item photo** to select one image for that item from the device. Each photo must be 10 MB or smaller. Use **Add another jewellery item** for more items.
7. Review the required fields and choose **Create loan**.

The loan reference is generated automatically when the form is submitted. The app currently creates the loan as **Active** and records its disbursement immediately; there is no separate approval/pending-disbursement step in this implementation. The customer, loan, pledged items, selected item photos, initial disbursement transaction, and audit entries are stored locally.

## 5. Loans page: search, filter, and sort

### Search all loan cases

1. Open **Loans**.
2. Enter all or part of a **loan reference**, **customer name**, **customer phone number**, or **customer ID** in the search field.
3. Matching loan cards remain in the list. Clear the search to show all matching the current filters.

The list includes active, closed, and archived loan records. It is a local search over the loan records on this device.

### Filter cases

Use the status chips:

- **All cases** — no status restriction.
- **Active**, **Pending**, or **Closed** — match the stored loan status.
- **Due soon** — active loans due today through seven days from today.
- **Overdue** — active loans whose maturity date is before today.

Choose **Filters · Sort** to set:

- **From date** and **To date** — inclusive loan registration dates using `YYYY-MM-DD`.
- **Minimum loan amount** and **Maximum loan amount** — inclusive principal-amount boundaries.
- **Sort results** — newest first, oldest first, amount high-to-low, amount low-to-high, customer A-to-Z, or due date soonest.

Filters update the results as valid values are entered. **Done** is disabled while dates or amounts are invalid, the date range is reversed, or the minimum exceeds the maximum. **Reset filters** clears status, date, amount, and sort settings. **Clear** on the Loans page also clears the search text.

To see one customer's cases with date/amount filters, search by that customer's name, phone, or ID and then apply the same filters. The **Loan history** action on a customer card is a quick chronological history view.

## 6. Loan cards, payments, and receipts

Each loan card shows its loan reference, customer name and mobile, principal, principal outstanding, unpaid interest, maturity date, and pledged items. With a 24K rate entered, it also shows estimated collateral value and exposure warnings.

- Use **Photos / files** on a pledged item to open or add its attachments.
- Use **Record payment** to enter a supported payment for an active loan.
- Use **Settle** to close an active loan with a settlement entry.
- Use **Reverse** on an eligible payment to create a correction entry with a required reason; the original ledger transaction is retained.
- Use the disbursement or payment receipt action to save a PDF receipt.

Payment and settlement records affect the calculated outstanding balance; verify amounts and contract terms before confirming a transaction.

## 7. Reports page

1. Open **Reports**.
2. Enter **From** and **Through** dates as `YYYY-MM-DD`; the end date is included.
3. Choose **Load date-filtered ledger**.
4. Review the date-period totals and transaction list.
5. Choose CSV or PDF export and select a save location.

Reports are operational summaries and are not accounting reconciliation or statutory statements.

## 8. Settings page

### Store name and colors

- Edit **Business name** and choose **Save business name**. It updates in-app branding, local reminder notification titles, and PDF receipts/reports. The Android launcher label remains the manifest label and is not changed by this setting.
- Select one of **Emerald & gold**, **Navy & gold**, **Plum & rose**, or **Terracotta & sand** to apply that app color palette.

### Reminder message templates

1. Edit the **SMS reminder** and/or **WhatsApp reminder** template.
2. Optional placeholders: `{customerName}` and `{storeName}`.
3. Choose **Save reminder messages**.
4. Open a customer from Customers and choose **Message**. Confirm customer consent before enabling messaging.
5. Edit the SMS or WhatsApp draft in the dialog if needed, then choose the corresponding action to open that app.

The app does not send messages automatically and cannot verify delivery or receipt. Handoff history records draft preparation only.

### Security and backups

- The six-digit app PIN can be changed. Optional device biometric unlock authenticates access to this app only; no customer's fingerprint is collected or stored.
- Allow notifications if local loan-maturity notifications are wanted. These are private device notifications, not text or WhatsApp messages.
- Create an encrypted backup and store the backup file and password separately. Test restore with dummy data before relying on backups.

## 9. Data and device limitations

- Customer and jewellery files are stored in the encrypted local database; item photos are selected from the device and limited to 10 MB each.
- A selected gallery/document picker flow is used; this does not capture a fingerprint and does not provide biometric borrower identity verification.
- Customer messaging requires consent; SMS/WhatsApp are manual app handoffs.
- The app has no separate loan approval queue, cloud synchronization, or dynamic launcher-name setting.
- Device installation, notification behavior, file viewing, PDF output, and backup recovery still need real-device testing.

For screen layout and palette details see the [UI design reference](ui-design.md) and [SVG mockup](../loan-app-ui-mockup.svg). For security constraints see [security status](security.md).
