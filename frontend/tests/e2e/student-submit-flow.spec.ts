import { expect, test } from '@playwright/test';

test('studentCanSubmitAndTeacherCanReturnMaterial', async ({ page }) => {
  let submissionStatus = 'DRAFT';



  await page.route('**/api/v1/auth/login', async route => {
    const body = JSON.parse(route.request().postData() || '{}');
    const username = body.username;
    await route.fulfill({
      json: {
        code: 0,
        message: 'success',
        data: {
          accessToken: `access-${username}`,
          refreshToken: `refresh-${username}`,
          expiresIn: 1800,
          user: {
            id: username === 'teacher' ? 2 : 1,
            username,
            realName: username,
            primaryRole: username === 'teacher' ? 'TEACHER' : 'STUDENT',
            deptId: 10,
            managedDeptId: null,
            permissions: username === 'teacher' ? ['material:audit'] : [],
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
          id: 1,
          username: 'student',
          realName: 'student',
          primaryRole: 'STUDENT',
          deptId: 10,
          managedDeptId: null,
          permissions: [],
        },
      },
    });
  });

  await page.route('**/api/v1/batches**', async route => {
    await route.fulfill({
      json: {
        code: 0,
        message: 'success',
        data: {
          items: [{
            id: 1,
            batchCode: 'DEMO',
            batchName: '演示批次',
            status: 'OPEN',
            openAt: '2026-01-01 00:00:00',
            closeAt: '2026-12-31 23:59:59',
          }],
          total: 1,
          page: 1,
          pageSize: 20,
        },
      },
    });
  });

  await page.route('**/api/v1/material-types**', async route => {
    await route.fulfill({
      json: {
        code: 0,
        message: 'success',
        data: {
          items: [{
            id: 1,
            materialCode: 'INTERNSHIP_MANUAL',
            materialName: '实习手册',
            submitterRole: 'STUDENT',
          }],
          total: 1,
          page: 1,
          pageSize: 50,
        },
      },
    });
  });
  await page.route('**/api/v1/submissions**', async route => {
    if (route.request().method() === 'POST') {
      await route.fulfill({
        json: {
          code: 0,
          message: 'success',
          data: {
            id: 101,
            batchId: 1,
            batchCode: 'DEMO',
            studentId: 1,
            materialTypeId: 1,
            materialCode: 'INTERNSHIP_MANUAL',
            contentJson: '{"text":"draft"}',
            status: 'DRAFT',
            currentVersionNo: 0,
            attachmentFileIds: '',
            submittedAt: null,
            ruleSnapshot: '{}',
          },
        },
      });
      return;
    }
    await route.fulfill({
      json: {
        code: 0,
        message: 'success',
        data: {
          items: [
            {
              id: 101,
              batchId: 1,
              batchCode: 'DEMO',
              studentId: 1,
              materialTypeId: 1,
              materialCode: 'INTERNSHIP_MANUAL',
              contentJson: '{"text":"draft"}',
              status: submissionStatus,
              currentVersionNo: 0,
              attachmentFileIds: '',
              submittedAt: null,
              ruleSnapshot: '{}',
            },
          ],
          total: 1,
          page: 1,
          pageSize: 20,
        },
      },
    });
  });

  await page.route('**/api/v1/files**', async route => {
    await route.fulfill({
      json: {
        code: 0,
        message: 'success',
        data: {
          fileId: 501,
          fileName: 'demo.pdf',
          size: 9,
          sha256: 'abc123',
        },
      },
    });
  });

  await page.route('**/api/v1/submissions/101/draft', async route => {
    await route.fulfill({
      json: {
        code: 0,
        message: 'success',
        data: {
          id: 101,
          batchId: 1,
          batchCode: 'DEMO',
          studentId: 1,
          materialTypeId: 1,
          materialCode: 'INTERNSHIP_MANUAL',
          contentJson: '{"text":"draft"}',
          status: 'DRAFT',
          currentVersionNo: 0,
          attachmentFileIds: '501',
          submittedAt: null,
          ruleSnapshot: '{}',
        },
      },
    });
  });

  await page.route('**/api/v1/submissions/101/submit', async route => {
    submissionStatus = 'PENDING_TEACHER';
    await route.fulfill({
      json: {
        code: 0,
        message: 'success',
        data: {
          id: 101,
          batchId: 1,
          batchCode: 'DEMO',
          studentId: 1,
          materialTypeId: 1,
          materialCode: 'INTERNSHIP_MANUAL',
          contentJson: '{"text":"submitted"}',
          status: 'PENDING_TEACHER',
          currentVersionNo: 1,
          attachmentFileIds: '501',
          submittedAt: '2026-12-08 10:00:00',
          ruleSnapshot: '{}',
        },
      },
    });
  });

  await page.route(/\/api\/v1\/audits/, async route => {
    if (route.request().method() === 'GET') {
      await route.fulfill({
        json: {
          code: 0,
          message: 'success',
          data: {
            items: [
              {
                submissionId: 101,
                batchId: 1,
                batchCode: 'DEMO',
                studentId: 1,
                studentName: 'student',
                studentNo: 'S001',
                materialTypeId: 1,
                materialCode: 'INTERNSHIP_MANUAL',
                contentJson: '{"text":"submitted"}',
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
      return;
    }
    await route.fulfill({
      json: {
        code: 0,
        message: 'success',
        data: {
          id: 101,
          batchId: 1,
          batchCode: 'DEMO',
          studentId: 1,
          materialTypeId: 1,
          materialCode: 'INTERNSHIP_MANUAL',
          contentJson: '{"text":"submitted"}',
          status: 'RETURNED_BY_TEACHER',
          currentVersionNo: 1,
          attachmentFileIds: '501',
          submittedAt: '2026-12-08 10:00:00',
          ruleSnapshot: '{}',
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
  await page.getByLabel('账号').fill('student');
  await page.getByLabel('密码').fill('password');
  await page.getByRole('button', { name: '登 录', exact: true }).click();

  await expect(page.getByRole('heading', { name: '我的实习材料' })).toBeVisible();
  await page.getByRole('button', { name: '新建材料' }).click();
  await page.getByLabel('材料内容').fill('submitted');
  await page.locator('input[type="file"][aria-label="附件"]').setInputFiles({
    name: 'demo.pdf',
    mimeType: 'application/pdf',
    buffer: Buffer.from('%PDF-1.4'),
  });
  await page.getByRole('button', { name: '提交审核' }).click();
  await expect(page.getByText('待教师审核')).toBeVisible();

  await page.getByRole('button', { name: '退出登录' }).click();
  await page.getByLabel('账号').fill('teacher');
  await page.getByLabel('密码').fill('password');
  await page.getByRole('button', { name: '登 录', exact: true }).click();

  await expect(page.getByRole('heading', { name: '材料审核' })).toBeVisible();
  await page.getByRole('button', { name: '退回' }).click();
  await page.getByLabel('退回意见').fill('请补充盖章');
  await page.getByRole('button', { name: '确认退回' }).click();
  await expect(page.getByText('教师退回')).toBeVisible();
});
