import { AlertCircle, AlertTriangle, Info } from 'lucide-react';
import { useEffect, useRef, type ReactNode } from 'react';
import { useToast } from './ToastProvider';

interface ErrorAlertProps {
  message: string;
  action?: ReactNode;
}

export function ErrorAlert({ message, action }: ErrorAlertProps) {
  const alert = useRef<HTMLDivElement>(null);
  const notify = useToast();
  useEffect(() => {
    // Trong dialog, thông báo nội tuyến luôn nằm trên lớp phủ.
    if (message && !alert.current?.closest('dialog')) notify(message, 'error');
  }, [message, notify]);
  return (
    <div ref={alert} className="alert alert-error" role="alert">
      <div className="alert-content">
        <AlertCircle size={17} className="alert-icon" />
        <span>{message}</span>
      </div>
      {action ? <div>{action}</div> : null}
    </div>
  );
}

interface WarningAlertProps {
  message: string;
  action?: ReactNode;
}

export function WarningAlert({ message, action }: WarningAlertProps) {
  return (
    <div className="alert alert-warning" role="alert">
      <div className="alert-content">
        <AlertTriangle size={17} className="alert-icon" />
        <span>{message}</span>
      </div>
      {action ? <div className="alert-action-row">{action}</div> : null}
    </div>
  );
}

interface SuccessAlertProps {
  message: string;
}

export function SuccessAlert({ message }: SuccessAlertProps) {
  const notify = useToast();
  useEffect(() => {
    notify(message);
  }, [message, notify]);
  return null;
}

interface InfoAlertProps {
  message: string;
}

export function InfoAlert({ message }: InfoAlertProps) {
  return (
    <div className="alert alert-info" role="status">
      <div className="alert-content">
        <Info size={17} className="alert-icon" />
        <span>{message}</span>
      </div>
    </div>
  );
}
