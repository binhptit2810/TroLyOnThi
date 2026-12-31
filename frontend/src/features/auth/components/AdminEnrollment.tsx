import { QRCodeSVG } from 'qrcode.react';

interface Props {
  email: string;
  setupKey: string;
  backupCodes: string[];
  kept: boolean;
  onKeptChange: (kept: boolean) => void;
}

export function AdminEnrollment({ email, setupKey, backupCodes, kept, onKeptChange }: Props) {
  const issuer = encodeURIComponent('Trợ lý ôn thi');
  const account = encodeURIComponent(email.trim());
  const uri = `otpauth://totp/${issuer}:${account}?secret=${encodeURIComponent(setupKey)}`
    + `&issuer=${issuer}&algorithm=SHA1&digits=6&period=30`;

  return (
    <section className="admin-enrollment" aria-label="Thiết lập xác thực hai lớp">
      <strong>Thiết lập xác thực trong 5 phút</strong>
      <div className="admin-enrollment-steps">
        <section>
          <h2>1. Thêm tài khoản</h2>
          <p>Trong Google Authenticator, nhấn dấu + rồi chọn <b>Quét mã QR</b>.</p>
          <QRCodeSVG className="admin-setup-qr" value={uri} size={220} level="M" marginSize={4}
            role="img" title="Mã QR thiết lập xác thực hai lớp cho tài khoản quản trị" />
          <p>Hoặc chọn <b>Nhập khóa thiết lập</b> cho {email.trim()} và chọn loại <b>Dựa trên thời gian</b>.</p>
          <code className="admin-setup-key">{setupKey}</code>
          <small>Chỉ dùng một cách. Không chia sẻ mã QR hoặc khóa này.</small>
        </section>
        <section>
          <h2>2. Lưu 8 mã dự phòng</h2>
          <p>Mỗi mã chỉ dùng được một lần. Hãy lưu riêng ở nơi an toàn trước khi tiếp tục.</p>
          <div className="admin-backup-list">
            {backupCodes.map(value => <code key={value}>{value}</code>)}
          </div>
          <label className="policy-check">
            <input type="checkbox" checked={kept} onChange={event => onKeptChange(event.target.checked)} />
            Tôi đã lưu các mã dự phòng
          </label>
        </section>
      </div>
    </section>
  );
}
