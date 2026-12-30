import { useEffect, useState } from 'react';
import { apiRequest } from '../../shared/api/httpClient';

export function refreshQuota() {
  window.dispatchEvent(new Event('ai-usage'));
}

export function QuotaBalance() {
  const [text, setText] = useState('Đang tải hạn mức AI…');
  useEffect(() => {
    let controller: AbortController;
    let timer: number;
    function update() {
      controller?.abort();
      controller = new AbortController();
      const { signal } = controller;
      apiRequest<{ limit: number; remaining: number }>('/api/v1/quizzes/quota', { signal })
        .then(({ limit, remaining }) => {
          if (!signal.aborted) setText(`Còn ${remaining}/${limit} lượt AI · Làm mới 0 giờ Việt Nam`);
        }).catch(() => {
          if (!signal.aborted) setText('Chưa tải được hạn mức AI.');
        });
      window.clearTimeout(timer);
      const day = 86_400_000;
      timer = window.setTimeout(update, day - (Date.now() + 7 * 3_600_000) % day + 1000);
    }
    update();
    window.addEventListener('ai-usage', update);
    window.addEventListener('focus', update);
    return () => {
      controller.abort();
      window.clearTimeout(timer);
      window.removeEventListener('ai-usage', update);
      window.removeEventListener('focus', update);
    };
  }, []);
  return <small role="status" title="Dùng chung cho tạo đề và chat. Mỗi yêu cầu gửi đến nhà cung cấp tính một lượt.">{text}</small>;
}
