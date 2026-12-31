export interface ApiErrorPayload {
  timestamp?: string;
  status: number;
  code: string;
  message: string;
  path?: string;
  fieldErrors?: Record<string, string>;
}

export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly fieldErrors: Record<string, string>;

  constructor(payload: ApiErrorPayload) {
    super(payload.message);
    this.name = 'ApiError';
    this.status = payload.status;
    this.code = payload.code;
    this.fieldErrors = payload.fieldErrors ?? {};
  }
}

const MUTATING_METHODS = new Set(['POST', 'PUT', 'PATCH', 'DELETE']);

function readCookie(name: string): string | null {
  const cookies = document.cookie ? document.cookie.split('; ') : [];
  const prefix = `${name}=`;
  for (const item of cookies) {
    if (item.startsWith(prefix)) {
      return decodeURIComponent(item.slice(prefix.length));
    }
  }
  return null;
}

async function ensureCsrfToken(): Promise<string | null> {
  const existing = readCookie('XSRF-TOKEN');
  if (existing) {
    return existing;
  }
  const response = await fetch('/api/v1/auth/csrf', {
    method: 'GET',
    credentials: 'include',
    headers: { Accept: 'application/json' },
  });
  if (response.ok) {
    try {
      const data = (await response.json()) as { token?: string };
      return readCookie('XSRF-TOKEN') ?? data.token ?? null;
    } catch {
      return readCookie('XSRF-TOKEN');
    }
  }
  return readCookie('XSRF-TOKEN');
}

export interface RequestOptions {
  downloadZip?: boolean;
  method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE';
  body?: unknown;
  signal?: AbortSignal;
}

export async function apiRequest<T>(url: string, options: RequestOptions = {}): Promise<T> {
  const method = options.method ?? 'GET';
  const headers: Record<string, string> = {
    Accept: 'application/json',
  };

  const isFormData = typeof FormData !== 'undefined' && options.body instanceof FormData;
  if (options.body !== undefined && !isFormData) {
    headers['Content-Type'] = 'application/json';
  }

  if (MUTATING_METHODS.has(method)) {
    const csrfToken = await ensureCsrfToken();
    if (csrfToken) {
      headers['X-XSRF-TOKEN'] = csrfToken;
    }
  }

  let response: Response;
  try {
    response = await fetch(url, {
      method,
      credentials: 'include',
      headers,
      body:
        options.body === undefined
          ? undefined
          : isFormData
            ? (options.body as FormData)
            : JSON.stringify(options.body),
      signal: options.signal,
    });
  } catch (err) {
    if (err instanceof DOMException && err.name === 'AbortError') {
      throw err;
    }
    throw new ApiError({
      status: 0,
      code: 'NETWORK_ERROR',
      message: 'Không thể kết nối tới máy chủ. Vui lòng kiểm tra kết nối mạng và thử lại.',
    });
  }

  if (response.status === 204) {
    return undefined as T;
  }

  const contentType = response.headers.get('content-type') ?? '';
  const isJson = contentType.includes('application/json');
  const data = isJson ? await response.json().catch(() => null) : null;

  if (!response.ok) {
    if (data && typeof data === 'object' && 'message' in data) {
      const errData = data as Partial<ApiErrorPayload>;
      throw new ApiError({
        status: errData.status ?? response.status,
        code: errData.code ?? 'REQUEST_FAILED',
        message: errData.message ?? 'Yêu cầu không thành công. Vui lòng thử lại.',
        path: errData.path,
        fieldErrors: errData.fieldErrors,
      });
    }
    throw new ApiError({
      status: response.status,
      code: 'HTTP_ERROR',
      message: `Yêu cầu thất bại (mã lỗi ${response.status}). Vui lòng thử lại.`,
    });
  }

  if (options.downloadZip) {
    if (!contentType.includes('application/zip')) throw new Error('Tệp tải không hợp lệ.');
    return await response.blob() as T;
  }
  return data as T;
}
