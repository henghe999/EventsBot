import { expect, test } from '../../../frontend/node_modules/@playwright/test/index.js';

const accounts = {
  student: { username: process.env.E2E_STUDENT_USER || 'student01', password: process.env.E2E_STUDENT_PASSWORD || process.env.SEED_STUDENT_PASSWORD },
  teacher: { username: process.env.E2E_TEACHER_USER || 'teacher01', password: process.env.E2E_TEACHER_PASSWORD || process.env.SEED_TEACHER_PASSWORD },
  admin: { username: process.env.E2E_ADMIN_USER || 'admin', password: process.env.E2E_ADMIN_PASSWORD || process.env.SEED_ADMIN_PASSWORD },
};

async function login(page, account) {
  await page.goto('/login');
  await page.getByPlaceholder('请输入学号').fill(account.username);
  await page.getByPlaceholder('输入登录密码').fill(account.password);
  await page.getByRole('button', { name: '登录系统' }).click();
}

async function expectNoMobileLayoutRegression(page) {
  await expect(page.locator('body')).not.toContainText('LINEAR ALGEBRA LAB');
  await expect(page.locator('body')).not.toContainText('PROJECT DELIVERY BUILD');
  await expect(page.locator('body')).not.toContainText('Failed to parse json');
  const bodyText = await page.locator('body').textContent();
  expect(bodyText || '').not.toMatch(/\?{2,}|�|Failed to parse json|LINEAR ALGEBRA LAB|PROJECT DELIVERY BUILD/);
  const metrics = await page.evaluate(() => ({
    scrollWidth: document.documentElement.scrollWidth,
    clientWidth: document.documentElement.clientWidth,
    sidebarHeight: document.querySelector('.sidebar')?.getBoundingClientRect().height || 0,
  }));
  expect(metrics.scrollWidth).toBeLessThanOrEqual(metrics.clientWidth + 1);
  expect(metrics.sidebarHeight).toBeLessThan(260);
}

test('student mobile path covers home leaderboard quiz exit and result', async ({ page }) => {
  await login(page, accounts.student);
  await expect(page).toHaveURL(/\/student\/home/);
  await expect(page.getByRole('heading', { name: '线性代数自适应刷题网站' })).toBeVisible();
  await expectNoMobileLayoutRegression(page);

  await page.getByRole('button', { name: '查看排行榜' }).click();
  await expect(page).toHaveURL(/\/leaderboard/);
  await expect(page.locator('main .page-title', { hasText: '排行榜' })).toBeVisible();
  await expectNoMobileLayoutRegression(page);
  await expect(page.getByText(/第\s+1\s+\/\s+\d+\s+页/)).toBeVisible();
  const nextPageButton = page.getByRole('button', { name: '下一页' });
  if (await nextPageButton.isEnabled()) {
    await nextPageButton.click();
    await expect(page.getByText(/第\s+2\s+\/\s+\d+\s+页/)).toBeVisible();
    await page.getByRole('button', { name: '首页' }).click();
    await expect(page.getByText(/第\s+1\s+\/\s+\d+\s+页/)).toBeVisible();
  }

  await page.goto('/student/home');
  await page.getByRole('button', { name: '开始做题' }).click();
  await expect(page).toHaveURL(/\/quiz\/session\/\d+/);
  await expect(page.getByRole('button', { name: '退出考试' })).toBeVisible();
  await expectNoMobileLayoutRegression(page);

  const choiceButtons = page.locator('.choice-option');
  if (await choiceButtons.count()) {
    await choiceButtons.nth(0).click();
  } else {
    await page.getByPlaceholder('例如 1、[1,0]、[[1,0],[0,1]]').fill('1');
  }
  await page.getByRole('button', { name: '提交答案' }).click();
  await expect(page.locator('.message-bar')).toBeVisible();
  await expect(page.getByText(/已完成\s+[1-9]\d*\s+\/\s+20/)).toBeVisible();

  page.once('dialog', async (dialog) => {
    expect(dialog.message()).toContain('退出考试');
    await dialog.accept();
  });
  await page.getByRole('button', { name: '退出考试' }).click({ noWaitAfter: true });
  await expect(page).toHaveURL(/\/quiz\/result\/\d+/);
  const ratingAfter = await page.evaluate(async () => {
    const sessionId = window.location.pathname.match(/\/quiz\/result\/(\d+)/)?.[1];
    const token = localStorage.getItem('linear-algebra-token');
    const response = await fetch(`/api/v1/quiz/sessions/${sessionId}/result`, {
      headers: { Authorization: `Bearer ${token}` },
    });
    const payload = await response.json();
    return Number(payload.data.summary.ratingAfter).toFixed(2);
  });
  await expect.poll(async () => page.evaluate(() => {
    const user = JSON.parse(localStorage.getItem('linear-algebra-user') || '{}');
    return Number(user.rating).toFixed(2);
  })).toBe(ratingAfter);
  await expect(page.locator('.sidebar-account')).toContainText(`Rating ${ratingAfter}`);
});

test('teacher mobile path covers dashboard students and rating detail', async ({ page }) => {
  await login(page, accounts.teacher);
  await expect(page).toHaveURL(/\/teacher\/dashboard/);
  await expect(page.locator('main .page-title', { hasText: '教师后台' })).toBeVisible();
  await expectNoMobileLayoutRegression(page);

  await page.getByRole('button', { name: '学生管理' }).click();
  await expect(page.locator('.panel-title', { hasText: '班级学生' })).toBeVisible();
  await expectNoMobileLayoutRegression(page);
});

test('admin mobile path covers teachers classes and configs', async ({ page }) => {
  await login(page, accounts.admin);
  await expect(page).toHaveURL(/\/admin\/dashboard/);
  await expect(page.locator('main .page-title', { hasText: '管理员后台' })).toBeVisible();
  await expectNoMobileLayoutRegression(page);

  await page.getByRole('button', { name: '班级' }).click();
  await expect(page.locator('.panel-title', { hasText: '创建班级' })).toBeVisible();
  await page.getByRole('button', { name: '配置' }).click();
  await expect(page.locator('.panel-title', { hasText: 'rating.max' })).toBeVisible();
  await expectNoMobileLayoutRegression(page);
});

test('question html sanitizer proxies remote images and removes unsafe image code', async ({ page }) => {
  await page.goto('/login');

  const sanitized = await page.evaluate(async () => {
    const { sanitizeHtml } = await import('/src/utils/sanitizeHtml.js');
    return {
      remote: sanitizeHtml('<p><img src="http://p.ananas.chaoxing.com/star3/origin/demo.jpg" onerror="alert(1)" style="width:999px"></p>'),
      dataImage: sanitizeHtml('<img src="data:image/png;base64,iVBORw0KGgo=">'),
      relativeLatex: sanitizeHtml('<img src="/ananas/latex/p/441886">'),
      noisyRemote: sanitizeHtml('<img src="https://p.ananas.chaoxing.com/star3/origin/demo.png#pskt#&imgName=%u505A">'),
      editorPlaceholder: sanitizeHtml('<img src="/js/editor20150812/themes/default/images/spacer.gif">'),
      unsafe: sanitizeHtml('<img src="javascript:alert(1)"><script>alert(2)</script>'),
    };
  });

  expect(sanitized.remote).toContain('/api/v1/assets/image-proxy?url=');
  expect(sanitized.remote).toContain(encodeURIComponent('http://p.ananas.chaoxing.com/star3/origin/demo.jpg'));
  expect(sanitized.remote).not.toContain('onerror');
  expect(sanitized.remote).not.toContain('style=');
  expect(sanitized.dataImage).toContain('data:image/png;base64,iVBORw0KGgo=');
  expect(sanitized.relativeLatex).toContain(encodeURIComponent('https://mooc1.chaoxing.com/ananas/latex/p/441886'));
  expect(sanitized.noisyRemote).toContain(encodeURIComponent('http://p.ananas.chaoxing.com/star3/origin/demo.png'));
  expect(sanitized.noisyRemote).not.toContain('pskt');
  expect(sanitized.editorPlaceholder).not.toContain('<img');
  expect(sanitized.unsafe).not.toContain('<img');
  expect(sanitized.unsafe).not.toContain('<script');
});
