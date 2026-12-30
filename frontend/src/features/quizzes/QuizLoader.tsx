import { useEffect, useState, type ReactNode } from 'react';
import { Link } from 'react-router-dom';
import { ApiError } from '../../shared/api/httpClient';
import { ErrorAlert } from '../../shared/components/Alerts';
import { LoadingState } from '../../shared/components/States';

interface Props<T> {
  load: (signal: AbortSignal) => Promise<T>;
  children: (data: T) => ReactNode;
  admin?: boolean;
}

export function QuizLoader<T>({ load, children, admin }: Props<T>) {
  const [data, setData] = useState<T>();
  const [error, setError] = useState('');
  const [retry, setRetry] = useState(0);
  useEffect(() => {
    const controller = new AbortController();
    setError('');
    setData(undefined);
    load(controller.signal).then(result => {
      if (!controller.signal.aborted) setData(result);
    }).catch(err => {
      if (!controller.signal.aborted) setError(err instanceof ApiError ? err.message : 'Không tải được dữ liệu. Vui lòng thử lại.');
    });
    return () => controller.abort();
  }, [load, retry]);

  if (error) return (
    <div className="section-stack">
      <ErrorAlert message={error} action={<button className="btn btn-secondary" onClick={() => setRetry(retry + 1)}>Thử lại</button>} />
      {admin ? <Link to="/admin">Về tổng quan quản trị</Link> : <Link to="/question-bank">Về kho đề</Link>}
    </div>
  );
  return data === undefined ? <LoadingState label="Đang tải dữ liệu..." /> : children(data);
}
