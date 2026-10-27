// Local email (Mailpit): reads the verification link identity-service sends on sign-up.
import { until } from "./http.mjs";

export async function verificationToken(mailpit, email) {
  return until(`the verification email to ${email}`, async () => {
    const search = await fetch(`${mailpit}/api/v1/search?query=${encodeURIComponent(`to:"${email}"`)}`);
    if (!search.ok) return null;
    const { messages = [] } = await search.json();
    for (const summary of messages) {
      const message = await (await fetch(`${mailpit}/api/v1/message/${summary.ID}`)).json();
      const token = /verify-email\?token=([\w-]+)/.exec(message.Text ?? "")?.[1];
      if (token) return token;
    }
    return null;
  }, { timeoutMs: 60_000, intervalMs: 500 });
}
