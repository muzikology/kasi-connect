import { FormEvent, useState } from 'react';
import { api, setTokens, Tokens } from './api';

type Step = 'phone' | 'code' | 'setup' | 'totp';

export function deviceId(): string {
  let id = localStorage.getItem('deviceId');
  if (!id) {
    id = crypto.randomUUID();
    localStorage.setItem('deviceId', id);
  }
  return id;
}

export default function Login({ onSignedIn }: { onSignedIn: () => void }) {
  const [step, setStep] = useState<Step>('phone');
  const [phone, setPhone] = useState('');
  const [value, setValue] = useState('');
  const [secret, setSecret] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  async function next(event: FormEvent) {
    event.preventDefault();
    setBusy(true);
    setError('');
    try {
      if (step === 'phone') {
        await api('/auth/otp/request', 'POST', { phone, deviceId: deviceId() });
        setStep('code');
      } else if (step === 'code') {
        setTokens(await api<Tokens>('/auth/otp/verify', 'POST', { phone, code: value }));
        const { enrolled } = await api<{ enrolled: boolean }>('/admin/mfa');
        if (enrolled) {
          setStep('totp');
        } else {
          setSecret((await api<{ secret: string }>('/admin/mfa/setup', 'POST')).secret);
          setStep('setup');
        }
      } else {
        setTokens(await api<Tokens>('/admin/mfa/verify', 'POST', { code: value }));
        onSignedIn();
      }
      setValue('');
    } catch (e) {
      const message = e instanceof Error ? e.message : 'Something went wrong.';
      setError(
        step === 'code' && message.includes('terms')
          ? 'Sign up in the mobile app first, then return here.'
          : message,
      );
    } finally {
      setBusy(false);
    }
  }

  return (
    <form className="card login" onSubmit={next}>
      <h1>KasiConnect admin</h1>
      {step === 'phone' && (
        <label>
          Mobile number
          <input value={phone} onChange={(e) => setPhone(e.target.value)} autoComplete="tel" required />
        </label>
      )}
      {step === 'setup' && (
        <p>
          Add this key to your authenticator app, then enter the code it shows.
          <code>{secret}</code>
        </p>
      )}
      {step !== 'phone' && (
        <label>
          {step === 'code' ? 'SMS code' : 'Authenticator code'}
          <input
            value={value}
            onChange={(e) => setValue(e.target.value)}
            inputMode="numeric"
            pattern="\d{6}"
            maxLength={6}
            autoComplete="one-time-code"
            required
          />
        </label>
      )}
      {error && <p className="error">{error}</p>}
      <button disabled={busy}>{step === 'phone' ? 'Send code' : 'Continue'}</button>
    </form>
  );
}
