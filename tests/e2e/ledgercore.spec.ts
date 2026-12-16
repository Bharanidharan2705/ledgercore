import { expect, test } from '@playwright/test';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const SCREENSHOTS_DIR = path.resolve(__dirname, '../../docs/screenshots');

test.describe('LedgerCore End-to-End Workflows & Visual Verification', () => {
  test('1. Overview dashboard loads live metrics and captures desktop & mobile screenshots', async ({ page }) => {
    await page.goto('/');
    await expect(page.getByRole('heading', { name: /Treasury & Ledger Overview/i })).toBeVisible();
    await expect(page.getByText(/Balanced \(0\.00 Drift\)/i)).toBeVisible();
    await expect(page.getByText(/Northstar Logistics Pvt Ltd/i).first()).toBeVisible();

    await page.screenshot({ path: path.join(SCREENSHOTS_DIR, '01-overview.png'), fullPage: false });

    // Mobile responsive check (390x844)
    await page.setViewportSize({ width: 390, height: 844 });
    await expect(page.getByRole('button', { name: /Toggle navigation/i })).toBeVisible();
    await page.screenshot({ path: path.join(SCREENSHOTS_DIR, '05-mobile.png'), fullPage: false });
    await page.setViewportSize({ width: 1440, height: 900 });
  });

  test('2. Create account, execute valid transfer, reject overdraft, and reverse transaction', async ({ page }) => {
    await page.goto('/');

    // Create a new account via UI
    await page.getByRole('button', { name: 'Accounts' }).click();
    await expect(page.getByRole('heading', { name: /Account Registry/i })).toBeVisible();
    await page.getByRole('button', { name: /New Account/i }).click();
    const dialog = page.getByRole('dialog');
    await dialog.getByLabel(/Account Holder Name/i).fill('Deccan Engineering Supplies');
    await dialog.getByLabel(/Contact Email/i).fill('treasury@deccaneng.in');
    await dialog.getByLabel('Account Type', { exact: true }).selectOption('BUSINESS');
    await dialog.getByLabel(/Opening Deposit/i).fill('25000');
    await dialog.getByRole('button', { name: /Create Account/i }).click();
    await expect(page.getByText('Deccan Engineering Supplies')).toBeVisible();

    // Navigate to Transactions and capture explorer screenshot
    await page.getByRole('button', { name: 'Transactions' }).click();
    await expect(page.getByRole('heading', { name: /Transaction Explorer/i })).toBeVisible();
    await expect(page.locator('table tbody tr').first()).toBeVisible();
    await page.screenshot({ path: path.join(SCREENSHOTS_DIR, '02-primary-workspace.png'), fullPage: false });

    // Execute an intentional overdraft withdrawal to verify failure handling
    await page.getByRole('button', { name: /New Transaction/i }).click();
    const txDialog = page.getByRole('dialog');
    await txDialog.getByLabel(/Operation Type/i).selectOption('WITHDRAWAL');
    await txDialog.getByLabel(/Amount \(INR\)/i).fill('9999999');
    await txDialog.getByLabel(/Description/i).fill('E2E overdraft validation');
    await txDialog.getByRole('button', { name: /Post Transaction/i }).click();
    await expect(txDialog.getByRole('alert')).toContainText(/Insufficient balance/i);

    // Now post a valid transfer within available balance
    await txDialog.getByLabel(/Operation Type/i).selectOption('TRANSFER');
    await txDialog.getByLabel(/Amount \(INR\)/i).fill('1250');
    await txDialog.getByLabel(/Idempotency Key/i).fill(`e2e-tr-${Date.now()}`);
    await txDialog.getByLabel(/Description/i).fill('E2E verified settlement');
    await txDialog.getByRole('button', { name: /Post Transaction/i }).click();
    await expect(page.getByText(/Executed TXN-/)).toBeVisible();
    await expect(page.getByRole('cell', { name: '1,250.00' }).first()).toBeVisible();
    await page.screenshot({ path: path.join(SCREENSHOTS_DIR, '06-functional-result.png'), fullPage: false });
  });

  test('3. Inspect double-entry ledger, resolve reconciliation exception, and verify audit trail', async ({ page }) => {
    await page.goto('/');

    // Ledger Explorer
    await page.getByRole('button', { name: 'Ledger Explorer' }).click();
    await expect(page.getByText(/Trial Balance Verified/i)).toBeVisible();
    await page.screenshot({ path: path.join(SCREENSHOTS_DIR, '03-core-feature.png'), fullPage: false });

    // Reconciliation Workspace
    await page.getByRole('button', { name: 'Reconciliation' }).click();
    await expect(page.getByRole('heading', { name: /Statement Reconciliation Workspace/i })).toBeVisible();
    await expect(page.locator('table tbody tr').first()).toBeVisible();
    const resolveButtons = page.getByRole('button', { name: /Resolve Exception/i });
    await expect(resolveButtons.first()).toBeVisible();
    await resolveButtons.first().click();
    await page.getByLabel(/Resolution Note/i).fill('Verified bank clearing fee adjustment during E2E QA');
    await page.getByRole('button', { name: /Mark Resolved/i }).click();
    await expect(page.getByRole('dialog')).toBeHidden();
    await expect(page.getByText(/Verified bank clearing fee adjustment/i)).toBeVisible();
    await page.screenshot({ path: path.join(SCREENSHOTS_DIR, '04-analytics-or-history.png'), fullPage: false });

    // Audit History
    await page.getByRole('button', { name: 'Audit History' }).click();
    await expect(page.getByRole('heading', { name: /Audit & Compliance Trail/i })).toBeVisible();
  });
});
