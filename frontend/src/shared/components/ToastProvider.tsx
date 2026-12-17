import { CheckCircle2, X } from 'lucide-react';
import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from 'react';

const ToastContext = createContext<((message: string) => void) | null>(null);
const duration = 3000;

export function useToast() {
  const notify = useContext(ToastContext);
  if (!notify) throw new Error('Thiếu ToastProvider');
  return notify;
}

export function ToastProvider({ children }: { children: ReactNode }) {
  const [toast, setToast] = useState<{ id: number; message: string } | null>(null);
  const notify = useCallback((message: string) => {
    setToast(previous => ({ id: (previous?.id ?? 0) + 1, message }));
  }, []);

  useEffect(() => {
    if (!toast) return;
    const timer = window.setTimeout(() => setToast(null), duration);
    return () => window.clearTimeout(timer);
  }, [toast]);

  return (
    <ToastContext.Provider value={notify}>
      {children}
      <div role="status" aria-live="polite" aria-atomic="true">
        {toast && (
          <div className="app-toast" key={toast.id}>
            <CheckCircle2 size={23} aria-hidden="true" />
            <span>{toast.message}</span>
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
