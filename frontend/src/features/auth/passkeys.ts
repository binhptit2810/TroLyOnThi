import { apiRequest } from '../../shared/api/httpClient';

export const passkeysUrl = '/api/v1/admin/passkeys';

export function supportsPasskeys() {
  return window.isSecureContext && typeof PublicKeyCredential !== 'undefined'
    && typeof PublicKeyCredential.parseCreationOptionsFromJSON === 'function'
    && typeof PublicKeyCredential.parseRequestOptionsFromJSON === 'function'
    && typeof PublicKeyCredential.prototype.toJSON === 'function';
}

// The browser handles the hybrid QR, proximity check and user verification.
export async function createPasskey() {
  const { json } = await apiRequest<{ json: string }>(passkeysUrl + '/options', { method: 'POST' });
  const publicKey = PublicKeyCredential.parseCreationOptionsFromJSON(JSON.parse(json).publicKey);
  const credential = await navigator.credentials.create({ publicKey });
  if (!(credential instanceof PublicKeyCredential)) throw new Error();
  return JSON.stringify(credential.toJSON());
}

export async function requestPhoneKey(options: string) {
  const publicKey = PublicKeyCredential.parseRequestOptionsFromJSON(JSON.parse(options).publicKey);
  const credential = await navigator.credentials.get({ publicKey });
  if (!(credential instanceof PublicKeyCredential)) throw new Error();
  return JSON.stringify(credential.toJSON());
}
