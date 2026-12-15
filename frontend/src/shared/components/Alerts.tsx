import { AlertCircle, AlertTriangle, CheckCircle2, Info } from 'lucide-react';
import type { ReactNode } from 'react';

interface ErrorAlertProps {
  message: string;
  action?: ReactNode;
}

export function ErrorAlert({ message, action }: ErrorAlertProps) {
  return (
    <div className="alert alert-error" role="alert">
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
  return (
    <div className="alert alert-success" role="status">
      <div className="alert-content">
        <CheckCircle2 size={17} className="alert-icon" />
        <span>{message}</span>
      </div>
    </div>
  );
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
