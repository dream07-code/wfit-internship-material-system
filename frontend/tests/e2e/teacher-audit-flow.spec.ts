import { expect, test } from '@playwright/test';

test('teacherCanOpenAuditQueue', async ({ page }) => {
  await page.route('**/api/v1/auth/login', async route => {
    await route.fulfill({
      json: {
        code: 0,
        message: 'success',
        data: {
          accessToken: 'teacher-access',
          refreshToken: 'teacher-refresh',
          expiresIn: 1800,
          user: {
            id: 2,
            username: 'teacher',
            realName: 'teacher',
            primaryRole: 'TEACHER',
            deptId: 10,
            managedDeptId: null,
            permissions: ['material:audit'],
          },
        },
      },
    });
  });

  await page.route('**/api/v1/auth/me', async route => {
    await route.fulfill({
      json: {
        code: 0,
        message: 'success',
        data: {
          id: 2,
          username: 'teacher',
          realName: 'teacher',
          primaryRole: 'TEACHER',
          deptId: 10,
          managedDeptId: null,
          permissions: ['material:audit'],
        },
      },
    });
  });

  await page.route(/\/api\/v1\/audits/, async route => {
    await route.fulfill({
      json: {
        code: 0,
        message: 'success',
        data: {
          items: [
            {
              submissionId: 201,
              batchId: 1,
              batchCode: 'DEMO',
              studentId: 3,
              studentName: 'student',
              studentNo: 'S003',
              materialTypeId: 1,
              materialCode: 'INTERNSHIP_MANUAL',
              contentJson: '{"text":"pending"}',
              status: 'PENDING_TEACHER',
              expectedVersion: 1,
              submittedAt: '2026-12-08 10:00:00',
            },
          ],
          total: 1,
          page: 1,
          pageSize: 20,
        },
      },
    });
  });

  await page.route('**/api/v1/notices**', async route => {
    await route.fulfill({
      json: {
        code: 0,
        message: 'success',
        data: { items: [], total: 0, page: 1, pageSize: 20 },
      },
    });
  });

  await page.goto('/login');
  await page.getByLabel('账号').fill('teacher');
  await page.getByLabel('密码').fill('password');
  await page.getByRole('button', { name: '登 录', exact: true }).click();

  await expect(page.getByRole('heading', { name: '材料审核' })).toBeVisible();
  await expect(page.getByText('待教师审核')).toBeVisible();
});
