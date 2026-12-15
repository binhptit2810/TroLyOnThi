import { Check, Circle } from 'lucide-react';

interface PasswordStrengthMeterProps {
  password: string;
}

interface StrengthRule {
  id: string;
  label: string;
  met: boolean;
}

type StrengthLevel = 0 | 1 | 2 | 3 | 4;

interface StrengthSummary {
  level: StrengthLevel;
  label: string;
  tone: 'idle' | 'weak' | 'fair' | 'good' | 'strong';
  rules: StrengthRule[];
}

export function evaluatePasswordStrength(password: string): StrengthSummary {
  const rules: StrengthRule[] = [
    { id: 'length', label: 'Tối thiểu 8 ký tự', met: password.length >= 8 },
    {
      id: 'case',
      label: 'Chữ HOA & thường',
      met: /[a-z]/.test(password) && /[A-Z]/.test(password),
    },
    { id: 'number', label: 'Có chữ số (0–9)', met: /\d/.test(password) },
    {
      id: 'symbol',
      label: 'Ký tự đặc biệt (!@#...)',
      met: /[^A-Za-z0-9]/.test(password),
    },
  ];

  if (!password) {
    return { level: 0, label: 'Chưa nhập', tone: 'idle', rules };
  }

  const metCount = rules.filter((r) => r.met).length;

  // Nếu chưa đủ 8 ký tự thì tối đa chỉ ở mức Yếu
  if (password.length < 8) {
    return { level: 1, label: 'Yếu', tone: 'weak', rules };
  }

  if (metCount <= 1) {
    return { level: 1, label: 'Yếu', tone: 'weak', rules };
  }
  if (metCount === 2) {
    return { level: 2, label: 'Trung bình', tone: 'fair', rules };
  }
  if (metCount === 3) {
    return { level: 3, label: 'Khá mạnh', tone: 'good', rules };
  }
  return { level: 4, label: 'Mạnh', tone: 'strong', rules };
}

export function PasswordStrengthMeter({ password }: PasswordStrengthMeterProps) {
  const { level, label, tone, rules } = evaluatePasswordStrength(password);

  return (
    <div
      className={`pwd-strength-box tone-${tone}`}
      aria-live="polite"
      aria-label={`Độ mạnh mật khẩu: ${label}`}
    >
      <div className="pwd-strength-head">
        <span className="pwd-strength-title">Độ mạnh mật khẩu</span>
        <span className={`pwd-strength-badge tone-${tone}`}>{label}</span>
      </div>

      <div className="pwd-strength-bars" aria-hidden="true">
        {[1, 2, 3, 4].map((segment) => (
          <span
            key={segment}
            className={`pwd-strength-bar${level >= segment ? ` is-active tone-${tone}` : ''}`}
          />
        ))}
      </div>

      <ul className="pwd-strength-rules">
        {rules.map((rule) => (
          <li key={rule.id} className={`pwd-strength-rule${rule.met ? ' is-met' : ''}`}>
            {rule.met ? (
              <Check size={12} strokeWidth={2.6} aria-hidden="true" />
            ) : (
              <Circle size={10} strokeWidth={2.2} aria-hidden="true" />
            )}
            <span>{rule.label}</span>
          </li>
        ))}
      </ul>
    </div>
  );
}
