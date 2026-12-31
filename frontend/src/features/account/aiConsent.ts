import { apiRequest } from '../../shared/api/httpClient';

export const privacy = '/api/v1/account/privacy';
type Settings = {
  acceptance: { policyVersion: string; acceptedAt: string } | null;
  allowed: string[];
  models: Record<string, string>;
};
export const getSettings = () => apiRequest<Settings>(privacy);
const version = 'ai-1';

function promptConsent(provider: string, signal?: AbortSignal) {
  return new Promise<string>(resolve => {
    const dialog = document.createElement('dialog');
    dialog.className = 'ai-notice';
    dialog.setAttribute('aria-label', 'Cho phép chia sẻ với AI');
    const title = document.createElement('h2');
    title.textContent = 'Gửi nội dung đến ' + provider + '?';
    const detail = document.createElement('p');
    detail.textContent = 'Để tạo đề hoặc trả lời, dịch vụ bên ngoài có thể nhận văn bản bài giảng, tên môn, câu hỏi và 3 lượt trò chuyện gần nhất. Hãy bỏ thông tin nhạy cảm. Nếu ghi nhớ, quyền áp dụng cho cả tạo đề và trò chuyện. Bạn có thể rút quyền trong Tài khoản cho các lần gửi sau.';
    dialog.append(title, detail);
    for (const [value, text] of [['cancel', 'Hủy'], ['once', 'Cho phép lần này'], ['remember', 'Cho phép và ghi nhớ']]) {
      const button = document.createElement('button');
      button.type = 'button';
      button.textContent = text;
      button.onclick = () => dialog.close(value);
      dialog.append(button);
    }
    const abort = () => dialog.close('cancel');
    signal?.addEventListener('abort', abort);
    dialog.onclose = () => {
      signal?.removeEventListener('abort', abort);
      dialog.remove();
      resolve(dialog.returnValue);
    };
    document.body.append(dialog);
    dialog.showModal();
  });
}

export async function aiPermission(model: string, signal?: AbortSignal) {
  if (model === 'local') return {};
  const settings = await getSettings();
  const provider = settings.models[model];
  if (!provider) throw new Error('Nhà cung cấp chưa được hỗ trợ.');
  if (signal?.aborted) return null;
  if (settings.allowed.includes(provider)) return {};
  const choice = await promptConsent(provider, signal);
  if (choice === 'once') return { consentVersion: version };
  if (choice !== 'remember') return null;
  await apiRequest(privacy + '/ai', { method: 'POST', body: { provider, version }, signal });
  return {};
}
