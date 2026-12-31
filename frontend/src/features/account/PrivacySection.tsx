import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ApiError, apiRequest } from '../../shared/api/httpClient';
import { ConfirmDialog } from '../../shared/components/ConfirmDialog';
import { getSettings, privacy } from './aiConsent';

type Owned = { id: number; name: string; members: { id: number; name: string }[] };
const errorText = (err: unknown) => err instanceof ApiError ? err.message : 'Không thể thực hiện. Vui lòng thử lại.';

export function PrivacySection({ hasPassword }: { hasPassword: boolean }) {
  const [settings, setSettings] = useState<Awaited<ReturnType<typeof getSettings>>>();
  const [owned, setOwned] = useState<Owned[]>([]);
  const [transfer, setTransfer] = useState<Owned>();
  const [deleting, setDeleting] = useState(false);
  const [message, setMessage] = useState('');
  const [codeMessage, setCodeMessage] = useState('');
  const [busy, setBusy] = useState(false);

  async function load() {
    const [data, classes] = await Promise.all([getSettings(), apiRequest<Owned[]>(privacy + '/owned')]);
    setSettings(data);
    setOwned(classes);
  }
  useEffect(() => { load().catch(err => setMessage(errorText(err))); }, []);

  async function run(action: () => Promise<void>, success: string) {
    setBusy(true);
    setMessage('');
    try {
      await action();
      setMessage(success);
    } catch (err) { setMessage(errorText(err)); }
    finally { setBusy(false); }
  }

  async function download() {
    const file = await apiRequest<Blob>(privacy + '/export', { downloadZip: true });
    const link = document.createElement('a');
    link.href = URL.createObjectURL(file);
    link.download = 'tro-ly-on-thi.zip';
    link.click();
    window.setTimeout(() => URL.revokeObjectURL(link.href), 30000);
  }

  async function sendCode() {
    setBusy(true);
    try {
      await apiRequest(privacy + '/delete/otp', { method: 'POST' });
      setCodeMessage('Đã gửi mã xác nhận xóa tới email của bạn.');
    } catch (err) { setCodeMessage(errorText(err)); }
    finally { setBusy(false); }
  }

  return <section className="privacy-box">
    <h2>Quyền riêng tư và dữ liệu</h2>
    <p><Link to="/privacy">Chính sách quyền riêng tư</Link> · <Link to="/terms">Điều khoản sử dụng</Link></p>
    <p role="status">{busy ? 'Đang xử lý…' : message}</p>
    {!settings ? message ? <button onClick={() => run(load, '')}>Thử lại</button> : 'Đang tải…' : <>
      <p>{settings.acceptance
        ? 'Đã đồng ý bản ' + settings.acceptance.policyVersion + ' lúc ' + new Date(settings.acceptance.acceptedAt).toLocaleString('vi-VN')
        : 'Chưa có bản ghi đồng ý khi đăng ký.'}</p>
      <h3>Chia sẻ với AI</h3>
      <p>Rút quyền để lần sau ứng dụng hỏi lại trước khi gửi. Các yêu cầu đã gửi không thể thu hồi.</p>
      {!settings.allowed.length && <p>Chưa ghi nhớ quyền cho nhà cung cấp nào.</p>}
      {settings.allowed.map(provider => <button key={provider} disabled={busy} onClick={() => run(async () => {
        await apiRequest(privacy + '/ai?provider=' + encodeURIComponent(provider), { method: 'DELETE' });
        await load();
      }, 'Đã rút quyền của ' + provider)}>Rút quyền · {provider}</button>)}
      <h3>Dữ liệu cá nhân</h3>
      <p>Tệp ZIP gồm dữ liệu tài khoản, tài liệu, ảnh, đề cá nhân, bài làm, tiến độ và đóng góp của bạn. Hãy lưu ở nơi an toàn.</p>
      <button disabled={busy} onClick={() => run(download, 'Đã tạo bản sao dữ liệu.')}>Tải dữ liệu của tôi</button>
      <h3>Xóa tài khoản</h3>
      <p>Xóa vĩnh viễn tài khoản, phiên đăng nhập, môn và bài kể cả thùng rác, bản nháp, đề riêng, bài làm, tiến độ, thú cưng và đóng góp chưa công bố. Ảnh Cloudinary được xếp hàng xóa và thử lại nếu lỗi.</p>
      <p>Câu lớp và đề cộng đồng đã công bố được giữ trong phạm vi cũ dưới tên Người dùng đã xóa. Gỡ trích dẫn, liên kết tác giả và ẩn danh báo lỗi. Kết quả của người khác vẫn được giữ.</p>
      {owned.length > 0 && <p>Hãy chuyển quyền trưởng nhóm trước khi xóa. Nếu chưa có thành viên phù hợp, hãy mời thêm người vào lớp.</p>}
      {owned.map(group => <button key={group.id} disabled={!group.members.length || busy}
        onClick={() => setTransfer(group)}>Chuyển quyền · {group.name}</button>)}
      <button disabled={!!owned.length || busy} onClick={() => { setDeleting(true); setCodeMessage(''); }}>Xóa tài khoản của tôi</button>
    </>}
    {transfer && <ConfirmDialog title="Chuyển quyền trưởng nhóm" description={'Bạn sẽ trở thành thành viên của lớp ' + transfer.name + ' và mất quyền quản lý.'}
      confirmLabel="Chuyển quyền" onClose={() => setTransfer(undefined)} onConfirm={async form => {
        await apiRequest(privacy + '/cohorts/' + transfer.id + '/transfer?next=' + form.get('next'), { method: 'POST' });
        await load();
      }}>
      <label>Trưởng nhóm mới<select className="form-input" required name="next" defaultValue="">
        <option disabled value="">Chọn thành viên</option>
        {transfer.members.map(member => <option key={member.id} value={member.id}>{member.name} · #{member.id}</option>)}
      </select></label>
    </ConfirmDialog>}
    {deleting && <ConfirmDialog title="Xóa vĩnh viễn tài khoản?" description="Thao tác này không thể hoàn tác. Hãy tải dữ liệu trước khi xác nhận."
      confirmLabel="Xóa vĩnh viễn" onClose={() => setDeleting(false)} onConfirm={async form => {
        const key = hasPassword ? 'password' : 'otp';
        await apiRequest(privacy + '/delete', { method: 'POST', body: { confirm: true, [key]: form.get(key) } });
        window.location.replace('/login');
      }}>
      {hasPassword ? <label>Mật khẩu hiện tại<input className="form-input" autoComplete="current-password" required type="password" name="password" /></label>
        : <><button type="button" disabled={busy} onClick={sendCode}>Gửi mã xóa tới email</button>
          <p role="status">{codeMessage}</p>
          <label>Mã xác nhận<input required className="form-input" name="otp" inputMode="numeric" pattern="[0-9]{6}" autoComplete="one-time-code" /></label></>}
    </ConfirmDialog>}
  </section>;
}
