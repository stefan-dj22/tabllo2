export async function api(
  path,
  { method = "GET", body, token = sessionStorage.getItem("tabllo-token") } = {},
) {
  const response = await fetch("/api" + path, {
    method,
    headers: {
      ...(body !== undefined ? { "Content-Type": "application/json" } : {}),
      ...(token ? { Authorization: "Bearer " + token } : {}),
    },
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  const text = await response.text();
  let data;
  try {
    data = text ? JSON.parse(text) : null;
  } catch {
    data = { message: "Server trenutno nije dostupan." };
  }
  if (!response.ok) {
    const error = new Error(data?.message || "Radnja nije uspela.");
    error.status = response.status;
    error.current = data?.current;
    throw error;
  }
  return data;
}
