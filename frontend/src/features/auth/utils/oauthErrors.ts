export interface OAuthBannerMessage {
  kind: 'info' | 'error';
  text: string;
}

export function mapOAuthErrorCode(code: string | null): OAuthBannerMessage | null {
  if (!code) return null;

  switch (code) {
    case 'CONSENT_REQUIRED':
      return { kind: 'info', text: 'Hãy đọc và đồng ý với chính sách và điều khoản trước khi đăng ký bằng Google.' };
    case 'GOOGLE_CANCELLED':
      return {
        kind: 'info',
        text: 'Bạn đã hủy đăng nhập bằng Google. Bạn có thể thử lại hoặc đăng nhập bằng email.',
      };
    case 'GOOGLE_NOT_CONFIGURED':
      return {
        kind: 'info',
        text: 'Đăng nhập bằng Google chưa được kích hoạt trên máy chủ này. Vui lòng cấu hình Google OAuth Client ID/Secret trong môi trường hoặc dùng email.',
      };
    case 'GOOGLE_EMAIL_NOT_VERIFIED':
      return {
        kind: 'error',
        text: 'Email trên tài khoản Google của bạn chưa được xác minh. Vui lòng xác minh email trên Google trước khi tiếp tục.',
      };
    case 'ACCOUNT_DISABLED':
      return {
        kind: 'error',
        text: 'Tài khoản của bạn hiện đang bị khóa hoặc vô hiệu hóa. Không thể đăng nhập bằng bất kỳ phương thức nào.',
      };
    case 'OAUTH_ROLE_NOT_ALLOWED':
      return {
        kind: 'error',
        text: 'Tài khoản này không hỗ trợ đăng nhập hoặc liên kết qua Google OAuth.',
      };
    case 'GOOGLE_ACCOUNT_ALREADY_LINKED':
      return {
        kind: 'error',
        text: 'Tài khoản Google này đã được liên kết với một tài khoản khác. Hệ thống không tự động gộp hai tài khoản.',
      };
    case 'GOOGLE_PROVIDER_ALREADY_LINKED':
      return {
        kind: 'error',
        text: 'Tài khoản hiện tại đã liên kết với một tài khoản Google khác. Hãy hủy liên kết cũ trước nếu muốn đổi.',
      };
    case 'INVALID_OAUTH_STATE':
      return {
        kind: 'error',
        text: 'Phiên xác thực Google đã hết hạn hoặc không khớp với trình duyệt hiện tại. Vui lòng thử lại.',
      };
    case 'AUTH_REQUIRED_FOR_LINK':
      return {
        kind: 'error',
        text: 'Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại trước khi liên kết tài khoản Google.',
      };
    default:
      return {
        kind: 'error',
        text: 'Không thể hoàn tất xác thực với Google lúc này. Vui lòng thử lại sau.',
      };
  }
}
