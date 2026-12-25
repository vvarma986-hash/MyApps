# UI and workflow design

This document describes the implemented Android UI behavior. The [SVG mockup](../loan-app-ui-mockup.svg) illustrates the main dashboard, a new-loan item form, and loan details; it is a visual reference, not a complete screen inventory.

For staff procedures, field-by-field search instructions, and the complete loan/payment workflow, see the [end-to-end user guide](user-guide.md).

## Navigation

The app uses a bottom navigation bar for **Dashboard**, **Customers**, **Loans**, **Reports**, and **Settings**. The dashboard's **+ New loan** action opens the Loans area. Loan creation does not require staff to leave that flow to register a customer first.

## Dashboard

- Shows customer and active-loan counts, principal outstanding, interest due, and upcoming maturities.
- Provides quick actions for starting a loan and opening Customers.
- Displays the configured business name.

## Customers

- Search active or archived customers by name, mobile number, or customer ID.
- Register or edit customer details; archive and restore customers without deleting their loan history.
- Open a customer's loan history, add customer photos/documents, or prepare a consent-gated reminder.
- Message drafts are opened in the selected SMS or WhatsApp app for staff review and manual sending.

## Loans and search

The Loans screen includes every loan case, a **New loan** action, and a search field covering loan reference, customer name, phone, and customer ID.

- Status chips include **All cases**, **Active**, **Due soon**, **Overdue**, **Pending**, and **Closed**.
- Filters use loan registration date, with inclusive **From** and **To** dates entered as `YYYY-MM-DD`.
- Principal amount filters accept a minimum and maximum.
- Sort options are newest/oldest registration, principal amount high-to-low or low-to-high, customer A-to-Z, and soonest due date.
- Selecting a customer in the Loans search lets staff see that customer's matching cases; the Customers screen also exposes a dedicated loan-history view.

The current data layer is local Room/SQLCipher. Search/filter/sort is applied to the locally observed loan set; it is not a server query.

## Create a loan

The loan form lets staff select an existing customer or add one inline. A new customer can be saved and selected without navigating away from the loan form. Customer photos and documents can be attached from the same flow.

Staff enter loan terms and one or more pledged items. Each item can have one selected image (up to 10 MB), stored as an attachment in the encrypted local database. The item attachment is saved atomically with the loan and item. The unique loan reference is generated when the loan is submitted.

## Loan cards and records

Each loan card shows its reference, customer, principal, outstanding balance, accrued interest, maturity date, and pledged items. Staff can open item photos/files, record payments, settle an active loan, and export receipts. Customer-wise loan history includes all cases associated with that customer.

## Settings and branding

Settings allow the operator to:

- Change the business name used in the dashboard, unlock prompt, local reminder notification title, and PDF receipts/reports.
- Choose **Emerald & gold**, **Navy & gold**, **Plum & rose**, or **Terracotta & sand** color palettes.
- Edit separate default SMS and WhatsApp reminder templates. Supported placeholders are `{customerName}` and `{storeName}`.

The chosen business name does not change the Android launcher label, which is declared in the app manifest.

## Messaging and biometric behavior

Reminder text is editable in Settings and can be edited again for an individual customer before opening the SMS or WhatsApp draft. Customer messaging requires recorded consent. The app hands a draft to another app and cannot confirm delivery or receipt; it does not send SMS or WhatsApp messages in the background.

No customer fingerprint is collected or stored. Android biometrics, when enabled, protect local app access only and do not identify a borrower.

## Persistence

Branding, palette, and reminder-template values are rows in the existing `application_settings` key/value table. This UI work does not change the Room schema version; customer/loan files continue to use the existing attachment table.
