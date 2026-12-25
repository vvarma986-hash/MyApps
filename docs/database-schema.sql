-- Current Room schema, version 1. The authoritative Room schema export is:
-- app/schemas/com.shreejewellers.app.data.AppDatabase/1.json
-- This prototype schema does not yet declare foreign keys or indexes.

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
