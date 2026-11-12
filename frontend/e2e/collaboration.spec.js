import { test, expect } from "@playwright/test";
const password = "Tabllo123!";
async function login(page, email) {
  await page.goto("/");
  await page.getByLabel("Mejl adresa").fill(email);
  await page.getByLabel("Lozinka", { exact: true }).fill(password);
  await page.getByRole("button", { name: "Prijavi se", exact: true }).click();
  await expect(page.getByRole("heading", { name: /Zdravo,/ })).toBeVisible();
}
async function api(request, token, path, body) {
  const response = await request.fetch("/api" + path, {
    method: body === undefined ? "GET" : "POST",
    headers: token ? { Authorization: "Bearer " + token } : {},
    data: body,
  });
  expect(response.ok(), await response.text()).toBeTruthy();
  const text = await response.text();
  return text ? JSON.parse(text) : null;
}
async function setup(request, creatorEmail, memberEmail, memberId, label) {
  const creator = await api(request, null, "/auth/login", {
    email: creatorEmail,
    password,
  });
  const member = await api(request, null, "/auth/login", {
    email: memberEmail,
    password,
  });
  const table = await api(request, creator.token, "/tables", {
    name: label + " " + Date.now(),
  });
  await api(request, creator.token, "/tables/" + table.id + "/invitations", {
    email: memberEmail,
  });
  const invitations = await api(request, member.token, "/invitations");
  await api(
    request,
    member.token,
    "/invitations/" +
      invitations.find((i) => i.tableId === table.id).id +
      "/response",
    { accept: true },
  );
  const task = await api(
    request,
    creator.token,
    "/tables/" + table.id + "/tasks",
    { title: label + " zadatak", assigneeId: memberId },
  );
  return { table, task, creator, member };
}
async function open(page, table) {
  await page.getByRole("button", { name: table.name, exact: true }).click();
  await expect(
    page.getByRole("heading", { name: table.name, exact: true }),
  ).toBeVisible();
  await expect(page.getByRole("status")).toHaveText("Promene uživo");
}
const card = (page, task) => page.getByTestId("task-" + task.id);
async function session(browser, email) {
  const context = await browser.newContext({
    viewport: { width: 1440, height: 1000 },
  });
  await context.addInitScript(() => {
    const Native = window.WebSocket;
    window.__sockets = [];
    window.WebSocket = class extends Native {
      constructor(...args) {
        super(...args);
        window.__sockets.push(this);
      }
    };
  });
  const page = await context.newPage();
  await login(page, email);
  return { context, page };
}
test("two disjoint groups receive only their own live moves, with role-specific controls", async ({
  browser,
  request,
}) => {
  const a = await setup(
    request,
    "ana@tabllo.test",
    "marko@tabllo.test",
    2,
    "E2E proizvod",
  );
  const b = await setup(
    request,
    "iva@tabllo.test",
    "luka@tabllo.test",
    4,
    "E2E konferencija",
  );
  const extra = await api(
    request,
    a.creator.token,
    "/tables/" + a.table.id + "/tasks",
    { title: "Samo Creator menja ovaj zadatak", assigneeId: 1 },
  );
  const sessions = [];
  try {
    for (const email of [
      "ana@tabllo.test",
      "marko@tabllo.test",
      "iva@tabllo.test",
      "luka@tabllo.test",
    ])
      sessions.push(await session(browser, email));
    const [ana, marko, iva, luka] = sessions.map((s) => s.page);
    const aFrames = [],
      bFrames = [];
    marko.on("websocket", (ws) =>
      ws.on("framereceived", (frame) => {
        if (String(frame.payload).startsWith("MESSAGE"))
          aFrames.push(String(frame.payload));
      }),
    );
    luka.on("websocket", (ws) =>
      ws.on("framereceived", (frame) => {
        if (String(frame.payload).startsWith("MESSAGE"))
          bFrames.push(String(frame.payload));
      }),
    );
    await Promise.all([
      open(ana, a.table),
      open(marko, a.table),
      open(iva, b.table),
      open(luka, b.table),
    ]);
    await expect(
      ana.getByRole("button", { name: "Novi zadatak", exact: true }),
    ).toBeVisible();
    await expect(
      marko.getByRole("button", { name: "Novi zadatak", exact: true }),
    ).toHaveCount(0);
    await expect(card(marko, a.task).getByText("Moj zadatak")).toBeVisible();
    await expect(card(marko, extra).getByRole("button")).toHaveCount(0);
    await expect(
      card(marko, a.task).getByLabel("Prioritet", { exact: true }),
    ).toHaveCount(0);
    // No background HTTP refresh can make the live assertion pass.
    await marko.route("**/api/tables/" + a.table.id, (route) => route.abort());
    await luka.route("**/api/tables/" + b.table.id, (route) => route.abort());
    await Promise.all([
      card(ana, a.task)
        .getByRole("button", { name: "Pomeri u In Progress" })
        .click(),
      card(iva, b.task)
        .getByRole("button", { name: "Pomeri u In Progress" })
        .click(),
    ]);
    await expect(
      marko.getByTestId("column-IN_PROGRESS").getByTestId("task-" + a.task.id),
    ).toBeVisible();
    await expect(
      luka.getByTestId("column-IN_PROGRESS").getByTestId("task-" + b.task.id),
    ).toBeVisible();
    expect(
      aFrames.some((f) => f.includes('"tableId":' + a.table.id + ",")),
    ).toBeTruthy();
    expect(
      bFrames.some((f) => f.includes('"tableId":' + b.table.id + ",")),
    ).toBeTruthy();
    expect(
      aFrames.some((f) => f.includes('"tableId":' + b.table.id + ",")),
    ).toBeFalsy();
    expect(
      bFrames.some((f) => f.includes('"tableId":' + a.table.id + ",")),
    ).toBeFalsy();
    await expect(card(marko, b.task)).toHaveCount(0);
    await expect(card(luka, a.task)).toHaveCount(0);
    await ana.screenshot({
      path: "test-results/creator-board.png",
      fullPage: true,
    });
    await marko.screenshot({
      path: "test-results/member-board.png",
      fullPage: true,
    });
    await marko.unroute("**/api/tables/" + a.table.id);
    await sessions[1].context.setOffline(true);
    await marko.evaluate(() => window.__sockets.forEach((s) => s.close()));
    await expect(marko.getByRole("status")).toHaveText("Povezivanje…");
    await card(ana, a.task)
      .getByRole("button", { name: "Pomeri u Done" })
      .click();
    await sessions[1].context.setOffline(false);
    await expect(marko.getByRole("status")).toHaveText("Promene uživo");
    await expect(
      marko.getByTestId("column-DONE").getByTestId("task-" + a.task.id),
    ).toBeVisible();
  } finally {
    for (const s of sessions) await s.context.close();
  }
});
test("a delayed command shows the conflict and keeps the committed state", async ({
  browser,
  request,
}) => {
  const a = await setup(
    request,
    "ana@tabllo.test",
    "marko@tabllo.test",
    2,
    "E2E konflikt",
  );
  const creator = await session(browser, "ana@tabllo.test"),
    member = await session(browser, "marko@tabllo.test");
  try {
    await Promise.all([
      open(creator.page, a.table),
      open(member.page, a.table),
    ]);
    let release, arrived;
    const held = new Promise((r) => (release = r)),
      captured = new Promise((r) => (arrived = r));
    await member.page.route("**/commands", async (route) => {
      arrived();
      await held;
      await route.continue();
    });
    await card(member.page, a.task)
      .getByRole("button", { name: "Pomeri u In Progress" })
      .click();
    await captured;
    await card(creator.page, a.task)
      .getByLabel("Prioritet", { exact: true })
      .selectOption("HIGH");
    await expect(
      card(member.page, a.task).getByText("High", { exact: true }),
    ).toBeVisible();
    const response = member.page.waitForResponse((r) =>
      r.url().endsWith("/commands"),
    );
    release();
    expect((await response).status()).toBe(409);
    await expect(member.page.getByRole("alert")).toContainText(
      "u međuvremenu izmenjen",
    );
    await expect(
      member.page.getByTestId("column-TODO").getByTestId("task-" + a.task.id),
    ).toBeVisible();
    await expect(
      card(member.page, a.task).getByText("High", { exact: true }),
    ).toBeVisible();
  } finally {
    await creator.context.close();
    await member.context.close();
  }
});
test("create a table, invite a hidden account, accept and create a task from the UI", async ({
  browser,
}) => {
  const creator = await session(browser, "ana@tabllo.test"),
    recipient = await session(browser, "nina@tabllo.test");
  try {
    const title = "E2E pozivi " + Date.now();
    await creator.page
      .getByRole("button", { name: "Nova tabla", exact: true })
      .last()
      .click();
    await creator.page.getByLabel("Naziv table").fill(title);
    await creator.page.getByRole("button", { name: "Kreiraj tablu" }).click();
    await expect(creator.page.getByRole("status")).toHaveText("Promene uživo");
    await creator.page.getByRole("button", { name: "Pozovi u tim" }).click();
    await creator.page
      .getByRole("button", { name: "Imenik", exact: true })
      .click();
    await expect(
      creator.page.getByLabel("Osoba iz imenika").locator("option"),
    ).not.toContainText(["nina@tabllo.test"]);
    await creator.page
      .getByRole("button", { name: "Mejl adresa", exact: true })
      .click();
    await creator.page.getByLabel("Cela mejl adresa").fill("nina@tabllo.test");
    await creator.page.getByRole("button", { name: "Pošalji poziv" }).click();
    await recipient.page.reload();
    await expect(
      recipient.page.getByRole("heading", { name: /Zdravo,/ }),
    ).toBeVisible();
    const invitation = recipient.page
      .locator(".invitation")
      .filter({ hasText: title });
    await expect(invitation).toContainText("Ana Petrović");
    await invitation.getByRole("button", { name: "Prihvati" }).click();
    await open(recipient.page, { name: title });
    await creator.page.getByRole("button", { name: "Osveži tablu" }).click();
    await creator.page
      .getByRole("button", { name: "Novi zadatak", exact: true })
      .click();
    await creator.page.getByLabel("Naziv zadatka").fill("Ninin prvi zadatak");
    await creator.page
      .getByLabel("Odgovorna osoba")
      .selectOption({ label: "Nina Savić" });
    await creator.page
      .getByRole("dialog")
      .getByRole("button", { name: "Dodaj zadatak" })
      .click();
    await expect(
      recipient.page.getByRole("heading", { name: "Ninin prvi zadatak" }),
    ).toBeVisible();
    await expect(
      recipient.page
        .locator(".task-card")
        .filter({ hasText: "Ninin prvi zadatak" }),
    ).toContainText("Moj zadatak");
  } finally {
    await creator.context.close();
    await recipient.context.close();
  }
});
test("the workspace works on a narrow screen", async ({ browser }) => {
  const context = await browser.newContext({
    viewport: { width: 390, height: 844 },
  });
  try {
    const page = await context.newPage();
    await login(page, "marko@tabllo.test");
    await expect(
      page.getByRole("button", { name: "Nova tabla", exact: true }),
    ).toBeVisible();
    await page.getByRole("button", { name: /Lansiranje proizvoda/ }).click();
    await expect(page.getByRole("status")).toHaveText("Promene uživo");
    expect(
      await page.evaluate(
        () => document.documentElement.scrollWidth <= window.innerWidth,
      ),
    ).toBeTruthy();
    await page.screenshot({
      path: "test-results/mobile-board.png",
      fullPage: true,
    });
  } finally {
    await context.close();
  }
});
