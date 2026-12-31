import { Link } from 'react-router-dom';

export const POLICY_VERSION = '2026-12-31-draft-1';

const privacySections = [
  ['Dữ liệu và mục đích', 'Trợ lý ôn thi dùng email, tên, phương thức đăng nhập và mốc đồng ý để quản lý tài khoản. Môn học, bài giảng, ảnh, bài làm, bản nháp, đóng góp, tiến độ và thiết lập thú cưng phục vụ việc ôn tập. Hệ thống ghi nhận lượt AI, sự kiện quản trị và thông tin kỹ thuật để bảo vệ dịch vụ.'],
  ['Ai có thể xem?', 'Thành viên lớp xem câu đã duyệt trong lớp. Trưởng nhóm xử lý đóng góp và báo lỗi nội bộ. Đề bạn chủ động gửi lên cộng đồng được Admin xét duyệt và khi công bố, học viên đã đăng nhập có thể làm đề.'],
  ['Dịch vụ bên ngoài', 'Tùy cấu hình, Google hỗ trợ đăng nhập, Brevo gửi mã email, Cloudinary lưu ảnh bài giảng. Khi bạn cho phép, Google Gemini, Groq hoặc xAI có thể nhận văn bản bài giảng, câu hỏi, lịch sử hội thoại gần đây và tên môn để tạo đề hoặc hỗ trợ ôn tập. Dữ liệu có thể được xử lý ở nước ngoài. Bạn có thể từ chối hoặc rút quyền trong Tài khoản. Rút quyền ngăn các lần gửi tiếp theo, không thu hồi dữ liệu đã gửi.'],
  ['Lưu giữ và quyền của bạn', 'Bạn có thể sửa thông tin, tải bản sao hoặc xác thực lại để xóa tài khoản trong Tài khoản. Môn, buổi và bài trong thùng rác được giữ 30 ngày. Xóa tài khoản sẽ xóa cả thùng rác, thông tin đăng nhập, tài liệu, bài làm, đề riêng, tiến độ, thú cưng và đóng góp chưa công bố. Ảnh được đưa vào hàng đợi xóa trên dịch vụ lưu trữ. Trưởng nhóm cần chuyển quyền trước.'],
  ['Sau khi xóa', 'Câu hỏi lớp và đề cộng đồng đã công bố được giữ dưới tên Người dùng đã xóa trong phạm vi cũ. Hệ thống gỡ liên kết tác giả và trích dẫn bài giảng, ẩn danh báo lỗi và giữ kết quả của người khác. Hãy tránh đưa thông tin nhận diện vào nội dung tự do vì bộ lọc có thể bỏ sót.'],
];
const termSections = [
  ['Tài khoản', 'Bảo vệ mật khẩu và mã xác minh. Chỉ sử dụng tài khoản của mình. Báo cho đơn vị vận hành khi nghi ngờ có người truy cập trái phép.'],
  ['Tài liệu và đóng góp', 'Chỉ tải lên tài liệu bạn có quyền sử dụng. Không đưa thông tin riêng tư của người khác vào câu hỏi. Không phát tán nội dung lớp ra ngoài. Khi đóng góp, bạn cho phép hệ thống lưu và hiển thị nội dung đã duyệt trong phạm vi đã chọn, kể cả dưới dạng ẩn danh khi tài khoản bị xóa.'],
  ['Học cùng AI', 'AI có thể trả lời sai. Hãy kiểm tra kết quả với bài giảng và giảng viên. Không gửi bí mật, dữ liệu nhạy cảm hoặc tài liệu bị hạn chế chia sẻ. Bạn vẫn có thể học và soạn đề thủ công nếu từ chối AI.'],
  ['Quản lý nội dung', 'Người duyệt có thể yêu cầu sửa hoặc ẩn nội dung không phù hợp. Tài khoản vi phạm có thể bị khóa. Bạn có thể gỡ đề cộng đồng và yêu cầu xóa tài khoản theo Chính sách quyền riêng tư.'],
];

export function LegalPage({ terms = false }: { terms?: boolean }) {
  return <main className="legal-page">
    <Link to="/">Trợ lý ôn thi</Link>
    <h1>{terms ? 'Điều khoản sử dụng' : 'Chính sách quyền riêng tư'}</h1>
    <strong>Bản nháp · Cần người có chuyên môn pháp lý duyệt</strong>
    <p>Phiên bản {POLICY_VERSION}. Trước khi công bố, cần bổ sung đơn vị vận hành, địa chỉ tiếp nhận yêu cầu, thời hạn lưu nhật ký, bản sao lưu và điều kiện xử lý của các nhà cung cấp.</p>
    {(terms ? termSections : privacySections).map(([title, text]) =>
      <section key={title}><h2>{title}</h2><p>{text}</p></section>)}
    <Link to={terms ? '/privacy' : '/terms'}>{terms ? 'Chính sách quyền riêng tư' : 'Điều khoản sử dụng'}</Link>
  </main>;
}
