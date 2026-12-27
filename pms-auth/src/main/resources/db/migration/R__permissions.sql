-- The permission catalog. A repeatable migration: Flyway re-runs it whenever this file changes,
-- so adding a permission means adding a row here (and the constant in the module's *Permissions class).
-- Everything is idempotent.
--
-- Platform permissions (PLATFORM_*) are NOT stored here: they belong to platform operators and live in code.

INSERT INTO permissions (id, code, description) VALUES
  -- restaurant
  (gen_random_uuid(), 'SUBSCRIPTION_VIEW',            'See the subscription, its dates and how to pay'),
  (gen_random_uuid(), 'RESTAURANT_SETUP_VIEW',        'View restaurants, tables, menu categories and menu items'),
  (gen_random_uuid(), 'RESTAURANT_SETUP_MANAGE',      'Create and edit restaurants, tables, menu categories and menu items'),
  (gen_random_uuid(), 'RESTAURANT_MENU_PRICE_MANAGE', 'Change menu item prices'),
  (gen_random_uuid(), 'RESTAURANT_ORDER_PLACE',       'Place orders on a table'),
  (gen_random_uuid(), 'RESTAURANT_BILL_VIEW',         'View a table''s bill'),
  (gen_random_uuid(), 'RESTAURANT_BILL_REQUEST',      'Request or print a bill'),
  (gen_random_uuid(), 'RESTAURANT_BILL_PAY',          'Record payments on a bill'),
  (gen_random_uuid(), 'RESTAURANT_BILL_VOID_ITEM',    'Void an item on a bill'),
  (gen_random_uuid(), 'RESTAURANT_BILL_COMP',         'Comp a bill'),
  (gen_random_uuid(), 'RESTAURANT_BILL_DISCOUNT',     'Give a discount on a bill'),
  (gen_random_uuid(), 'RESTAURANT_TABLE_SPLIT_MERGE', 'Split and merge tables'),
  (gen_random_uuid(), 'RESTAURANT_TAKINGS_VIEW_ALL',  'See every cashier''s daily takings'),
  -- pos
  (gen_random_uuid(), 'POS_CATALOG_VIEW',     'View POS products and categories'),
  (gen_random_uuid(), 'POS_CATALOG_MANAGE',   'Create and edit POS products and categories'),
  (gen_random_uuid(), 'POS_TERMINAL_VIEW',    'View POS terminals'),
  (gen_random_uuid(), 'POS_TERMINAL_MANAGE',  'Create and manage POS terminals'),
  (gen_random_uuid(), 'POS_SESSION_VIEW',     'View register sessions'),
  (gen_random_uuid(), 'POS_SESSION_MANAGE',   'Open and close register sessions'),
  (gen_random_uuid(), 'POS_SALE_VIEW',        'View POS sales'),
  (gen_random_uuid(), 'POS_SALE_CREATE',      'Ring up and complete POS sales'),
  (gen_random_uuid(), 'POS_SALE_CANCEL',      'Cancel POS sales'),
  (gen_random_uuid(), 'POS_SALE_DISCOUNT',    'Give a discount on a POS sale'),
  -- credit
  (gen_random_uuid(), 'CREDIT_CUSTOMER_VIEW',   'Look up credit customers'),
  (gen_random_uuid(), 'CREDIT_CUSTOMER_MANAGE', 'Create and edit credit customers and limits'),
  (gen_random_uuid(), 'CREDIT_GRANT',           'Put a sale or bill on credit'),
  (gen_random_uuid(), 'CREDIT_RECEIVABLE_VIEW', 'View outstanding debts'),
  (gen_random_uuid(), 'CREDIT_REPAY',           'Record debt repayments'),
  (gen_random_uuid(), 'CREDIT_WRITE_OFF',       'Write off uncollectible debts'),
  (gen_random_uuid(), 'CREDIT_REPORT_VIEW',     'View the debt aging report'),
  -- staff and roles
  (gen_random_uuid(), 'STAFF_VIEW',           'View staff'),
  (gen_random_uuid(), 'STAFF_MANAGE',         'Register and edit staff'),
  (gen_random_uuid(), 'STAFF_PASSWORD_RESET', 'Issue temporary passwords to staff'),
  (gen_random_uuid(), 'STAFF_ROLE_VIEW',      'View roles and the permission catalog'),
  (gen_random_uuid(), 'STAFF_ROLE_MANAGE',    'Create and edit roles'),
  -- hotel
  (gen_random_uuid(), 'HOTEL_PROFILE_VIEW',   'View the hotel profile'),
  (gen_random_uuid(), 'HOTEL_PROFILE_MANAGE', 'Edit the hotel profile'),
  (gen_random_uuid(), 'HOTEL_BRANCH_VIEW',    'View branches'),
  (gen_random_uuid(), 'HOTEL_BRANCH_MANAGE',  'Create and edit branches'),
  -- expenses and vendor bills
  (gen_random_uuid(), 'EXPENSE_VENDOR_VIEW',     'View and search vendors'),
  (gen_random_uuid(), 'EXPENSE_VENDOR_MANAGE',   'Create and edit vendors'),
  (gen_random_uuid(), 'EXPENSE_CATEGORY_MANAGE', 'Create and edit expense categories'),
  (gen_random_uuid(), 'EXPENSE_BILL_VIEW',       'View vendor bills and expense categories'),
  (gen_random_uuid(), 'EXPENSE_BILL_RECORD',     'Record vendor bills'),
  (gen_random_uuid(), 'EXPENSE_BILL_CANCEL',     'Cancel unpaid vendor bills'),
  (gen_random_uuid(), 'EXPENSE_PAYMENT_RECORD',  'Record payments to vendors'),
  (gen_random_uuid(), 'EXPENSE_PAYMENT_VOID',    'Void a payment to a vendor'),
  (gen_random_uuid(), 'EXPENSE_REPORT_VIEW',     'View payables and expense reports'),
  -- stock (mirrors StockPermissions.Code)
  (gen_random_uuid(), 'STOCK_CATALOG_VIEW',       'View the stock catalog'),
  (gen_random_uuid(), 'STOCK_CATALOG_MANAGE',     'Manage stock categories and items'),
  (gen_random_uuid(), 'STOCK_RECIPE_MANAGE',      'Manage recipes'),
  (gen_random_uuid(), 'STOCK_STORE_MANAGE',       'Manage stores and assignments'),
  (gen_random_uuid(), 'STOCK_SETTINGS_MANAGE',    'Manage stock settings'),
  (gen_random_uuid(), 'STOCK_VIEW',               'View stock levels'),
  (gen_random_uuid(), 'STOCK_HISTORY_VIEW',       'View stock history'),
  (gen_random_uuid(), 'STOCK_RECEIPT_POST',       'Post stock receipts and supplier returns'),
  (gen_random_uuid(), 'STOCK_TRANSFER_POST',      'Post stock transfers'),
  (gen_random_uuid(), 'STOCK_DAMAGE_REPORT_POST', 'Report damaged stock'),
  (gen_random_uuid(), 'STOCK_WRITE_OFF_POST',     'Write off stock'),
  (gen_random_uuid(), 'STOCK_ADJUSTMENT_POST',    'Post stock adjustments and opening balances'),
  (gen_random_uuid(), 'STOCK_CONSUMPTION_POST',   'Post consumptions and customer returns'),
  (gen_random_uuid(), 'STOCK_STOCKTAKE_COUNT',    'Count stock in a stocktake'),
  (gen_random_uuid(), 'STOCK_STOCKTAKE_APPROVE',  'Approve a stocktake')
ON CONFLICT (code) DO NOTHING;

-- Every hotel's ADMIN role holds the whole catalog, including permissions added later.
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r CROSS JOIN permissions p
WHERE r.name = 'ADMIN'
ON CONFLICT DO NOTHING;
