import { useEffect, useState } from 'react';
import { KeyRound, Smartphone } from 'lucide-react';
import { apiRequest, ApiError } from '../../shared/api/httpClient';
import { ConfirmDialog } from '../../shared/components/ConfirmDialog';
import { useToast } from '../../shared/components/ToastProvider';
import { createPasskey, passkeysUrl, supportsPasskeys } from '../auth/passkeys';

type Device = { id: number; createdAt: string; lastUsedAt: string | null };
const date = (value: string) => new Date(value).toLocaleString('vi-VN');

export function PasskeySettings() {
  const [keys, setKeys] = useState<Device[]>();
  const [credential, setCredential] = useState('');
  const [remove, setRemove] = useState<Device>();
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const notify = useToast();

  async function load(signal?: AbortSignal) {
    setError('');
    try {
      const devices = await apiRequest<Device[]>(passkeysUrl, { signal });
      if (!signal?.aborted) setKeys(devices);
    } catch {
      if (!signal?.aborted) setError('Không tải được danh sách Passkey.');
    }
  }

  useEffect(() => {
    const controller = new AbortController();
    void load(controller.signal);
    return () => controller.abort();
  }, []);

  async function add() {
    setError('');
    setBusy(true);
    try {
      setCredential(await createPasskey());
    } catch (err) {
      setError(err instanceof ApiError ? err.message :
        'Chưa tạo được Passkey. Kiểm tra tên miền, Bluetooth và lựa chọn thiết bị trong trình duyệt.');
    } finally { setBusy(false); }
  }

  const close = () => { setCredential(''); setRemove(undefined); };
  return <section className="card passkey-settings">
    <h2><KeyRound size={20} aria-hidden="true" /> Đăng nhập bằng Passkey</h2>
    <p>Chọn điện thoại hoặc máy tính bảng trong trình duyệt, bật Bluetooth và quét QR bằng camera điện thoại. Xác nhận bằng vân tay, khuôn mặt hoặc mã khóa màn hình. Bạn vẫn có thể dùng mã Authenticator.</p>
    {error && <p role="alert">{error} <button className="btn btn-secondary btn-sm" onClick={() => void load()}>Tải lại</button></p>}
    {!keys && !error && <p role="status">Đang tải Passkey…</p>}
    {keys?.length === 0 && <p>Chưa đăng ký Passkey nào.</p>}
    {keys?.map(key => <div className="passkey-row" key={key.id}>
      <span>Passkey #{key.id} · Tạo lúc {date(key.createdAt)}<br />
        {key.lastUsedAt ? 'Dùng gần nhất ' + date(key.lastUsedAt) : 'Chưa sử dụng'}</span>
      <button className="btn btn-danger-outline btn-sm" disabled={busy}
        aria-label={'Gỡ Passkey #' + key.id} onClick={() => setRemove(key)}>Gỡ</button>
    </div>)}
    {supportsPasskeys() ? <button className="btn btn-primary" disabled={busy || !keys || keys.length >= 5} onClick={add}>
      <Smartphone size={18} aria-hidden="true" />{busy ? 'Đang chờ xác nhận…' : 'Thêm Passkey'}
    </button> : <p>Hãy dùng trình duyệt hỗ trợ Passkey qua HTTPS hoặc localhost.</p>}
    {keys?.length === 5 && <p>Đã đủ 5 Passkey. Gỡ một khóa để thêm khóa khác.</p>}
    {(credential || remove) && <ConfirmDialog title={remove ? 'Gỡ Passkey #' + remove.id + '?' : 'Xác nhận thêm Passkey'}
      description={remove ? 'Khóa này sẽ không thể đăng nhập vào trang quản trị. Bạn có thể xóa bản lưu trên thiết bị sau đó.'
        : 'Bước cuối để liên kết khóa vừa tạo. Nhập mã mới từ Authenticator hoặc một mã dự phòng chưa dùng.'}
      confirmLabel={remove ? 'Gỡ Passkey' : 'Liên kết Passkey'} danger={!!remove} onClose={close}
      onConfirm={async form => {
        const code = String(form.get('code')).trim();
        if (remove) await apiRequest(passkeysUrl + '/' + remove.id, { method: 'DELETE', body: { code } });
        else await apiRequest(passkeysUrl, { method: 'POST', body: { code, credential } });
        notify(remove ? 'Đã gỡ Passkey.' : 'Đã liên kết Passkey. Lần tới bạn có thể đăng nhập bằng điện thoại.');
        await load();
      }}>
      <label className="form-field">Mã xác thực hoặc mã dự phòng
        <input className="form-input" required name="code" maxLength={64} autoComplete="one-time-code" autoCapitalize="none" spellCheck={false} />
      </label>
    </ConfirmDialog>}
  </section>;
}
