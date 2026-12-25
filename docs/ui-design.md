# UI and workflow design

This document describes the implemented Android UI behavior. The [SVG mockup](../loan-app-ui-mockup.svg) illustrates the main dashboard, a new-loan item form, and loan details; it is a visual reference, not a complete screen inventory.

For staff procedures, field-by-field search instructions, and the complete loan/payment workflow, see the [end-to-end user guide](user-guide.md).

## Navigation

The home screen is the navigation hub. A shared top bar shows the configured business name, a drawer opens the app sections, and the prominent **Register new loan** action opens loan registration. The responsive home grid has nine shortcuts: **Customers & loan history**, **Loan cases**, **Payments & settlement**, **Due & reminders**, **Reports**, **Receipts**, **Jewellery & valuation**, **Data backup & restore**, and **Settings**. These shortcuts reuse the Customers, Loans, Reports, and Settings screens where possible; receipts have a searchable transaction register, while jewellery records are accessed through loan cases.

## Dashboard

- Shows the nine feature shortcuts and a database-backed business overview: outstanding principal, unpaid interest, active loans, overdue loans, red-alert loans, loans maturing today, today's collections, and total active exposure.
- Summary cards open the related shared workflow; the red-alert card opens the red-alert loan filter.
- The overview recalculates when loan or transaction records change. Red-alert classification currently uses each item's accepted valuation snapshot.

## Customers

- Search active or archived customers by name, mobile number, or customer ID.
- Register or edit customer details; archive and restore customers without deleting their loan history.
- Open a customer's loan history, add customer photos/documents, or prepare a consent-gated reminder.
- Message drafts are opened in the selected SMS or WhatsApp app for staff review and manual sending.

## Loans and search

The Loans screen includes loan cases, registration, and search by loan reference, customer name, phone, and customer ID.

- Status chips include **All cases**, **Draft**, **Pending approval**, **Approved**, **Active**, **Red alert**, **Due soon**, **Overdue**, and **Closed**.
- Filters use loan registration date, with inclusive **From** and **To** dates entered as `YYYY-MM-DD`.
- Principal amount filters accept a minimum and maximum.
- Sort options are newest/oldest registration, principal amount high-to-low or low-to-high, customer A-to-Z, and soonest due date.
- Selecting a customer in the Loans search lets staff see that customer's matching cases; the Customers screen also exposes a dedicated loan-history view.

The current data layer is local Room/SQLCipher. Search/filter/sort is applied to the locally observed loan set; it is not a server query.

## Create a loan

The loan form lets staff select an existing customer or add one inline. A new customer can be saved and selected without navigating away from the loan form. Customer photos and documents can be attached from the same flow.

Staff enter loan terms and one or more pledged gold or silver items. Each item can have one selected image (up to 10 MB), stored as an attachment in the encrypted local database. Gold and silver use separate configured rates and purity scales; automatic values can be adjusted with a recorded reason, or entered manually if no rate is configured. The unique loan reference and valuation snapshot are saved with the application.

New applications enter **Pending approval** and do not create a disbursement transaction. An operator approves the case, then explicitly confirms the disbursement method; only then does the loan become **Active** and start accruing interest. New loans use simple interest at a fixed 30-day-month rate; existing loans retain their stored calculation method.

## Loan cards and records

Loan details show the reference, customer, status, principal, outstanding balance, accrued interest, maturity, item records, and available valuation/risk information. Staff can explicitly revalue an item using current configured rates. Payments are applied to accrued interest first and then principal; the ledger keeps separate allocation entries with paise amounts. Settlement requires explicit confirmation that pledged jewellery has been released. Eligible payment entries can be reversed with a mandatory reason. PDF receipts are exported from the corresponding loan transaction.

## Settings and branding

Settings allow the operator to:

- Change the business name used in the app header, unlock prompt, local reminder notification title, and PDF receipts/reports.
- Choose Emerald, Navy, Plum, Terracotta, White, Black, or Custom palettes; select System, Light, or Dark appearance.
- Configure six custom hex colors, with text contrast validation against the background and card colors.
- Set the default monthly interest rate, gold/silver rate and valuation percentages, automatic valuation, and yellow/red exposure thresholds.
- Edit separate default SMS and WhatsApp reminder templates. Supported placeholders are `{customerName}` and `{storeName}`.

The chosen business name does not change the Android launcher label, which is declared in the app manifest.

## Messaging and biometric behavior

Reminder text is editable in Settings and can be edited again for an individual customer before opening the SMS or WhatsApp draft. Customer messaging requires recorded consent. The app hands a draft to another app and cannot confirm delivery or receipt; it does not send SMS or WhatsApp messages in the background.

No customer fingerprint is collected or stored. Android biometrics, when enabled, protect local app access only and do not identify a borrower.

## Persistence

Branding, palette, appearance, valuation, and reminder-template values are rows in `application_settings`. Room schema version 6 adds jewellery valuation snapshots and integer paise columns for loan principal and transactions. Migrations backfill existing financial values and preserve existing records.
