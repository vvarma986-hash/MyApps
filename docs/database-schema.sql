-- Room database version 3. This human-readable schema summary documents the attachment table
-- added by migration 2 -> 3; it does not declare foreign keys.
-- Business name, palette, and message-template preferences use application_settings key/value
-- rows; they do not add columns or require a schema migration.

CREATE TABLE customers (
    customerId INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
    fullName TEXT NOT NULL,
    mobileNumber TEXT NOT NULL,
    alternateMobile TEXT,
    whatsappNumber TEXT,
    address TEXT NOT NULL,
    city TEXT NOT NULL,
    district TEXT NOT NULL,
    pinCode TEXT NOT NULL,
    registrationDateEpoch INTEGER NOT NULL,
    remarks TEXT,
    archived INTEGER NOT NULL
);

CREATE TABLE loans (
    loanId INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
    customerId INTEGER NOT NULL,
    loanCode TEXT NOT NULL,
    registrationDateEpoch INTEGER NOT NULL,
    disbursementDateEpoch INTEGER NOT NULL,
    principalAmount REAL NOT NULL,
    interestRate REAL NOT NULL,
    calculationMethod TEXT NOT NULL,
    frequency TEXT NOT NULL,
    durationDays INTEGER NOT NULL,
    maturityDateEpoch INTEGER NOT NULL,
    status TEXT NOT NULL,
    remarks TEXT,
    isArchived INTEGER NOT NULL
);

CREATE TABLE jewellery_items (
    itemId INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
    loanId INTEGER NOT NULL,
    category TEXT NOT NULL,
    description TEXT NOT NULL,
    pieces INTEGER NOT NULL,
    grossWeight REAL NOT NULL,
    stoneWeight REAL NOT NULL,
    otherDeductions REAL NOT NULL,
    netGoldWeight REAL NOT NULL,
    purity INTEGER NOT NULL,
    hallmark TEXT,
    remarks TEXT
);

CREATE TABLE gold_rates (
    rateId INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
    dateEpoch INTEGER NOT NULL,
    purity INTEGER NOT NULL,
    ratePerGram REAL NOT NULL,
    source TEXT,
    remarks TEXT,
    updatedAtEpoch INTEGER NOT NULL
);

CREATE TABLE loan_transactions (
    transactionId INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
    loanId INTEGER NOT NULL,
    customerId INTEGER NOT NULL,
    paymentDateEpoch INTEGER NOT NULL,
    amount REAL NOT NULL,
    type TEXT NOT NULL,
    method TEXT NOT NULL,
    receiptNumber TEXT NOT NULL,
    remarks TEXT,
    reversalOfTransactionId INTEGER
);

CREATE TABLE audit_logs (
    auditId INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
    entityType TEXT NOT NULL,
    entityId INTEGER NOT NULL,
    action TEXT NOT NULL,
    message TEXT NOT NULL,
    createdAtEpoch INTEGER NOT NULL,
    actor TEXT NOT NULL
);

CREATE TABLE application_settings (
    `key` TEXT PRIMARY KEY NOT NULL,
    value TEXT NOT NULL,
    updatedAtEpoch INTEGER NOT NULL
);

CREATE TABLE record_attachments (
    attachmentId INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
    customerId INTEGER,
    jewelleryItemId INTEGER,
    displayName TEXT NOT NULL,
    mimeType TEXT NOT NULL,
    byteSize INTEGER NOT NULL,
    content BLOB NOT NULL,
    createdAtEpoch INTEGER NOT NULL
);

CREATE UNIQUE INDEX index_loans_loanCode ON loans(loanCode);
CREATE INDEX index_loans_customerId ON loans(customerId);
CREATE INDEX index_loans_status_isArchived ON loans(status, isArchived);
CREATE INDEX index_jewellery_items_loanId ON jewellery_items(loanId);
CREATE INDEX index_gold_rates_purity_dateEpoch ON gold_rates(purity, dateEpoch);
CREATE INDEX index_loan_transactions_loanId_paymentDateEpoch
    ON loan_transactions(loanId, paymentDateEpoch);
CREATE INDEX index_loan_transactions_customerId_paymentDateEpoch
    ON loan_transactions(customerId, paymentDateEpoch);
CREATE INDEX index_loan_transactions_reversalOfTransactionId
    ON loan_transactions(reversalOfTransactionId);
CREATE UNIQUE INDEX index_loan_transactions_receiptNumber
    ON loan_transactions(receiptNumber);
CREATE INDEX index_record_attachments_customerId
    ON record_attachments(customerId);
CREATE INDEX index_record_attachments_jewelleryItemId
    ON record_attachments(jewelleryItemId);
