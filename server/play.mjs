import crypto from 'node:crypto';

const TIMEOUT_MS = 15_000;
const HAS_ACCESS = new Set(['SUBSCRIPTION_STATE_ACTIVE', 'SUBSCRIPTION_STATE_IN_GRACE_PERIOD', 'SUBSCRIPTION_STATE_CANCELED']);

/** Asks Google Play about subscriptions with a service account (the JSON key file, parsed). */
export class GooglePlay {
  #access = null;

  constructor(account, packageName, product, api = 'https://androidpublisher.googleapis.com') {
    crypto.createPrivateKey(account.private_key); // fails at start, not at the first subscriber
    Object.assign(this, { account, packageName, product, api });
  }

  /**
   * `until`: the time (ms) until which this purchase gives access, or 0. `replaces`: the token that this
   * one took the place of, when someone subscribed again before the old subscription ended.
   * Throws when Google does not answer, so that an outage is never mistaken for an ended subscription.
   */
  async subscription(purchaseToken) {
    const res = await this.#request(`purchases/subscriptionsv2/tokens/${encodeURIComponent(purchaseToken)}`);
    if ([400, 404, 410].includes(res.status)) return { until: 0 };
    if (!res.ok) throw new Error(`Google Play answered ${res.status} to a subscription check`);
    const sub = await res.json();
    const item = (sub.lineItems ?? []).find((i) => i.productId === this.product);
    const until = Date.parse(item?.expiryTime ?? '');
    // A cancelled subscription is paid for until it expires.
    return { until: HAS_ACCESS.has(sub.subscriptionState) && until > Date.now() ? until : 0, replaces: sub.linkedPurchaseToken };
  }

  async #request(path) {
    return fetch(`${this.api}/androidpublisher/v3/applications/${this.packageName}/${path}`, {
      headers: { Authorization: `Bearer ${await this.#accessToken()}` }, signal: AbortSignal.timeout(TIMEOUT_MS),
    });
  }

  async #accessToken() {
    if (this.#access?.until > Date.now()) return this.#access.value;
    const now = Math.floor(Date.now() / 1000);
    const part = (o) => Buffer.from(JSON.stringify(o)).toString('base64url');
    const claim = `${part({ alg: 'RS256', typ: 'JWT' })}.${part({
      iss: this.account.client_email, scope: 'https://www.googleapis.com/auth/androidpublisher', aud: this.account.token_uri, iat: now, exp: now + 3600,
    })}`;
    const signature = crypto.sign('RSA-SHA256', Buffer.from(claim), this.account.private_key).toString('base64url');
    const res = await fetch(this.account.token_uri, {
      method: 'POST', signal: AbortSignal.timeout(TIMEOUT_MS),
      body: new URLSearchParams({ grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer', assertion: `${claim}.${signature}` }),
    });
    if (!res.ok) throw new Error(`Google refused the service account (${res.status})`);
    const { access_token, expires_in } = await res.json();
    this.#access = { value: access_token, until: Date.now() + (expires_in - 60) * 1000 };
    return access_token;
  }
}
