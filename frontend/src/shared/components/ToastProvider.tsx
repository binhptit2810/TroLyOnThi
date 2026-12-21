import { AlertCircle, CheckCircle2, X } from 'lucide-react';
import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from 'react';

const ToastContext = createContext<((message: string, kind?: 'error') => void) | null>(null);
const duration = 3000;

export function useToast() {
  const notify = useContext(ToastContext);
  if (!notify) throw new Error('Thiếu ToastProvider');
  return notify;
}

export function ToastProvider({ children }: { children: ReactNode }) {
  const [toast, setToast] = useState<{ id: number; message: string; kind?: 'error' } | null>(null);
  const notify = useCallback((message: string, kind?: 'error') => {
    setToast(previous => ({ id: (previous?.id ?? 0) + 1, message, kind }));
  }, []);

  useEffect(() => {
    if (!toast) return;
    const timer = window.setTimeout(() => setToast(null), duration);
    return () => window.clearTimeout(timer);
  }, [toast]);

  const Icon = toast?.kind === 'error' ? AlertCircle : CheckCircle2;
  return (
    <ToastContext.Provider value={notify}>
      {children}
      <div role="status" aria-live="polite" aria-atomic="true">
        {toast && (
          <div className="app-toast" data-kind={toast.kind} key={toast.id}>
            <Icon size={23} aria-hidden="true" />
            <span aria-hidden={toast.kind === 'error'}>{toast.message}</span>
            <button type="button" aria-label="Đóng thông báo" onClick={() => setToast(null)}>
              <X size={18} />
            </button>
            <i aria-hidden="true" style={{ animationDuration: duration + 'ms' }} />
          </div>
        )}
      </div>
    </ToastContext.Provider>
  );
}
