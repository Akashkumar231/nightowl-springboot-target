-- Sample data loaded on startup (after Hibernate creates the schema).
INSERT INTO projects (name, description, start_date, end_date, created_at, updated_at) VALUES
  ('Billing Platform', 'Invoice generation and payment reconciliation', '2026-01-15', '2026-09-30', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
  ('Mobile App', 'Customer facing mobile application', '2026-02-01', NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO tasks (title, description, status, priority, due_date, project_id, created_at, updated_at)
SELECT 'Design invoice schema', 'Model invoices, line items and tax rates', 'TODO', 'HIGH', '2030-01-31', id, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM projects WHERE name = 'Billing Platform';

INSERT INTO tasks (title, description, status, priority, due_date, project_id, created_at, updated_at)
SELECT 'Integrate payment gateway', 'Sandbox integration with the payment provider', 'IN_PROGRESS', 'CRITICAL', '2030-02-28', id, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM projects WHERE name = 'Billing Platform';

INSERT INTO tasks (title, description, status, priority, due_date, project_id, created_at, updated_at)
SELECT 'Set up CI pipeline', 'Build and test every pull request', 'TODO', 'MEDIUM', NULL, id, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM projects WHERE name = 'Mobile App';
